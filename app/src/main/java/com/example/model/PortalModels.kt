package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppLanguage(val code: String, val label: String) {
  EN("en", "EN"),
  BN("bn", "বাংলা")
}

enum class PortalRole {
  NONE,
  ADMIN,
  WORKER
}

enum class AdminTab {
  DASHBOARD,
  WORKERS,
  ATTENDANCE,
  WAGES,
  CLIP_SYNC,
  SETTINGS
}

enum class AttendanceStatus(val code: String, val enLabel: String, val bnLabel: String) {
  P("P", "Present (P)", "উপস্থিত (P)"),
  A("A", "Absent (A / Ab)", "অনুপস্থিত (A)"),
  H("H", "Half Day (H)", "অর্ধদিবস (H)"),
  WO("WO", "Weekly Off (WO)", "সাপ্তাহিক ছুটি (WO)"),
  PH("PH", "Paid Holiday (PH)", "সরকারি ছুটি (PH)"),
  HOL("HOL", "Holiday (HOL)", "ছুটি (HOL)"),
  WOP("WOP", "Work on Off (WOP)", "ছুটিতে কাজ (WOP)"),
  EL("EL", "Earned Leave (EL)", "অর্জিত ছুটি (EL)");

  companion object {
    fun fromCode(raw: String): AttendanceStatus {
      val clean = raw.trim().uppercase()
      if (clean == "AB" || clean == "ABSENT") return A
      return entries.firstOrNull { it.code == clean } ?: P
    }
  }
}

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class PortalProfile(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val portalCode: String = "",
  val displayName: String = "",
  val email: String? = null,
  val active: Boolean = true,
  val adminPasswordHash: String = "",
  val contractorName: String = "M/S Contractor & Engineering Works",
  val contractorAddress: String = "Industrial Area, Site Sector - II",
  val principalEmployer: String = "UltraTech Cement Works (Principal Employer)",
  val siteOffice: String = "Main Plant Gate Site Office",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Worker(
  @DocumentId val id: String = "",
  val workerId: String = "",
  val name: String = "",
  val passwordHash: String = "",
  val dailyRate: Double = 0.0,
  val otRate: Double = 0.0,
  val otherAllow: Double = 0.0,
  val nature: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceEntry(
  @DocumentId val id: String = "",
  val workerId: String = "",
  val month: String = "",
  val date: String = "",
  val status: String = "P",
  val inTime: String = "",
  val outTime: String = "",
  val otHours: Double = 0.0,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EarnedLeaveRecord(
  @DocumentId val id: String = "",
  val workerId: String = "",
  val month: String = "",
  val elDays: Double = 0.0,
  val elRate: Double = 0.0,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SlipEdit(
  @DocumentId val id: String = "",
  val workerId: String = "",
  val month: String = "",
  val nature: String = "",
  val advance: Double = 0.0,
  val profTax: Double = 0.0,
  val pf: Double = 0.0,
  val esic: Double = 0.0,
  val canteen: Double = 0.0,
  val lwf: Double = 0.0,
  val contractorName: String = "",
  val contractorAddress: String = "",
  val principalEmployer: String = "",
  val siteOffice: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AllowanceRule(
  @DocumentId val id: String = "",
  val name: String = "",
  val ruleType: String = "fixed",
  val value: Double = 0.0,
  val sortOrder: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AllowanceOverride(
  @DocumentId val id: String = "",
  val workerId: String = "",
  val ruleId: String = "",
  val enabled: Boolean = true,
  val customValue: Double = 0.0,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

data class WorkerSessionLink(
  val portalId: String,
  val portalCode: String,
  val workerDocId: String,
  val workerId: String
)

data class WorkerViewData(
  val workerDocId: String,
  val workerId: String,
  val name: String,
  val passwordHash: String,
  val dailyRate: Double,
  val otRate: Double,
  val otherAllow: Double,
  val nature: String,
  val contractorName: String,
  val contractorAddress: String,
  val principalEmployer: String,
  val siteOffice: String,
  val attendance: List<AttendanceEntry>,
  val elRecords: List<EarnedLeaveRecord>,
  val slipEdits: List<SlipEdit>,
  val allowanceRules: List<AllowanceRule>,
  val allowanceOverrides: List<AllowanceOverride>
) {
  fun toWorker(): Worker = Worker(
    id = workerDocId,
    workerId = workerId,
    name = name,
    passwordHash = passwordHash,
    dailyRate = dailyRate,
    otRate = otRate,
    otherAllow = otherAllow,
    nature = nature
  )

  fun toProfile(): PortalProfile = PortalProfile(
    contractorName = contractorName,
    contractorAddress = contractorAddress,
    principalEmployer = principalEmployer,
    siteOffice = siteOffice
  )

  companion object {
    fun fromSnapshot(snap: DocumentSnapshot): WorkerViewData? {
      if (!snap.exists()) return null
      val data = snap.data ?: return null
      val workerId = (data["workerId"] as? String)?.trim().orEmpty()
      val name = (data["name"] as? String)?.trim().orEmpty()
      if (workerId.isEmpty() || name.isEmpty()) return null

      val attendanceList = (data["attendanceItems"] as? List<*>)
        .orEmpty()
        .mapNotNull { it as? Map<*, *> }
        .mapNotNull { item ->
          val date = (item["date"] as? String)?.trim().orEmpty()
          if (date.isEmpty()) null else AttendanceEntry(
            id = (item["id"] as? String).orEmpty().ifBlank { "${workerId}_$date" },
            workerId = (item["workerId"] as? String)?.ifBlank { workerId } ?: workerId,
            month = (item["month"] as? String)?.ifBlank { date.take(7) } ?: date.take(7),
            date = date,
            status = (item["status"] as? String) ?: "P",
            inTime = (item["inTime"] as? String).orEmpty(),
            outTime = (item["outTime"] as? String).orEmpty(),
            otHours = (item["otHours"] as? Number)?.toDouble() ?: 0.0
          )
        }

      val elList = (data["elItems"] as? List<*>)
        .orEmpty()
        .mapNotNull { it as? Map<*, *> }
        .mapNotNull { item ->
          val month = (item["month"] as? String)?.trim().orEmpty()
          if (month.isEmpty()) null else EarnedLeaveRecord(
            id = "${workerId}_$month",
            workerId = (item["workerId"] as? String)?.ifBlank { workerId } ?: workerId,
            month = month,
            elDays = (item["elDays"] as? Number)?.toDouble() ?: 0.0,
            elRate = (item["elRate"] as? Number)?.toDouble() ?: 0.0
          )
        }

      val slipList = (data["slipEditItems"] as? List<*>)
        .orEmpty()
        .mapNotNull { it as? Map<*, *> }
        .mapNotNull { item ->
          val month = (item["month"] as? String)?.trim().orEmpty()
          if (month.isEmpty()) null else SlipEdit(
            id = "${workerId}_$month",
            workerId = (item["workerId"] as? String)?.ifBlank { workerId } ?: workerId,
            month = month,
            nature = (item["nature"] as? String).orEmpty(),
            advance = (item["advance"] as? Number)?.toDouble() ?: 0.0,
            profTax = (item["profTax"] as? Number)?.toDouble() ?: 0.0,
            pf = (item["pf"] as? Number)?.toDouble() ?: 0.0,
            esic = (item["esic"] as? Number)?.toDouble() ?: 0.0,
            canteen = (item["canteen"] as? Number)?.toDouble() ?: 0.0,
            lwf = (item["lwf"] as? Number)?.toDouble() ?: 0.0,
            contractorName = (item["contractorName"] as? String).orEmpty(),
            contractorAddress = (item["contractorAddress"] as? String).orEmpty(),
            principalEmployer = (item["principalEmployer"] as? String).orEmpty(),
            siteOffice = (item["siteOffice"] as? String).orEmpty()
          )
        }

      val ruleList = (data["allowanceRuleItems"] as? List<*>)
        .orEmpty()
        .mapNotNull { it as? Map<*, *> }
        .mapNotNull { item ->
          val ruleName = (item["name"] as? String)?.trim().orEmpty()
          val ruleId = (item["ruleId"] as? String)?.trim().orEmpty()
          if (ruleName.isEmpty() || ruleId.isEmpty()) null else AllowanceRule(
            id = ruleId,
            name = ruleName,
            ruleType = (item["ruleType"] as? String) ?: "fixed",
            value = (item["value"] as? Number)?.toDouble() ?: 0.0,
            sortOrder = (item["sortOrder"] as? Number)?.toLong() ?: 0L
          )
        }
        .sortedBy { it.sortOrder }

      val overrideList = (data["allowanceOverrideItems"] as? List<*>)
        .orEmpty()
        .mapNotNull { it as? Map<*, *> }
        .mapNotNull { item ->
          val ruleId = (item["ruleId"] as? String)?.trim().orEmpty()
          if (ruleId.isEmpty()) null else AllowanceOverride(
            id = "${workerId}_$ruleId",
            workerId = (item["workerId"] as? String)?.ifBlank { workerId } ?: workerId,
            ruleId = ruleId,
            enabled = (item["enabled"] as? Boolean) ?: true,
            customValue = (item["customValue"] as? Number)?.toDouble() ?: 0.0
          )
        }

      return WorkerViewData(
        workerDocId = snap.id,
        workerId = workerId,
        name = name,
        passwordHash = (data["passwordHash"] as? String).orEmpty(),
        dailyRate = (data["dailyRate"] as? Number)?.toDouble() ?: 0.0,
        otRate = (data["otRate"] as? Number)?.toDouble() ?: 0.0,
        otherAllow = (data["otherAllow"] as? Number)?.toDouble() ?: 0.0,
        nature = (data["nature"] as? String).orEmpty(),
        contractorName = (data["contractorName"] as? String).orEmpty(),
        contractorAddress = (data["contractorAddress"] as? String).orEmpty(),
        principalEmployer = (data["principalEmployer"] as? String).orEmpty(),
        siteOffice = (data["siteOffice"] as? String).orEmpty(),
        attendance = attendanceList,
        elRecords = elList,
        slipEdits = slipList,
        allowanceRules = ruleList,
        allowanceOverrides = overrideList
      )
    }
  }
}

data class AllowanceLine(
  val ruleId: String,
  val name: String,
  val ruleType: String,
  val effectiveValue: Double,
  val enabled: Boolean,
  val amount: Double
)

data class WageCalculation(
  val worker: Worker,
  val month: String,
  val presentCount: Int,
  val halfDayCount: Int,
  val absentCount: Int,
  val weeklyOffCount: Int,
  val wopCount: Int,
  val phCount: Int,
  val holCount: Int,
  val elFromAttendanceCount: Int,
  val paidDays: Double,
  val otHours: Double,
  val basicPay: Double,
  val otPay: Double,
  val phPay: Double,
  val elDays: Double,
  val elRate: Double,
  val elPay: Double,
  val allowanceLines: List<AllowanceLine>,
  val totalRuleAllowances: Double,
  val otherAllow: Double,
  val grossWages: Double,
  val advance: Double,
  val profTax: Double,
  val pf: Double,
  val esic: Double,
  val canteen: Double,
  val lwf: Double,
  val totalDeductions: Double,
  val netPayment: Double,
  val nature: String,
  val contractorName: String,
  val contractorAddress: String,
  val principalEmployer: String,
  val siteOffice: String
)

data class ImportedAttendanceRow(
  val rawIdOrName: String,
  val matchedWorkerId: String?,
  val matchedWorkerName: String?,
  val date: String,
  val month: String,
  val status: String,
  val inTime: String,
  val outTime: String,
  val otHours: Double,
  val matched: Boolean
)
