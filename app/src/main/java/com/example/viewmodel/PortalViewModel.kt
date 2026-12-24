package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PortalRepository
import com.example.data.sha256Hex
import com.example.domain.ExcelTimesheetParser
import com.example.domain.WageCalculator
import com.example.model.AdminTab
import com.example.model.AllowanceOverride
import com.example.model.AllowanceRule
import com.example.model.AppLanguage
import com.example.model.AttendanceEntry
import com.example.model.EarnedLeaveRecord
import com.example.model.ImportedAttendanceRow
import com.example.model.PortalProfile
import com.example.model.PortalRole
import com.example.model.SlipEdit
import com.example.model.UiState
import com.example.model.WageCalculation
import com.example.model.Worker
import com.example.model.WorkerSessionLink
import com.example.model.WorkerViewData
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PortalSnapshot(
  val profile: PortalProfile? = null,
  val workers: List<Worker> = emptyList(),
  val workerViews: List<Worker> = emptyList(),
  val attendance: List<AttendanceEntry> = emptyList(),
  val elRecords: List<EarnedLeaveRecord> = emptyList(),
  val slipEdits: List<SlipEdit> = emptyList(),
  val allowanceRules: List<AllowanceRule> = emptyList(),
  val allowanceOverrides: List<AllowanceOverride> = emptyList()
)

