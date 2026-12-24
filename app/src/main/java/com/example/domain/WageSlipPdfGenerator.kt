package com.example.domain

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.print.pdf.PrintedPdfDocument
import com.example.model.WageCalculation
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

object WageSlipPdfGenerator {

  // A4 Portrait at 72 DPI: 595 x 842 points
  private const val PAGE_WIDTH = 595
  private const val PAGE_HEIGHT = 842

  fun buildPdfFileName(calc: WageCalculation): String {
    val cleanName = calc.worker.name.trim().replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').ifBlank { "Worker" }
    val cleanId = calc.worker.workerId.trim().replace(Regex("[^a-zA-Z0-9\\-]+"), "_").trim('_').ifBlank { "ID" }
    val cleanMonth = calc.month.trim().replace(Regex("[^0-9\\-]+"), "")
    return "Wage_Slip_${cleanName}_${cleanId}_${cleanMonth}.pdf"
  }

  fun generatePdfFile(context: Context, calc: WageCalculation): File {
    val fileName = buildPdfFileName(calc)
    val outFile = File(context.cacheDir, fileName)
    val pdf = PdfDocument()
    val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
    val page = pdf.startPage(pageInfo)
    drawWageSlip(page.canvas, calc)
    pdf.finishPage(page)
    FileOutputStream(outFile).use { fos ->
      pdf.writeTo(fos)
    }
    pdf.close()
    return outFile
  }

  fun printWageSlip(context: Context, calc: WageCalculation) {
    val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
    val jobName = buildPdfFileName(calc).removeSuffix(".pdf")
    val attributes = PrintAttributes.Builder()
      .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
      .setColorMode(PrintAttributes.COLOR_MODE_MONOCHROME)
      .build()
    printManager.print(jobName, WageSlipPrintAdapter(context, calc), attributes)
  }

  private class WageSlipPrintAdapter(
    private val context: Context,
    private val calc: WageCalculation
  ) : PrintDocumentAdapter() {
    private var pdfDocument: PrintedPdfDocument? = null

    override fun onLayout(
      oldAttributes: PrintAttributes?,
      newAttributes: PrintAttributes,
      cancellationSignal: CancellationSignal?,
      callback: LayoutResultCallback,
      extras: Bundle?
    ) {
      pdfDocument = PrintedPdfDocument(context, newAttributes)
      if (cancellationSignal?.isCanceled == true) {
        callback.onLayoutCancelled()
        return
      }
      val info = PrintDocumentInfo.Builder(buildPdfFileName(calc))
        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
        .setPageCount(1)
        .build()
      callback.onLayoutFinished(info, true)
    }

    override fun onWrite(
      pages: Array<out PageRange>,
      destination: ParcelFileDescriptor,
      cancellationSignal: CancellationSignal?,
      callback: WriteResultCallback
    ) {
      val doc = pdfDocument ?: return
      val page = doc.startPage(0)
      if (cancellationSignal?.isCanceled == true) {
        callback.onWriteCancelled()
        doc.close()
        pdfDocument = null
        return
      }
      drawWageSlip(page.canvas, calc)
      doc.finishPage(page)
      try {
        FileOutputStream(destination.fileDescriptor).use { out ->
          doc.writeTo(out)
        }
        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
      } catch (e: Exception) {
        callback.onWriteFailed(e.message)
      } finally {
        doc.close()
        pdfDocument = null
      }
    }
  }

