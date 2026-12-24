package com.example.domain

import com.example.model.AllowanceLine
import com.example.model.AllowanceOverride
import com.example.model.AllowanceRule
import com.example.model.AttendanceEntry
import com.example.model.AttendanceStatus
import com.example.model.EarnedLeaveRecord
import com.example.model.PortalProfile
import com.example.model.SlipEdit
import com.example.model.WageCalculation
import com.example.model.Worker
import kotlin.math.roundToLong

object WageCalculator {

  data class DefaultRuleSpec(
    val docId: String,
    val name: String,
    val ruleType: String,
    val value: Double,
    val sortOrder: Long
  )

  val defaultAllowanceRuleSpecs = listOf(
    DefaultRuleSpec("perf_allow", "Performance Allowance", "fixed", 38.0, 0L),
    DefaultRuleSpec("washing_allow", "Washing Allow.", "fixed", 10.0, 1L),
    DefaultRuleSpec("attd_allow", "Attd. Allow.", "fixed", 12.0, 2L),
    DefaultRuleSpec("cycle_allow", "Cycle Allow.", "fixed", 20.0, 3L),
    DefaultRuleSpec("room_allow", "Room", "percent", 5.0, 4L),
    DefaultRuleSpec("education_allow", "Education Allow.", "fixed", 20.0, 5L),
    DefaultRuleSpec("special_allow", "Special Allow.", "fixed", 23.0, 6L)
  )

  fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0

  fun calculate(
    worker: Worker,
    month: String,
    attendance: List<AttendanceEntry>,
    elRecord: EarnedLeaveRecord?,
    slipEdit: SlipEdit?,
    rules: List<AllowanceRule>,
    overrides: List<AllowanceOverride>,
    profile: PortalProfile?
  ): WageCalculation {
    val monthEntries = attendance.filter { it.workerId == worker.workerId && it.month == month }

    var pCount = 0
    var hCount = 0
    var aCount = 0
    var woCount = 0
    var wopCount = 0
    var phCount = 0
    var holCount = 0
    var elAttCount = 0
    var totalOtHours = 0.0

    for (entry in monthEntries) {
      when (AttendanceStatus.fromCode(entry.status)) {
        AttendanceStatus.P -> pCount++
        AttendanceStatus.H -> hCount++
        AttendanceStatus.A -> aCount++
        AttendanceStatus.WO -> woCount++
        AttendanceStatus.WOP -> wopCount++
        AttendanceStatus.PH -> phCount++
        AttendanceStatus.HOL -> holCount++
        AttendanceStatus.EL -> elAttCount++
      }
      totalOtHours += entry.otHours.coerceAtLeast(0.0)
    }

    // Paid attendance days: P + (H * 0.5) + WOP. EL and PH are NOT added into days or regular allowances.
    val paidDays = round2(pCount + (hCount * 0.5) + wopCount)
    val basicPay = round2(paidDays * worker.dailyRate)
    val otPay = round2(totalOtHours * worker.otRate)
    // 1 PH = 2 * Daily Wage, placed into Amount of Holiday
    val phPay = round2(phCount * (worker.dailyRate * 2.0))

    // EL: auto-use attendance EL count if EL exists in attendance for that month; otherwise use saved elRecord
    val elDays = if (elAttCount > 0) elAttCount.toDouble() else (elRecord?.elDays ?: 0.0)
    val elRate = if (elRecord != null && elRecord.elRate > 0.0) elRecord.elRate else worker.dailyRate
    val elPay = round2(elDays * elRate)

    val overrideMap = overrides
      .filter { it.workerId == worker.workerId }
      .associateBy { it.ruleId }

    val sortedRules = rules.sortedBy { it.sortOrder }
    val allowanceLines = sortedRules.map { rule ->
      val ov = overrideMap[rule.id]
      val enabled = ov?.enabled ?: true
      val effectiveVal = ov?.customValue ?: rule.value
      val amount = if (!enabled) {
        0.0
      } else if (rule.ruleType == "percent") {
        round2((worker.dailyRate * (effectiveVal / 100.0)) * paidDays)
      } else {
        round2(effectiveVal * paidDays)
      }
      AllowanceLine(
        ruleId = rule.id,
        name = rule.name,
        ruleType = rule.ruleType,
        effectiveValue = effectiveVal,
        enabled = enabled,
        amount = amount
      )
    }

    val totalRuleAllowances = round2(allowanceLines.sumOf { it.amount })
    val otherAllow = round2(worker.otherAllow)
    val grossWages = round2(basicPay + otPay + phPay + elPay + totalRuleAllowances + otherAllow)

    val advance = round2(slipEdit?.advance ?: 0.0)
    val profTax = round2(slipEdit?.profTax ?: 0.0)
    val pf = round2(slipEdit?.pf ?: 0.0)
    val esic = round2(slipEdit?.esic ?: 0.0)
    val canteen = round2(slipEdit?.canteen ?: 0.0)
    val lwf = round2(slipEdit?.lwf ?: 0.0)
    val totalDeductions = round2(advance + profTax + pf + esic + canteen + lwf)
    val netPayment = round2((grossWages - totalDeductions).coerceAtLeast(0.0))

    val nature = slipEdit?.nature?.takeIf { it.isNotBlank() } ?: worker.nature
    val contractorName = slipEdit?.contractorName?.takeIf { it.isNotBlank() }
      ?: profile?.contractorName.orEmpty().ifBlank { "M/S Contractor & Engineering Works" }
    val contractorAddress = slipEdit?.contractorAddress?.takeIf { it.isNotBlank() }
      ?: profile?.contractorAddress.orEmpty().ifBlank { "Industrial Area, Site Sector - II" }
    val principalEmployer = slipEdit?.principalEmployer?.takeIf { it.isNotBlank() }
      ?: profile?.principalEmployer.orEmpty().ifBlank { "UltraTech Cement Works (Principal Employer)" }
    val siteOffice = slipEdit?.siteOffice?.takeIf { it.isNotBlank() }
      ?: profile?.siteOffice.orEmpty().ifBlank { "Main Plant Gate Site Office" }

    return WageCalculation(
      worker = worker,
      month = month,
      presentCount = pCount,
      halfDayCount = hCount,
      absentCount = aCount,
      weeklyOffCount = woCount,
      wopCount = wopCount,
      phCount = phCount,
      holCount = holCount,
      elFromAttendanceCount = elAttCount,
      paidDays = paidDays,
      otHours = round2(totalOtHours),
      basicPay = basicPay,
      otPay = otPay,
      phPay = phPay,
      elDays = elDays,
      elRate = elRate,
      elPay = elPay,
      allowanceLines = allowanceLines,
      totalRuleAllowances = totalRuleAllowances,
      otherAllow = otherAllow,
      grossWages = grossWages,
      advance = advance,
      profTax = profTax,
      pf = pf,
      esic = esic,
      canteen = canteen,
      lwf = lwf,
      totalDeductions = totalDeductions,
      netPayment = netPayment,
      nature = nature,
      contractorName = contractorName,
      contractorAddress = contractorAddress,
      principalEmployer = principalEmployer,
      siteOffice = siteOffice
    )
  }
}