class PortalViewModel(
  private val repository: PortalRepository,
  private val currentUserId: String,
  private val displayName: String,
  private val email: String?
) : ViewModel() {

  private fun <T> Flow<T>.toUiStateFlow(label: String, initial: UiState<T> = UiState.Loading): StateFlow<UiState<T>> =
    map<T, UiState<T>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing $label", rootError)
        emit(UiState.Error(rootError.message ?: "Failed to sync $label"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = initial
      )

  val portalState: StateFlow<UiState<PortalSnapshot>> = combine(
    repository.observeProfile(currentUserId),
    repository.observeWorkers(currentUserId),
    repository.observeAttendance(currentUserId),
    repository.observeElRecords(currentUserId),
    repository.observeSlipEdits(currentUserId),
    repository.observeAllowanceRules(currentUserId),
    repository.observeAllowanceOverrides(currentUserId)
  ) { array ->
    @Suppress("UNCHECKED_CAST")
    PortalSnapshot(
      profile = array[0] as PortalProfile?,
      workers = array[1] as List<Worker>,
      workerViews = emptyList(),
      attendance = array[2] as List<AttendanceEntry>,
      elRecords = array[3] as List<EarnedLeaveRecord>,
      slipEdits = array[4] as List<SlipEdit>,
      allowanceRules = array[5] as List<AllowanceRule>,
      allowanceOverrides = array[6] as List<AllowanceOverride>
    )
  }.toUiStateFlow("portal")

  private val _workerSessionLink = MutableStateFlow<WorkerSessionLink?>(null)
  val workerSessionLink: StateFlow<WorkerSessionLink?> = _workerSessionLink.asStateFlow()

  @OptIn(ExperimentalCoroutinesApi::class)
  val workerViewState: StateFlow<UiState<WorkerViewData?>> = _workerSessionLink
    .flatMapLatest { link ->
      if (link == null) {
        flowOf(UiState.Success(null))
      } else {
        repository.observeWorkerView(link.portalId, link.workerDocId)
          .map<WorkerViewData?, UiState<WorkerViewData?>> { UiState.Success(it) }
          .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing workerView", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to sync worker data"))
          }
      }
    }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000L),
      initialValue = UiState.Success(null)
    )

  private val _role = MutableStateFlow(PortalRole.NONE)
  val role: StateFlow<PortalRole> = _role.asStateFlow()

  private val _loggedInWorkerId = MutableStateFlow<String?>(null)
  val loggedInWorkerId: StateFlow<String?> = _loggedInWorkerId.asStateFlow()

  private val _loginError = MutableStateFlow<String?>(null)
  val loginError: StateFlow<String?> = _loginError.asStateFlow()

  private val _isLoggingIn = MutableStateFlow(false)
  val isLoggingIn: StateFlow<Boolean> = _isLoggingIn.asStateFlow()

  private val _activeTab = MutableStateFlow(AdminTab.DASHBOARD)
  val activeTab: StateFlow<AdminTab> = _activeTab.asStateFlow()

  private val _selectedMonth = MutableStateFlow(currentMonthString())
  val selectedMonth: StateFlow<String> = _selectedMonth.asStateFlow()

  // Preserved selections across live snapshots and saveAttendance()!
  private val _attWorkerId = MutableStateFlow<String?>(null)
  val attWorkerId: StateFlow<String?> = _attWorkerId.asStateFlow()

  private val _payWorkerId = MutableStateFlow<String?>(null)
  val payWorkerId: StateFlow<String?> = _payWorkerId.asStateFlow()

  private val _importedPreview = MutableStateFlow<List<ImportedAttendanceRow>>(emptyList())
  val importedPreview: StateFlow<List<ImportedAttendanceRow>> = _importedPreview.asStateFlow()

  private val _actionMessage = MutableStateFlow<String?>(null)
  val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  init {
    viewModelScope.launch {
      repository.ensureWorkspaceInitialized(displayName, email)
    }
  }

  fun clearLoginError() {
    _loginError.value = null
  }

  fun clearActionMessage() {
    _actionMessage.value = null
  }

  fun selectTab(tab: AdminTab) {
    _activeTab.value = tab
  }

  fun setMonth(month: String) {
    _selectedMonth.value = month
  }

  fun setAttWorkerId(workerId: String) {
    _attWorkerId.value = workerId
  }

  fun setPayWorkerId(workerId: String) {
    _payWorkerId.value = workerId
  }

  fun loginAsAdmin(username: String, password: String, inactiveMsg: String, invalidMsg: String) {
    val snapshot = (portalState.value as? UiState.Success)?.data
    val profile = snapshot?.profile
    if (profile == null) {
      _loginError.value = "Workspace profile is still loading. Please wait."
      return
    }
    if (!profile.active) {
      _loginError.value = inactiveMsg
      return
    }
    val cleanUser = username.trim().lowercase(Locale.ROOT)
    val hash = sha256Hex(password)
    if (cleanUser == "admin" && hash == profile.adminPasswordHash) {
      _loginError.value = null
      _loggedInWorkerId.value = null
      _workerSessionLink.value = null
      _role.value = PortalRole.ADMIN
    } else {
      _loginError.value = invalidMsg
    }
  }

  fun loginAsWorker(
    context: Context,
    portalCode: String,
    workerId: String,
    password: String,
    invalidPortalCodeMsg: String,
    portalCodeRequiredMsg: String,
    invalidWorkerMsg: String
  ) {
    if (_isLoggingIn.value) return
    viewModelScope.launch {
      _isLoggingIn.value = true
      _loginError.value = null
      val res = repository.authenticateAndLinkWorker(portalCode, workerId, password)
      _isLoggingIn.value = false
      res.fold(
        onSuccess = { link ->
          saveLastWorkerPrefs(context, link.portalCode, link.workerId)
          _loginError.value = null
          _loggedInWorkerId.value = link.workerId
          _workerSessionLink.value = link
          _role.value = PortalRole.WORKER
        },
        onFailure = { err ->
          _loginError.value = when (err.message) {
            "INVALID_PORTAL_CODE" -> invalidPortalCodeMsg
            "PORTAL_CODE_REQUIRED" -> portalCodeRequiredMsg
            "INVALID_WORKER_CREDENTIALS" -> invalidWorkerMsg
            else -> err.message ?: invalidWorkerMsg
          }
        }
      )
    }
  }

  fun logoutPortalRole() {
    _role.value = PortalRole.NONE
    _loggedInWorkerId.value = null
    _workerSessionLink.value = null
    _loginError.value = null
  }

  fun resolveSelectedWorker(preferredId: String?, workers: List<Worker>): Worker? {
    if (workers.isEmpty()) return null
    if (!preferredId.isNullOrBlank()) {
      workers.firstOrNull { it.workerId == preferredId }?.let { return it }
    }
    return workers.first()
  }

  fun saveWorker(
    existingDocId: String?,
    workerId: String,
    name: String,
    plainPasswordOrBlank: String,
    existingPasswordHash: String?,
    dailyRate: Double,
    otRate: Double,
    otherAllow: Double,
    nature: String
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val res = repository.saveWorker(
        existingDocId = existingDocId,
        workerId = workerId,
        name = name,
        plainPasswordOrBlank = plainPasswordOrBlank,
        existingPasswordHash = existingPasswordHash,
        dailyRate = dailyRate,
        otRate = otRate,
        otherAllow = otherAllow,
        nature = nature
      )
      _isBusy.value = false
      res.fold(
        onSuccess = {
          if (_attWorkerId.value == null) _attWorkerId.value = workerId.trim()
          if (_payWorkerId.value == null) _payWorkerId.value = workerId.trim()
          _actionMessage.value = "Worker saved: $name ($workerId)"
        },
        onFailure = { err -> _actionMessage.value = err.message ?: "Failed to save worker" }
      )
    }
  }

  fun deleteWorker(workerDocId: String) {
    viewModelScope.launch {
      _isBusy.value = true
      val res = repository.deleteWorker(workerDocId)
      _isBusy.value = false
      res.fold(
        onSuccess = { _actionMessage.value = "Worker deleted" },
        onFailure = { err -> _actionMessage.value = err.message ?: "Failed to delete worker" }
      )
    }
  }

  fun saveManualAttendance(
    workerId: String,
    date: String,
    status: String,
    inTime: String,
    outTime: String,
    otHours: Double,
    successMsg: String
  ) {
    _attWorkerId.value = workerId
    viewModelScope.launch {
      _isBusy.value = true
      val entry = AttendanceEntry(
        workerId = workerId,
        month = date.take(7),
        date = date,
        status = status,
        inTime = inTime,
        outTime = outTime,
        otHours = otHours
      )
      val res = repository.saveAttendanceBatch(listOf(entry))
      _isBusy.value = false
      res.fold(
        onSuccess = { _actionMessage.value = successMsg },
        onFailure = { err -> _actionMessage.value = err.message ?: "Failed to save attendance" }
      )
    }
  }

  fun deleteAttendance(entryId: String) {
    viewModelScope.launch {
      val res = repository.deleteAttendance(entryId)
      res.onFailure { err -> _actionMessage.value = err.message ?: "Failed to delete entry" }
    }
  }

  fun parseTimesheetFile(input: InputStream, fileName: String, workers: List<Worker>) {
    try {
      val rows = ExcelTimesheetParser.parseStream(input, fileName, workers, _selectedMonth.value)
      _importedPreview.value = rows
      if (rows.isEmpty()) {
        _actionMessage.value = "No rows detected in $fileName"
      } else {
        val matchedCount = rows.count { it.matched }
        _actionMessage.value = "Parsed ${rows.size} rows ($matchedCount matched)"
      }
    } catch (e: Exception) {
      Log.e(TAG, "Failed parsing timesheet", e)
      _actionMessage.value = "Parse error: ${e.message}"
    }
  }

  fun saveAllMatchedAttendance(successMsg: String) {
    val matchedRows = _importedPreview.value.filter { it.matched && it.matchedWorkerId != null }
    if (matchedRows.isEmpty()) {
      _actionMessage.value = "No matched rows to save"
      return
    }
    viewModelScope.launch {
      _isBusy.value = true
      val entries = matchedRows.map { r ->
        AttendanceEntry(
          workerId = r.matchedWorkerId!!,
          month = r.month,
          date = r.date,
          status = r.status,
          inTime = r.inTime,
          outTime = r.outTime,
          otHours = r.otHours
        )
      }
      val res = repository.saveAttendanceBatch(entries)
      _isBusy.value = false
      res.fold(
        onSuccess = {
          _importedPreview.value = emptyList()
          _actionMessage.value = "$successMsg (${entries.size} entries)"
        },
        onFailure = { err -> _actionMessage.value = err.message ?: "Batch import failed" }
      )
    }
  }

  fun clearImportPreview() {
    _importedPreview.value = emptyList()
  }

  fun saveElRecord(workerId: String, month: String, elDays: Double, elRate: Double) {
    _payWorkerId.value = workerId
    viewModelScope.launch {
      _isBusy.value = true
      val res = repository.saveElRecord(workerId, month, elDays, elRate)
      _isBusy.value = false
      res.fold(
        onSuccess = { _actionMessage.value = "EL record saved for $workerId ($month)" },
        onFailure = { err -> _actionMessage.value = err.message ?: "Failed to save EL" }
      )
    }
  }

  fun saveSlipEditForWorker(
    worker: Worker,
    month: String,
    nature: String,
    advance: Double,
    profTax: Double,
    pf: Double,
    esic: Double,
    canteen: Double,
    lwf: Double,
    contractorName: String,
    contractorAddress: String,
    principalEmployer: String,
    siteOffice: String
  ) {
    _payWorkerId.value = worker.workerId
    viewModelScope.launch {
      _isBusy.value = true
      val res = repository.saveSlipEditForWorker(
        worker = worker,
        month = month,
        nature = nature,
        advance = advance,
        profTax = profTax,
        pf = pf,
        esic = esic,
        canteen = canteen,
        lwf = lwf,
        contractorName = contractorName,
        contractorAddress = contractorAddress,
        principalEmployer = principalEmployer,
        siteOffice = siteOffice
      )
      _isBusy.value = false
      res.fold(
        onSuccess = { _actionMessage.value = "Slip & Nature saved for ${worker.name}" },
        onFailure = { err -> _actionMessage.value = err.message ?: "Failed to save slip" }
      )
    }
  }

  fun saveAllowanceOverride(workerId: String, ruleId: String, enabled: Boolean, customValue: Double) {
    viewModelScope.launch {
      val res = repository.saveAllowanceOverride(workerId, ruleId, enabled, customValue)
      res.onFailure { err -> _actionMessage.value = err.message ?: "Failed to update override" }
    }
  }

  fun saveAllowanceRule(ruleId: String?, name: String, ruleType: String, value: Double, sortOrder: Long) {
    viewModelScope.launch {
      _isBusy.value = true
      val res = repository.saveAllowanceRule(ruleId, name, ruleType, value, sortOrder)
      _isBusy.value = false
      res.fold(
        onSuccess = { _actionMessage.value = "Allowance rule saved" },
        onFailure = { err -> _actionMessage.value = err.message ?: "Failed to save rule" }
      )
    }
  }

  fun deleteAllowanceRule(ruleId: String) {
    viewModelScope.launch {
      val res = repository.deleteAllowanceRule(ruleId)
      res.onFailure { err -> _actionMessage.value = err.message ?: "Failed to delete rule" }
    }
  }

  fun updateAdminPassword(newPassword: String) {
    viewModelScope.launch {
      _isBusy.value = true
      val res = repository.updateAdminPassword(newPassword)
      _isBusy.value = false
      res.fold(
        onSuccess = { _actionMessage.value = "Admin password updated" },
        onFailure = { err -> _actionMessage.value = err.message ?: "Failed to update password" }
      )
    }
  }

  fun updateContractorDefaults(
    contractorName: String,
    contractorAddress: String,
    principalEmployer: String,
    siteOffice: String
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val res = repository.updateContractorDefaults(contractorName, contractorAddress, principalEmployer, siteOffice)
      _isBusy.value = false
      res.fold(
        onSuccess = { _actionMessage.value = "Contractor defaults saved" },
        onFailure = { err -> _actionMessage.value = err.message ?: "Failed to save defaults" }
      )
    }
  }

  fun calculateWages(worker: Worker, month: String, snapshot: PortalSnapshot): WageCalculation {
    val elRec = snapshot.elRecords.firstOrNull { it.workerId == worker.workerId && it.month == month }
    val slipEdit = snapshot.slipEdits.firstOrNull { it.workerId == worker.workerId && it.month == month }
    return WageCalculator.calculate(
      worker = worker,
      month = month,
      attendance = snapshot.attendance,
      elRecord = elRec,
      slipEdit = slipEdit,
      rules = snapshot.allowanceRules,
      overrides = snapshot.allowanceOverrides,
      profile = snapshot.profile
    )
  }

  fun buildClipJsonPayload(entries: List<AttendanceEntry>, workers: List<Worker>): String {
    val workerMap = workers.associateBy { it.workerId }
    val arr = JSONArray()
    entries.forEach { e ->
      val w = workerMap[e.workerId]
      arr.put(
        JSONObject().apply {
          put("personId", e.workerId)
          put("personName", w?.name ?: e.workerId)
          put("scheduleDate", e.date)
          put("status", e.status)
          put("inPunch", e.inTime)
          put("outPunch", e.outTime)
          put("otApproved", e.otHours)
        }
      )
    }
    return arr.toString(2)
  }

  fun buildClipConsoleScript(entries: List<AttendanceEntry>, workers: List<Worker>): String {
    val json = buildClipJsonPayload(entries, workers)
    return """
      // Paste into https://clip.utclconnect.com DevTools Console
      (function(records){
        console.log('CLIP Sync Records:', records.length, records);
        window.__clipAttendancePayload = records;
        alert('Loaded ' + records.length + ' attendance records into window.__clipAttendancePayload');
      })($json);
    """.trimIndent()
  }

  fun buildClipCsv(entries: List<AttendanceEntry>, workers: List<Worker>): String {
    val workerMap = workers.associateBy { it.workerId }
    return buildString {
      appendLine("Person Id,Person Name,Schedule Date,Status,In Punch,Out Punch,OT Approved")
      entries.forEach { e ->
        val name = (workerMap[e.workerId]?.name ?: e.workerId).replace("\"", "\"\"")
        appendLine("${e.workerId},\"$name\",${e.date},${e.status},${e.inTime},${e.outTime},${e.otHours}")
      }
    }
  }

  companion object {
    private const val TAG = "PortalViewModel"

    fun currentMonthString(): String =
      SimpleDateFormat("yyyy-MM", Locale.ROOT).format(Date())

    fun todayDateString(): String =
      SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())

    fun saveLanguagePref(context: Context, lang: AppLanguage) {
      context.getSharedPreferences("portal_prefs", Context.MODE_PRIVATE)
        .edit()
        .putString("lang", lang.code)
        .apply()
    }

    fun loadLanguagePref(context: Context): AppLanguage {
      val code = context.getSharedPreferences("portal_prefs", Context.MODE_PRIVATE)
        .getString("lang", AppLanguage.EN.code)
      return if (code == AppLanguage.BN.code) AppLanguage.BN else AppLanguage.EN
    }

    fun saveLastWorkerPrefs(context: Context, portalCode: String, workerId: String) {
      context.getSharedPreferences("portal_prefs", Context.MODE_PRIVATE)
        .edit()
        .putString("last_worker_portal_code", portalCode)
        .putString("last_worker_id", workerId)
        .apply()
    }

    fun loadLastPortalCode(context: Context): String =
      context.getSharedPreferences("portal_prefs", Context.MODE_PRIVATE)
        .getString("last_worker_portal_code", "").orEmpty()

    fun loadLastWorkerId(context: Context): String =
      context.getSharedPreferences("portal_prefs", Context.MODE_PRIVATE)
        .getString("last_worker_id", "").orEmpty()
  }
}