  fun drawWageSlip(canvas: Canvas, calc: WageCalculation) {
    val left = 28f
    val right = PAGE_WIDTH - 28f
    val width = right - left
    var y = 32f

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(15, 23, 42)
      style = Paint.Style.STROKE
      strokeWidth = 1.1f
    }
    val lightLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(148, 163, 184)
      style = Paint.Style.STROKE
      strokeWidth = 0.7f
    }
    val headerFillPaint = Paint().apply {
      color = Color.rgb(241, 245, 249)
      style = Paint.Style.FILL
    }
    val accentFillPaint = Paint().apply {
      color = Color.rgb(15, 61, 94)
      style = Paint.Style.FILL
    }
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(15, 23, 42)
      textSize = 14f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val subTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(51, 65, 85)
      textSize = 9.5f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(15, 23, 42)
      textSize = 9.5f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(30, 41, 59)
      textSize = 9f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }
    val amountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(15, 23, 42)
      textSize = 9.2f
      typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
      textAlign = Paint.Align.RIGHT
    }
    val whiteBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textSize = 10f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    canvas.drawColor(Color.WHITE)

    val topY = y
    // Form header
    canvas.drawRect(left, y, right, y + 42f, headerFillPaint)
    canvas.drawText("FORM XIX — WAGE SLIP", PAGE_WIDTH / 2f, y + 17f, titlePaint)
    canvas.drawText("(See Rule 78(2) — Contract Labour Regulation & Abolition Rules)", PAGE_WIDTH / 2f, y + 32f, subTitlePaint)
    y += 42f
    canvas.drawLine(left, y, right, y, borderPaint)

    // Establishment & Contractor block
    fun drawInfoRow(label: String, value: String) {
      val rowH = 20f
      canvas.drawText(label, left + 8f, y + 13.5f, boldPaint)
      canvas.drawText(value.take(72), left + 168f, y + 13.5f, labelPaint)
      y += rowH
      canvas.drawLine(left, y, right, y, lightLinePaint)
    }

    drawInfoRow("Name & Address of Contractor:", "${calc.contractorName}, ${calc.contractorAddress}")
    drawInfoRow("Principal Employer:", calc.principalEmployer)
    drawInfoRow("Site Office:", calc.siteOffice)
    drawInfoRow("Workman Name & ID:", "${calc.worker.name}  [ID: ${calc.worker.workerId}]")
    drawInfoRow("Nature & Location of Work:", calc.nature.ifBlank { "-" })
    drawInfoRow("Wage Period (Month Ending):", calc.month)

    // Summary strip
    canvas.drawRect(left, y, right, y + 22f, headerFillPaint)
    canvas.drawText(
      String.format(
        Locale.ROOT,
        "Paid Days: %.1f  (P:%d, H:%d, WOP:%d)   |   OT Hrs: %.2f   |   PH: %d   |   EL: %.1f   |   Daily Rate: Rs. %.2f",
        calc.paidDays, calc.presentCount, calc.halfDayCount, calc.wopCount, calc.otHours, calc.phCount, calc.elDays, calc.worker.dailyRate
      ),
      left + 8f,
      y + 14.5f,
      boldPaint
    )
    y += 22f
    canvas.drawLine(left, y, right, y, borderPaint)

    // Two-column Earnings Grid
    canvas.drawRect(left, y, right, y + 22f, accentFillPaint)
    canvas.drawText("EARNINGS & ALLOWANCES", left + 8f, y + 15f, whiteBoldPaint)
    y += 22f

    val midX = left + width / 2f
    val earningsLeft = mutableListOf<Pair<String, Double>>(
      "1. Basic Wages (${String.format(Locale.ROOT, "%.1f", calc.paidDays)} days)" to calc.basicPay,
      "2. Overtime Wages (${String.format(Locale.ROOT, "%.2f", calc.otHours)} hrs)" to calc.otPay,
      "3. Amount of Holiday (PH x 2x Rate)" to calc.phPay,
      "4. Earned Leave Pay (${String.format(Locale.ROOT, "%.1f", calc.elDays)} days)" to calc.elPay
    )
    val earningsRight = mutableListOf<Pair<String, Double>>()
    calc.allowanceLines.forEachIndexed { idx, line ->
      val label = "${idx + 5}. ${line.name}"
      if (idx % 2 == 0) earningsLeft.add(label to line.amount) else earningsRight.add(label to line.amount)
    }
    earningsRight.add("Other Monthly Allowance" to calc.otherAllow)

    val earnRows = maxOf(earningsLeft.size, earningsRight.size)
    val earnStartY = y
    for (i in 0 until earnRows) {
      val rowH = 20f
      earningsLeft.getOrNull(i)?.let { (k, v) ->
        canvas.drawText(k.take(34), left + 8f, y + 14f, labelPaint)
        canvas.drawText(String.format(Locale.ROOT, "Rs. %.2f", v), midX - 10f, y + 14f, amountPaint)
      }
      earningsRight.getOrNull(i)?.let { (k, v) ->
        canvas.drawText(k.take(34), midX + 8f, y + 14f, labelPaint)
        canvas.drawText(String.format(Locale.ROOT, "Rs. %.2f", v), right - 8f, y + 14f, amountPaint)
      }
      y += rowH
      canvas.drawLine(left, y, right, y, lightLinePaint)
    }
    canvas.drawLine(midX, earnStartY, midX, y, lightLinePaint)

    // Total Gross Wages
    canvas.drawRect(left, y, right, y + 24f, headerFillPaint)
    canvas.drawText("TOTAL GROSS WAGES", left + 8f, y + 16f, boldPaint)
    canvas.drawText(String.format(Locale.ROOT, "Rs. %.2f", calc.grossWages), right - 8f, y + 16f, amountPaint)
    y += 24f
    canvas.drawLine(left, y, right, y, borderPaint)

    // Deductions Grid
    canvas.drawRect(left, y, right, y + 22f, accentFillPaint)
    canvas.drawText("DEDUCTIONS", left + 8f, y + 15f, whiteBoldPaint)
    y += 22f

    val dedLeft = listOf(
      "Advance" to calc.advance,
      "Professional Tax" to calc.profTax,
      "Provident Fund (P.F.)" to calc.pf
    )
    val dedRight = listOf(
      "E.S.I.C." to calc.esic,
      "Canteen" to calc.canteen,
      "Labour Welfare Fund (LWF)" to calc.lwf
    )
    val dedStartY = y
    for (i in dedLeft.indices) {
      val rowH = 20f
      canvas.drawText(dedLeft[i].first, left + 8f, y + 14f, labelPaint)
      canvas.drawText(String.format(Locale.ROOT, "Rs. %.2f", dedLeft[i].second), midX - 10f, y + 14f, amountPaint)
      canvas.drawText(dedRight[i].first, midX + 8f, y + 14f, labelPaint)
      canvas.drawText(String.format(Locale.ROOT, "Rs. %.2f", dedRight[i].second), right - 8f, y + 14f, amountPaint)
      y += rowH
      canvas.drawLine(left, y, right, y, lightLinePaint)
    }
    canvas.drawLine(midX, dedStartY, midX, y, lightLinePaint)

    canvas.drawRect(left, y, right, y + 22f, headerFillPaint)
    canvas.drawText("TOTAL DEDUCTIONS", left + 8f, y + 15f, boldPaint)
    canvas.drawText(String.format(Locale.ROOT, "Rs. %.2f", calc.totalDeductions), right - 8f, y + 15f, amountPaint)
    y += 22f
    canvas.drawLine(left, y, right, y, borderPaint)

    // Net Payment Banner
    canvas.drawRect(left, y, right, y + 32f, accentFillPaint)
    val netTitlePaint = Paint(whiteBoldPaint).apply { textSize = 11.5f }
    val netValuePaint = Paint(whiteBoldPaint).apply {
      textSize = 12.5f
      typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
      textAlign = Paint.Align.RIGHT
    }
    canvas.drawText("NET PAYMENT OF WAGES", left + 10f, y + 20f, netTitlePaint)
    canvas.drawText(String.format(Locale.ROOT, "Rs. %.2f", calc.netPayment), right - 10f, y + 20f, netValuePaint)
    y += 32f

    // Signature Footer
    val sigAreaBottom = maxOf(y + 92f, PAGE_HEIGHT - 44f)
    canvas.drawText("Date of Payment: ____________________", left + 10f, sigAreaBottom - 44f, labelPaint)
    canvas.drawText("Signature / Thumb Impression of Workman", left + 10f, sigAreaBottom - 14f, boldPaint)

    val rightSigPaint = Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT }
    canvas.drawText("For ${calc.contractorName.take(36)}", right - 10f, sigAreaBottom - 44f, rightSigPaint)
    canvas.drawText("Authorised Signatory / Contractor", right - 10f, sigAreaBottom - 14f, rightSigPaint)

    // Outer frame
    canvas.drawRect(left, topY, right, sigAreaBottom, borderPaint)
  }
}
