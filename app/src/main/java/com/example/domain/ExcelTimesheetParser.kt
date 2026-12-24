package com.example.domain

import com.example.model.AttendanceStatus
import com.example.model.ImportedAttendanceRow
import com.example.model.Worker
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.floor
import kotlin.math.roundToInt

object ExcelTimesheetParser {

  fun normalizeKey(raw: String): String =
    raw.trim().lowercase(Locale.ROOT).replace(Regex("[\\s\\-_]+"), "")

  fun findMatchingWorker(rawId: String, rawName: String, workers: List<Worker>): Worker? {
    val normId = normalizeKey(rawId)
    val normName = normalizeKey(rawName)
    if (normId.isNotEmpty()) {
      workers.firstOrNull { normalizeKey(it.workerId) == normId }?.let { return it }
    }
    if (normName.isNotEmpty()) {
      workers.firstOrNull { normalizeKey(it.name) == normName }?.let { return it }
      workers.firstOrNull { normalizeKey(it.workerId) == normName }?.let { return it }
    }
    return null
  }

  fun parseStream(
    input: InputStream,
    fileName: String,
    workers: List<Worker>,
    fallbackMonth: String
  ): List<ImportedAttendanceRow> {
    val bytes = input.readBytes()
    val lowerName = fileName.lowercase(Locale.ROOT)
    val rows: List<List<String>> = when {
      lowerName.endsWith(".xlsx") || isZipHeader(bytes) -> parseXlsxRows(bytes)
      looksLikeHtmlTable(bytes) -> parseHtmlTableRows(String(bytes, StandardCharsets.UTF_8))
      else -> parseCsvRows(String(bytes, StandardCharsets.UTF_8))
    }
    if (rows.isEmpty()) return emptyList()
    return interpretTable(rows, workers, fallbackMonth)
  }

  private fun isZipHeader(bytes: ByteArray): Boolean =
    bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

  private fun looksLikeHtmlTable(bytes: ByteArray): Boolean {
    val head = String(bytes.take(512).toByteArray(), StandardCharsets.UTF_8).lowercase(Locale.ROOT)
    return head.contains("<table") || head.contains("<html")
  }

  private fun parseCsvRows(text: String): List<List<String>> {
    val clean = text.removePrefix("\uFEFF")
    val lines = clean.split(Regex("\\r?\\n")).filter { it.isNotBlank() }
    if (lines.isEmpty()) return emptyList()
    val delimiter = if (lines.first().count { it == '\t' } > lines.first().count { it == ',' }) '\t' else ','
    return lines.map { parseCsvLine(it, delimiter) }
  }

