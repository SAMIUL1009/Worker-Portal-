package com.example

import com.example.domain.ExcelTimesheetParser
import com.example.domain.WageCalculator
import com.example.model.AllowanceOverride
import com.example.model.AllowanceRule
import com.example.model.AttendanceEntry
import com.example.model.EarnedLeaveRecord
import com.example.model.SlipEdit
import com.example.model.Worker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class PortalLogicUnitTest {

  @Test
  fun wageCalculator_computesPaidDays_PH_EL_Allowances_and_NetPay_accurately() {
    val worker = Worker(
      id = "W-101",
      workerId = "W-101",
      name = "Ramesh Das",
      passwordHash = "a".repeat(64),
      dailyRate = 500.0,
      otRate = 75.0,
      otherAllow = 200.0,
      nature = "Packing Plant"
    )
    val rules = WageCalculator.defaultAllowanceRuleSpecs.map {
      AllowanceRule(id = it.docId, name = it.name, ruleType = it.ruleType, value = it.value, sortOrder = it.sortOrder)
    }
    val attendance = listOf(
      AttendanceEntry(workerId = "W-101", month = "2026-12", date = "2026-12-01", status = "P", otHours = 2.0),
      AttendanceEntry(workerId = "W-101", month = "2026-12", date = "2026-12-02", status = "H", otHours = 0.0),
      AttendanceEntry(workerId = "W-101", month = "2026-12", date = "2026-12-03", status = "WOP", otHours = 1.0),
      AttendanceEntry(workerId = "W-101", month = "2026-12", date = "2026-12-04", status = "PH", otHours = 0.0),
      AttendanceEntry(workerId = "W-101", month = "2026-12", date = "2026-12-05", status = "EL", otHours = 0.0)
    )
    // paidDays = 1 (P) + 0.5 (H) + 1 (WOP) = 2.5 (EL and PH NOT added)
    val calc = WageCalculator.calculate(
      worker = worker,
      month = "2026-12",
      attendance = attendance,
      elRecord = EarnedLeaveRecord(workerId = "W-101", month = "2026-12", elDays = 5.0, elRate = 500.0),
      slipEdit = SlipEdit(workerId = "W-101", month = "2026-12", advance = 100.0, pf = 200.0),
      rules = rules,
      overrides = emptyList<AllowanceOverride>(),
      profile = null
    )

    assertEquals(2.5, calc.paidDays, 0.001)
    assertEquals(1250.0, calc.basicPay, 0.001)
    assertEquals(225.0, calc.otPay, 0.001) // 3 hrs * 75
    assertEquals(1000.0, calc.phPay, 0.001) // 1 PH * (500 * 2)
    // EL exists in attendance (count = 1), so auto-uses 1 instead of manual 5.0
    assertEquals(1.0, calc.elDays, 0.001)
    assertEquals(500.0, calc.elPay, 0.001)
    // Allowances per day: 38+10+12+20 + (500*0.05=25) + 20+23 = 148/day * 2.5 = 370
    assertEquals(370.0, calc.totalRuleAllowances, 0.001)
    assertEquals(3545.0, calc.grossWages, 0.001) // 1250+225+1000+500+370+200
    assertEquals(300.0, calc.totalDeductions, 0.001)
    assertEquals(3245.0, calc.netPayment, 0.001)
  }

  @Test
  fun excelParser_handlesClipCsv_decimalTimes_and_SampleXlsx() {
    val workers = listOf(
      Worker(id = "W_101", workerId = "W-101", name = "Subrata Mondal", passwordHash = "b".repeat(64))
    )
    val csv = """
      Person Id,Person Name,Schedule Date,In Punch Date,in punch,Out Punch Date,Out punch,OT Approved
      w 101,Subrata Mondal,2026-12-10,2026-12-10,0.375,2026-12-10,0.75,2.5
      W-101,Subrata Mondal,2026-12-11,,,,,0
      W-999,Unknown,2026-12-12,2026-12-12,08:15,2026-12-12,17:30,1
    """.trimIndent()

    val rows = ExcelTimesheetParser.parseStream(
      ByteArrayInputStream(csv.toByteArray()),
      "clip_export.csv",
      workers,
      "2026-12"
    )

    assertEquals(3, rows.size)
    assertTrue(rows[0].matched)
    assertEquals("P", rows[0].status)
    assertEquals("09:00", rows[0].inTime)
    assertEquals("18:00", rows[0].outTime)
    assertEquals(2.5, rows[0].otHours, 0.001)

    assertTrue(rows[1].matched)
    assertEquals("A", rows[1].status)

    assertFalse(rows[2].matched)
    assertEquals("P", rows[2].status)

    // Also verify generated sample .xlsx parses back cleanly!
    val xlsxBytes = ExcelTimesheetParser.generateSampleXlsxBytes(workers, "2026-12")
    val roundTrip = ExcelTimesheetParser.parseStream(
      ByteArrayInputStream(xlsxBytes),
      "Sample.xlsx",
      workers,
      "2026-12"
    )
    assertTrue(roundTrip.isNotEmpty())
    assertEquals("P", roundTrip[0].status)
    assertEquals("A", roundTrip[1].status)
  }

  @Test
  fun claimToken_normalizesWorkerId_and_generatesValidPortalCode() {
    val code = com.example.data.PortalRepository.portalCodeForUid("admin_uid_123")
    assertTrue(code.startsWith("WP"))
    assertEquals(8, code.length)

    val pwHash = com.example.data.sha256Hex("worker123")
    val t1 = com.example.data.PortalRepository.claimTokenFor("admin_uid_123", "W-101", pwHash)
    val t2 = com.example.data.PortalRepository.claimTokenFor("admin_uid_123", "w 101", pwHash)
    val t3 = com.example.data.PortalRepository.claimTokenFor("admin_uid_123", "W101", pwHash)
    assertEquals(64, t1.length)
    assertEquals(t1, t2)
    assertEquals(t2, t3)
  }
}