  private fun parseCsvLine(line: String, delimiter: Char): List<String> {
    val out = mutableListOf<String>()
    val sb = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < line.length) {
      val c = line[i]
      if (c == '"') {
        if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
          sb.append('"')
          i++
        } else {
          inQuotes = !inQuotes
        }
      } else if (c == delimiter && !inQuotes) {
        out.add(sb.toString().trim())
        sb.clear()
      } else {
        sb.append(c)
      }
      i++
    }
    out.add(sb.toString().trim())
    return out
  }

  private fun parseHtmlTableRows(html: String): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    val rowRegex = Regex("<tr[^>]*>(.*?)</tr>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    val cellRegex = Regex("<t[dh][^>]*>(.*?)</t[dh]>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    val tagRegex = Regex("<[^>]+>")
    for (rowMatch in rowRegex.findAll(html)) {
      val cells = cellRegex.findAll(rowMatch.groupValues[1])
        .map { tagRegex.replace(it.groupValues[1], "").replace("&nbsp;", " ").replace("&amp;", "&").trim() }
        .toList()
      if (cells.any { it.isNotBlank() }) rows.add(cells)
    }
    return rows
  }

  private fun parseXlsxRows(bytes: ByteArray): List<List<String>> {
    var sharedStrings = emptyList<String>()
    var sheetXmlBytes: ByteArray? = null

    ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
      var entry: ZipEntry? = zis.nextEntry
      while (entry != null) {
        val name = entry.name.lowercase(Locale.ROOT)
        if (!entry.isDirectory) {
          when {
            name == "xl/sharedstrings.xml" -> {
              sharedStrings = parseSharedStrings(zis.readBytes())
            }
            name == "xl/worksheets/sheet1.xml" -> {
              sheetXmlBytes = zis.readBytes()
            }
            sheetXmlBytes == null && name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml") -> {
              sheetXmlBytes = zis.readBytes()
            }
          }
        }
        entry = zis.nextEntry
      }
    }

    val sheetBytes = sheetXmlBytes ?: return emptyList()
    return parseWorksheetXml(sheetBytes, sharedStrings)
  }

  private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
    val doc = DocumentBuilderFactory.newInstance().apply {
      isNamespaceAware = false
    }.newDocumentBuilder().parse(ByteArrayInputStream(xmlBytes))
    val siNodes = doc.getElementsByTagName("si")
    val list = ArrayList<String>(siNodes.length)
    for (i in 0 until siNodes.length) {
      val siEl = siNodes.item(i) as? Element ?: continue
      val tNodes = siEl.getElementsByTagName("t")
      val sb = StringBuilder()
      for (j in 0 until tNodes.length) {
        sb.append(tNodes.item(j).textContent ?: "")
      }
      list.add(sb.toString())
    }
    return list
  }

  private fun parseWorksheetXml(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
    val doc = DocumentBuilderFactory.newInstance().apply {
      isNamespaceAware = false
    }.newDocumentBuilder().parse(ByteArrayInputStream(xmlBytes))
    val rowNodes = doc.getElementsByTagName("row")
    val rows = mutableListOf<List<String>>()
    for (i in 0 until rowNodes.length) {
      val rowEl = rowNodes.item(i) as? Element ?: continue
      val cellNodes = rowEl.getElementsByTagName("c")
      val currentRow = mutableMapOf<Int, String>()
      var maxCol = -1
      for (j in 0 until cellNodes.length) {
        val cEl = cellNodes.item(j) as? Element ?: continue
        val cellType = cEl.getAttribute("t") ?: ""
        val ref = cEl.getAttribute("r") ?: ""
        val cellCol = columnIndexFromRef(ref, maxCol + 1)
        val cellValue = if (cellType == "inlineStr" || cellType == "str") {
          val tNodes = cEl.getElementsByTagName("t")
          if (tNodes.length > 0) {
            (0 until tNodes.length).joinToString("") { tNodes.item(it).textContent ?: "" }
          } else {
            val vNodes = cEl.getElementsByTagName("v")
            if (vNodes.length > 0) vNodes.item(0).textContent ?: "" else ""
          }
        } else {
          val vNodes = cEl.getElementsByTagName("v")
          val raw = if (vNodes.length > 0) vNodes.item(0).textContent ?: "" else ""
          if (cellType == "s") {
            val idx = raw.toIntOrNull()
            if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else raw
          } else {
            raw
          }
        }
        currentRow[cellCol] = cellValue.trim()
        if (cellCol > maxCol) maxCol = cellCol
      }
      if (maxCol >= 0) {
        val rowList = (0..maxCol).map { col -> currentRow[col] ?: "" }
        if (rowList.any { it.isNotBlank() }) rows.add(rowList)
      }
    }
    return rows
  }

  private fun columnIndexFromRef(ref: String, fallback: Int): Int {
    val letters = ref.takeWhile { it.isLetter() }.uppercase(Locale.ROOT)
    if (letters.isEmpty()) return fallback
    var result = 0
    for (ch in letters) {
      result = result * 26 + (ch - 'A' + 1)
    }
    return (result - 1).coerceAtLeast(0)
  }

  private fun interpretTable(
    rows: List<List<String>>,
    workers: List<Worker>,
    fallbackMonth: String
  ): List<ImportedAttendanceRow> {
    val headerIdx = rows.indexOfFirst { r ->
      val joined = r.joinToString(" ") { it.lowercase(Locale.ROOT) }
      joined.contains("id") || joined.contains("name") || joined.contains("person") || joined.contains("worker")
    }.takeIf { it >= 0 } ?: 0

    val headers = rows[headerIdx].map { normalizeHeader(it) }
    val dataRows = rows.drop(headerIdx + 1)

    val personIdCol = findCol(headers, "personid", "workerid", "empid", "employeeid", "id", "code")
    val personNameCol = findCol(headers, "personname", "workername", "employeename", "name")
    val scheduleDateCol = findCol(headers, "scheduledate", "date", "attdate", "attendancedate")
    val inPunchDateCol = findCol(headers, "inpunchdate", "indate")
    val inPunchCol = findCol(headers, "inpunch", "intime", "in")
    val outPunchDateCol = findCol(headers, "outpunchdate", "outdate")
    val outPunchCol = findCol(headers, "outpunch", "outtime", "out")
    val statusCol = findCol(headers, "status", "attstatus", "attendance")
    val otCol = findCol(headers, "otapproved", "othours", "ot", "overtime", "othrs")

    val isClipOrRowMode = scheduleDateCol >= 0 || inPunchDateCol >= 0 || inPunchCol >= 0 || statusCol >= 0

    val output = mutableListOf<ImportedAttendanceRow>()
    if (isClipOrRowMode) {
      val hasPunchColumns = inPunchDateCol >= 0 || outPunchDateCol >= 0 || inPunchCol >= 0 || outPunchCol >= 0
      for (row in dataRows) {
        val rawId = row.getOrNull(personIdCol)?.trim().orEmpty()
        val rawName = row.getOrNull(personNameCol)?.trim().orEmpty()
        if (rawId.isBlank() && rawName.isBlank()) continue

        val rawDate = row.getOrNull(scheduleDateCol)?.trim().orEmpty()
          .ifBlank { row.getOrNull(inPunchDateCol)?.trim().orEmpty() }
          .ifBlank { row.getOrNull(outPunchDateCol)?.trim().orEmpty() }
        val normalizedDate = formatExcelDate(rawDate, fallbackMonth) ?: continue
        val month = normalizedDate.take(7)

        val rawInDate = row.getOrNull(inPunchDateCol)?.trim().orEmpty()
        val rawOutDate = row.getOrNull(outPunchDateCol)?.trim().orEmpty()
        val rawInPunch = row.getOrNull(inPunchCol)?.trim().orEmpty()
        val rawOutPunch = row.getOrNull(outPunchCol)?.trim().orEmpty()

        val formattedIn = formatExcelTime(rawInPunch).ifBlank { extractTimeFromDateTime(rawInDate) }
        val formattedOut = formatExcelTime(rawOutPunch).ifBlank { extractTimeFromDateTime(rawOutDate) }

        val rawStatus = row.getOrNull(statusCol)?.trim().orEmpty()
        val rawOtText = row.getOrNull(otCol)?.trim().orEmpty()
        var otHours = parseOtNumber(rawOtText)

        val resolvedStatus = when {
          rawStatus.isNotBlank() -> {
            val (st, extraOt) = parseStatusCell(rawStatus)
            if (extraOt > 0.0 && otHours == 0.0) otHours = extraOt
            st
          }
          hasPunchColumns -> {
            val hasAnyPunch = rawInDate.isNotBlank() || rawOutDate.isNotBlank() ||
              formattedIn.isNotBlank() || formattedOut.isNotBlank()
            if (hasAnyPunch) "P" else "A"
          }
          else -> "P"
        }

        val worker = findMatchingWorker(rawId, rawName, workers)
        output.add(
          ImportedAttendanceRow(
            rawIdOrName = rawId.ifBlank { rawName },
            matchedWorkerId = worker?.workerId,
            matchedWorkerName = worker?.name,
            date = normalizedDate,
            month = month,
            status = resolvedStatus,
            inTime = formattedIn,
            outTime = formattedOut,
            otHours = otHours,
            matched = worker != null
          )
        )
      }
    } else {
      // Matrix / Calendar mode (columns like 1..31 or dates as columns, including P+2)
      val dayCols = headers.mapIndexedNotNull { idx, h ->
        if (idx == personIdCol || idx == personNameCol) return@mapIndexedNotNull null
        val rawHeader = rows[headerIdx][idx].trim()
        val dayInt = rawHeader.toIntOrNull()
        when {
          dayInt != null && dayInt in 1..31 -> idx to String.format(Locale.ROOT, "%s-%02d", fallbackMonth, dayInt)
          else -> formatExcelDate(rawHeader, fallbackMonth)?.let { idx to it }
        }
      }
      for (row in dataRows) {
        val rawId = row.getOrNull(personIdCol)?.trim().orEmpty()
        val rawName = row.getOrNull(personNameCol)?.trim().orEmpty()
        if (rawId.isBlank() && rawName.isBlank()) continue
        val worker = findMatchingWorker(rawId, rawName, workers)
        for ((colIdx, dateStr) in dayCols) {
          val cell = row.getOrNull(colIdx)?.trim().orEmpty()
          if (cell.isBlank()) continue
          val (st, ot) = parseStatusCell(cell)
          output.add(
            ImportedAttendanceRow(
              rawIdOrName = rawId.ifBlank { rawName },
              matchedWorkerId = worker?.workerId,
              matchedWorkerName = worker?.name,
              date = dateStr,
              month = dateStr.take(7),
              status = st,
              inTime = "",
              outTime = "",
              otHours = ot,
              matched = worker != null
            )
          )
        }
      }
    }
    return output
  }

  private fun normalizeHeader(raw: String): String =
    raw.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "")

  private fun findCol(headers: List<String>, vararg aliases: String): Int {
    for (alias in aliases) {
      val idx = headers.indexOfFirst { it == alias }
      if (idx >= 0) return idx
    }
    for (alias in aliases) {
      val idx = headers.indexOfFirst { it.contains(alias) }
      if (idx >= 0) return idx
    }
    return -1
  }

  fun parseStatusCell(raw: String): Pair<String, Double> {
    val clean = raw.trim().uppercase(Locale.ROOT)
    if (clean.contains("+")) {
      val parts = clean.split("+")
      val code = AttendanceStatus.fromCode(parts[0]).code
      val ot = parts.getOrNull(1)?.toDoubleOrNull() ?: 0.0
      return code to ot.coerceIn(0.0, 24.0)
    }
    val numeric = clean.toDoubleOrNull()
    if (numeric != null) {
      return if (numeric > 0) "P" to numeric.coerceIn(0.0, 24.0) else "A" to 0.0
    }
    return AttendanceStatus.fromCode(clean).code to 0.0
  }

  private fun parseOtNumber(raw: String): Double {
    if (raw.isBlank()) return 0.0
    raw.toDoubleOrNull()?.let { d ->
      return if (d > 0 && d < 1 && raw.contains(".")) {
        // Could be decimal hours or Excel time fraction; treat >=0.0416 as hours if <=24 directly
        d.coerceIn(0.0, 24.0)
      } else {
        d.coerceIn(0.0, 24.0)
      }
    }
    // HH:MM format in OT column
    val m = Regex("^(\\d{1,2}):(\\d{2})(?::(\\d{2}))?$").find(raw.trim())
    if (m != null) {
      val h = m.groupValues[1].toDoubleOrNull() ?: 0.0
      val min = m.groupValues[2].toDoubleOrNull() ?: 0.0
      return WageCalculator.round2((h + min / 60.0).coerceIn(0.0, 24.0))
    }
    return 0.0
  }

  fun formatExcelDate(raw: String, fallbackMonth: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return null

    // Excel serial number (days since 1899-12-30)
    val asNum = trimmed.toDoubleOrNull()
    if (asNum != null && asNum in 20000.0..80000.0) {
      val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
      cal.set(1899, Calendar.DECEMBER, 30, 0, 0, 0)
      cal.set(Calendar.MILLISECOND, 0)
      cal.add(Calendar.DAY_OF_YEAR, floor(asNum).toInt())
      val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
        timeZone = TimeZone.getTimeZone("UTC")
      }
      return fmt.format(cal.time)
    }

    val datePart = trimmed.substringBefore(" ").substringBefore("T").trim()
    Regex("^(\\d{4})[-/](\\d{1,2})[-/](\\d{1,2})$").find(datePart)?.let { m ->
      val y = m.groupValues[1].toInt()
      val mo = m.groupValues[2].toInt().coerceIn(1, 12)
      val d = m.groupValues[3].toInt().coerceIn(1, 31)
      return String.format(Locale.ROOT, "%04d-%02d-%02d", y, mo, d)
    }
    Regex("^(\\d{1,2})[-/](\\d{1,2})[-/](\\d{4})$").find(datePart)?.let { m ->
      val first = m.groupValues[1].toInt()
      val second = m.groupValues[2].toInt()
      val y = m.groupValues[3].toInt()
      // Prefer DD-MM-YYYY unless second > 12
      val (d, mo) = if (second > 12) second to first else first to second
      return String.format(Locale.ROOT, "%04d-%02d-%02d", y, mo.coerceIn(1, 12), d.coerceIn(1, 31))
    }
    // dd-MMM-yyyy e.g., 10-Dec-2026
    for (pattern in listOf("dd-MMM-yyyy", "dd MMM yyyy", "yyyy/MM/dd", "MM/dd/yyyy")) {
      try {
        val parser = SimpleDateFormat(pattern, Locale.ENGLISH).apply { isLenient = false }
        val dt = parser.parse(datePart)
        if (dt != null) {
          return SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(dt)
        }
      } catch (_: Exception) {
      }
    }
    // Single day number
    trimmed.toIntOrNull()?.let { day ->
      if (day in 1..31) return String.format(Locale.ROOT, "%s-%02d", fallbackMonth, day)
    }
    return null
  }

  fun formatExcelTime(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return ""

    // Excel numeric decimal time (0.0..0.9999 or serial.fraction)
    val asNum = trimmed.toDoubleOrNull()
    if (asNum != null && asNum >= 0.0) {
      val frac = asNum - floor(asNum)
      if (asNum < 1.0 || frac > 0.0) {
        val totalSec = (frac * 86400.0).roundToInt()
        val h = (totalSec / 3600) % 24
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (s > 0) {
          String.format(Locale.ROOT, "%02d:%02d:%02d", h, m, s)
        } else {
          String.format(Locale.ROOT, "%02d:%02d", h, m)
        }
      }
    }

    // String with AM/PM
    Regex("(\\d{1,2}):(\\d{2})(?::(\\d{2}))?\\s*(AM|PM)", RegexOption.IGNORE_CASE).find(trimmed)?.let { m ->
      var h = m.groupValues[1].toInt()
      val min = m.groupValues[2].toInt().coerceIn(0, 59)
      val sec = m.groupValues[3].toIntOrNull()?.coerceIn(0, 59) ?: 0
      val ampm = m.groupValues[4].uppercase(Locale.ROOT)
      if (ampm == "PM" && h < 12) h += 12
      if (ampm == "AM" && h == 12) h = 0
      return if (sec > 0) {
        String.format(Locale.ROOT, "%02d:%02d:%02d", h % 24, min, sec)
      } else {
        String.format(Locale.ROOT, "%02d:%02d", h % 24, min)
      }
    }

    // 24h HH:MM(:SS)
    Regex("(\\d{1,2}):(\\d{2})(?::(\\d{2}))?").find(trimmed)?.let { m ->
      val h = m.groupValues[1].toInt().coerceIn(0, 23)
      val min = m.groupValues[2].toInt().coerceIn(0, 59)
      val sec = m.groupValues[3].toIntOrNull()?.coerceIn(0, 59) ?: 0
      return if (sec > 0) {
        String.format(Locale.ROOT, "%02d:%02d:%02d", h, min, sec)
      } else {
        String.format(Locale.ROOT, "%02d:%02d", h, min)
      }
    }
    return ""
  }

  private fun extractTimeFromDateTime(raw: String): String {
    if (!raw.contains(":")) return ""
    return formatExcelTime(raw)
  }

  fun generateSampleXlsxBytes(workers: List<Worker>, month: String): ByteArray {
    val w1 = workers.getOrNull(0)
    val w2 = workers.getOrNull(1)
    val rows = listOf(
      listOf("Person Id", "Person Name", "Schedule Date", "In Punch Date", "in punch", "Out Punch Date", "Out punch", "OT Approved"),
      listOf(w1?.workerId ?: "W-101", w1?.name ?: "Sample Worker 1", "$month-01", "$month-01", "08:02", "$month-01", "18:30", "2"),
      listOf(w1?.workerId ?: "W-101", w1?.name ?: "Sample Worker 1", "$month-02", "", "", "", "", "0"),
      listOf(w2?.workerId ?: "W-102", w2?.name ?: "Sample Worker 2", "$month-01", "$month-01", "08:00", "$month-01", "17:00", "0")
    )
    return buildMinimalXlsx(rows)
  }

  private fun buildMinimalXlsx(rows: List<List<String>>): ByteArray {
    val baos = ByteArrayOutputStream()
    ZipOutputStream(baos).use { zos ->
      fun putEntry(path: String, content: String) {
        zos.putNextEntry(ZipEntry(path))
        zos.write(content.toByteArray(StandardCharsets.UTF_8))
        zos.closeEntry()
      }

      putEntry(
        "[Content_Types].xml",
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""
      )

      putEntry(
        "_rels/.rels",
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
      )

      putEntry(
        "xl/workbook.xml",
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="CLIP_Timesheet" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""
      )

      putEntry(
        "xl/_rels/workbook.xml.rels",
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""
      )

      val sheetXml = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rIdx, row ->
          val rNum = rIdx + 1
          append("""<row r="$rNum">""")
          row.forEachIndexed { cIdx, value ->
            val colRef = colLetters(cIdx) + rNum
            val escaped = escapeXml(value)
            append("""<c r="$colRef" t="inlineStr"><is><t>$escaped</t></is></c>""")
          }
          append("</row>")
        }
        append("</sheetData></worksheet>")
      }
      putEntry("xl/worksheets/sheet1.xml", sheetXml)
    }
    return baos.toByteArray()
  }

  private fun colLetters(index: Int): String {
    var n = index
    val sb = StringBuilder()
    while (n >= 0) {
      sb.append(('A' + (n % 26)))
      n = n / 26 - 1
    }
    return sb.reverse().toString()
  }

  private fun escapeXml(s: String): String =
    s.replace("&", "&amp;")
      .replace("<", "&lt;")
      .replace(">", "&gt;")
      .replace("\"", "&quot;")
      .replace("'", "&apos;")
}
