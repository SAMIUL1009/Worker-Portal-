package com.example.data

import android.content.Context
import com.example.R
import com.example.domain.ExcelTimesheetParser
import com.example.domain.WageCalculator
import com.example.model.AllowanceOverride
import com.example.model.AllowanceRule
import com.example.model.AttendanceEntry
import com.example.model.AttendanceStatus
import com.example.model.EarnedLeaveRecord
import com.example.model.PortalProfile
import com.example.model.SlipEdit
import com.example.model.Worker
import com.example.model.WorkerSessionLink
import com.example.model.WorkerViewData
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class PortalRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  private fun portalDoc(portalId: String): DocumentReference =
    db.collection("portals").document(portalId)

  private fun sanitizeDocId(raw: String): String {
    val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
    return cleaned.take(120).ifBlank { "doc_${System.currentTimeMillis()}" }
  }

  private fun <T> Flow<T>.unwrapFirestoreErrors(uid: String, op: OperationType, path: String): Flow<T> =
    catch { error ->
      val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
      if (firestoreError == null && error is CancellationException) throw error
      val exceptionToLog = firestoreError ?: (error as? Exception)
      if (exceptionToLog != null && auth.currentUser?.uid == uid) {
        handleFirestoreError(exceptionToLog, op, path)
      }
      throw error
    }

  fun observeProfile(userId: String): Flow<PortalProfile?> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user changed." }
    val path = "portals/$uid"
    emitAll(
      portalDoc(uid)
        .snapshots()
        .map { snap -> snap.toObject(PortalProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .unwrapFirestoreErrors(uid, OperationType.GET, path)
    )
  }

  fun observeWorkers(userId: String): Flow<List<Worker>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user changed." }
    val path = "portals/$uid/workers"
    emitAll(
      portalDoc(uid).collection("workers")
        .snapshots()
        .map { snap ->
          snap.toObjects(Worker::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.workerId }
        }
        .unwrapFirestoreErrors(uid, OperationType.LIST, path)
    )
  }

  fun observeWorkerView(portalId: String, workerDocId: String): Flow<WorkerViewData?> = flow {
    val uid = requireUserId()
    val path = "portals/$portalId/workerViews/$workerDocId"
    emitAll(
      portalDoc(portalId).collection("workerViews").document(workerDocId)
        .snapshots()
        .map { snap -> WorkerViewData.fromSnapshot(snap) }
        .unwrapFirestoreErrors(uid, OperationType.GET, path)
    )
  }

  fun observeAttendance(userId: String): Flow<List<AttendanceEntry>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user changed." }
    val path = "portals/$uid/attendance"
    emitAll(
      portalDoc(uid).collection("attendance")
        .snapshots()
        .map { snap ->
          snap.toObjects(AttendanceEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.date }
        }
        .unwrapFirestoreErrors(uid, OperationType.LIST, path)
    )
  }

  fun observeElRecords(userId: String): Flow<List<EarnedLeaveRecord>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user changed." }
    val path = "portals/$uid/elRecords"
    emitAll(
      portalDoc(uid).collection("elRecords")
        .snapshots()
        .map { snap -> snap.toObjects(EarnedLeaveRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .unwrapFirestoreErrors(uid, OperationType.LIST, path)
    )
  }

  fun observeSlipEdits(userId: String): Flow<List<SlipEdit>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user changed." }
    val path = "portals/$uid/slipEdits"
    emitAll(
      portalDoc(uid).collection("slipEdits")
        .snapshots()
        .map { snap -> snap.toObjects(SlipEdit::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .unwrapFirestoreErrors(uid, OperationType.LIST, path)
    )
  }

  fun observeAllowanceRules(userId: String): Flow<List<AllowanceRule>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user changed." }
    val path = "portals/$uid/allowanceRules"
    emitAll(
      portalDoc(uid).collection("allowanceRules")
        .snapshots()
        .map { snap ->
          snap.toObjects(AllowanceRule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.sortOrder }
        }
        .unwrapFirestoreErrors(uid, OperationType.LIST, path)
    )
  }

  fun observeAllowanceOverrides(userId: String): Flow<List<AllowanceOverride>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user changed." }
    val path = "portals/$uid/allowanceOverrides"
    emitAll(
      portalDoc(uid).collection("allowanceOverrides")
        .snapshots()
        .map { snap -> snap.toObjects(AllowanceOverride::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .unwrapFirestoreErrors(uid, OperationType.LIST, path)
    )
  }

  private suspend fun resolveOrCreatePortalCode(uid: String): String {
    val candidates = listOf(
      portalCodeForUid(uid),
      "WP" + sha256Hex("portalCode2:$uid").take(8).uppercase(Locale.ROOT)
    )
    for (candidate in candidates) {
      val codeRef = db.collection("portalCodes").document(candidate)
      val snap = codeRef.get().await()
      if (!snap.exists()) {
        codeRef.set(
          mapOf(
            "portalId" to uid,
            "ownerUid" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
        return candidate
      } else if (snap.getString("ownerUid") == uid) {
        return candidate
      }
    }
    return candidates.last()
  }

  suspend fun ensureWorkspaceInitialized(displayName: String, email: String?): Result<Unit> {
    var path = "portals/${auth.currentUser?.uid ?: "unauth"}"
    return try {
      val uid = requireUserId()
      val portalRef = portalDoc(uid)
      path = portalRef.path
      val snap = portalRef.get().await()

      // Check for legacy /users/{uid} workspace to migrate transparently on first launch after upgrade
      val legacyUserRef = db.collection("users").document(uid)
      val legacyProfileSnap = runCatching { legacyUserRef.get().await() }.getOrNull()

      if (!snap.exists()) {
        val portalCode = resolveOrCreatePortalCode(uid)
        val safeName = (legacyProfileSnap?.getString("displayName") ?: displayName)
          .trim().take(80).ifBlank { "Site Admin" }
        val payload = buildMap<String, Any> {
          put("ownerUid", uid)
          put("portalCode", portalCode)
          put("displayName", safeName)
          (legacyProfileSnap?.getString("email") ?: email)
            ?.trim()?.take(160)?.takeIf { it.isNotEmpty() }?.let { put("email", it) }
          put("active", legacyProfileSnap?.getBoolean("active") ?: true)
          put(
            "adminPasswordHash",
            legacyProfileSnap?.getString("adminPasswordHash")?.takeIf { it.length == 64 }
              ?: sha256Hex("admin123")
          )
          put(
            "contractorName",
            legacyProfileSnap?.getString("contractorName") ?: "M/S Contractor & Engineering Works"
          )
          put(
            "contractorAddress",
            legacyProfileSnap?.getString("contractorAddress") ?: "Industrial Area, Site Sector - II"
          )
          put(
            "principalEmployer",
            legacyProfileSnap?.getString("principalEmployer") ?: "UltraTech Cement Works (Principal Employer)"
          )
          put(
            "siteOffice",
            legacyProfileSnap?.getString("siteOffice") ?: "Main Plant Gate Site Office"
          )
          put("createdAt", FieldValue.serverTimestamp())
          put("updatedAt", FieldValue.serverTimestamp())
        }
        portalRef.set(payload).await()
      } else {
        // Ensure portalCode index exists
        val existingCode = snap.getString("portalCode").orEmpty()
        if (existingCode.isNotBlank()) {
          val codeRef = db.collection("portalCodes").document(existingCode)
          if (!codeRef.get().await().exists()) {
            codeRef.set(
              mapOf(
                "portalId" to uid,
                "ownerUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
              )
            ).await()
          }
        }
      }

      val existingWorkers = portalRef.collection("workers").limit(1).get().await()
      if (existingWorkers.isEmpty && legacyProfileSnap != null && legacyProfileSnap.exists()) {
        migrateLegacyCollections(uid, legacyUserRef, portalRef)
      } else {
        // Ensure claims & workerViews exist for all current workers (self-healing upgrade)
        val allWorkers = portalRef.collection("workers").get().await()
          .toObjects(Worker::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        if (allWorkers.isNotEmpty()) {
          val claimsSnap = portalRef.collection("workerClaims").limit(1).get().await()
          val viewsSnap = portalRef.collection("workerViews").limit(1).get().await()
          if (claimsSnap.isEmpty || viewsSnap.isEmpty) {
            for (w in allWorkers) {
              val wDocId = sanitizeDocId(w.id.ifBlank { w.workerId })
              ensureClaimDocument(uid, wDocId, w.workerId, w.passwordHash)
            }
            republishWorkerViews(uid, allWorkers.map { it.workerId }.toSet())
          }
        }
      }

      val rulesSnap = portalRef.collection("allowanceRules").limit(1).get().await()
      if (rulesSnap.isEmpty) {
        val batch = db.batch()
        for (spec in WageCalculator.defaultAllowanceRuleSpecs) {
          val ruleRef = portalRef.collection("allowanceRules").document(spec.docId)
          batch.set(
            ruleRef,
            mapOf(
              "name" to spec.name,
              "ruleType" to spec.ruleType,
              "value" to spec.value,
              "sortOrder" to spec.sortOrder,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp()
            )
          )
        }
        batch.commit().await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  private suspend fun migrateLegacyCollections(
    uid: String,
    legacyRef: DocumentReference,
    portalRef: DocumentReference
  ) {
    val legacyWorkers = runCatching {
      legacyRef.collection("workers").get().await()
        .toObjects(Worker::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    }.getOrDefault(emptyList())

    val legacyAttendance = runCatching {
      legacyRef.collection("attendance").get().await()
        .toObjects(AttendanceEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    }.getOrDefault(emptyList())

    val legacyEl = runCatching {
      legacyRef.collection("elRecords").get().await()
        .toObjects(EarnedLeaveRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    }.getOrDefault(emptyList())

    val legacySlips = runCatching {
      legacyRef.collection("slipEdits").get().await()
        .toObjects(SlipEdit::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    }.getOrDefault(emptyList())

    val legacyRules = runCatching {
      legacyRef.collection("allowanceRules").get().await()
        .toObjects(AllowanceRule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    }.getOrDefault(emptyList())

    val legacyOverrides = runCatching {
      legacyRef.collection("allowanceOverrides").get().await()
        .toObjects(AllowanceOverride::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    }.getOrDefault(emptyList())

    if (legacyRules.isNotEmpty()) {
      for (chunk in legacyRules.chunked(200)) {
        val b = db.batch()
        for (r in chunk) {
          b.set(
            portalRef.collection("allowanceRules").document(sanitizeDocId(r.id.ifBlank { r.name })),
            mapOf(
              "name" to r.name,
              "ruleType" to r.ruleType,
              "value" to r.value,
              "sortOrder" to r.sortOrder,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp()
            )
          )
        }
        b.commit().await()
      }
    }

    if (legacyWorkers.isNotEmpty()) {
      for (w in legacyWorkers) {
        val docId = sanitizeDocId(w.id.ifBlank { w.workerId })
        portalRef.collection("workers").document(docId).set(
          mapOf(
            "workerId" to w.workerId,
            "name" to w.name,
            "passwordHash" to w.passwordHash,
            "dailyRate" to w.dailyRate,
            "otRate" to w.otRate,
            "otherAllow" to w.otherAllow,
            "nature" to w.nature,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
        ensureClaimDocument(uid, docId, w.workerId, w.passwordHash)
      }
    }

    for (chunk in legacyAttendance.chunked(200)) {
      val b = db.batch()
      for (a in chunk) {
        val docId = sanitizeDocId(a.id.ifBlank { "${a.workerId}_${a.date}" })
        b.set(
          portalRef.collection("attendance").document(docId),
          mapOf(
            "workerId" to a.workerId,
            "month" to a.month,
            "date" to a.date,
            "status" to a.status,
            "inTime" to a.inTime,
            "outTime" to a.outTime,
            "otHours" to a.otHours,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )
      }
      b.commit().await()
    }

    for (el in legacyEl) {
      val docId = sanitizeDocId(el.id.ifBlank { "${el.workerId}_${el.month}" })
      portalRef.collection("elRecords").document(docId).set(
        mapOf(
          "workerId" to el.workerId,
          "month" to el.month,
          "elDays" to el.elDays,
          "elRate" to el.elRate,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).await()
    }

    for (s in legacySlips) {
      val docId = sanitizeDocId(s.id.ifBlank { "${s.workerId}_${s.month}" })
      portalRef.collection("slipEdits").document(docId).set(
        mapOf(
          "workerId" to s.workerId,
          "month" to s.month,
          "nature" to s.nature,
          "advance" to s.advance,
          "profTax" to s.profTax,
          "pf" to s.pf,
          "esic" to s.esic,
          "canteen" to s.canteen,
          "lwf" to s.lwf,
          "contractorName" to s.contractorName,
          "contractorAddress" to s.contractorAddress,
          "principalEmployer" to s.principalEmployer,
          "siteOffice" to s.siteOffice,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).await()
    }

    for (ov in legacyOverrides) {
      val docId = sanitizeDocId(ov.id.ifBlank { "${ov.workerId}_${ov.ruleId}" })
      portalRef.collection("allowanceOverrides").document(docId).set(
        mapOf(
          "workerId" to ov.workerId,
          "ruleId" to ov.ruleId,
          "enabled" to ov.enabled,
          "customValue" to ov.customValue,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).await()
    }

    if (legacyWorkers.isNotEmpty()) {
      republishWorkerViews(uid, legacyWorkers.map { it.workerId }.toSet())
    }
  }

  private suspend fun ensureClaimDocument(
    portalId: String,
    workerDocId: String,
    workerId: String,
    passwordHash: String
  ) {
    if (passwordHash.length != 64 || workerId.isBlank()) return
    val token = claimTokenFor(portalId, workerId, passwordHash)
    val claimRef = portalDoc(portalId).collection("workerClaims").document(token)
    val snap = claimRef.get().await()
    if (snap.exists()) {
      claimRef.update(
        mapOf(
          "workerId" to workerId,
          "workerDocId" to workerDocId,
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).await()
    } else {
      claimRef.set(
        mapOf(
          "workerId" to workerId,
          "workerDocId" to workerDocId,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).await()
    }
  }

  /**
   * Republishes self-contained `workerViews/{workerDocId}` bundles so workers signed in on
   * any mobile phone can read their attendance, EL, slip deductions, and wage totals securely
   * in a single document stream (`allow get`).
   */
  private suspend fun republishWorkerViews(portalId: String, onlyWorkerIds: Set<String>? = null) {
    val portalRef = portalDoc(portalId)
    val profile = portalRef.get().await()
      .toObject(PortalProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    val contractorName = profile?.contractorName.orEmpty().ifBlank { "M/S Contractor & Engineering Works" }.take(120)
    val contractorAddress = profile?.contractorAddress.orEmpty().ifBlank { "Industrial Area, Site Sector - II" }.take(200)
    val principalEmployer = profile?.principalEmployer.orEmpty().ifBlank { "UltraTech Cement Works (Principal Employer)" }.take(150)
    val siteOffice = profile?.siteOffice.orEmpty().ifBlank { "Main Plant Gate Site Office" }.take(120)

    val allWorkers = portalRef.collection("workers").get().await()
      .toObjects(Worker::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    val targetWorkers = if (onlyWorkerIds == null) {
      allWorkers
    } else {
      allWorkers.filter { it.workerId in onlyWorkerIds }
    }
    if (targetWorkers.isEmpty()) return

    val allAttendance = portalRef.collection("attendance").get().await()
      .toObjects(AttendanceEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    val allEl = portalRef.collection("elRecords").get().await()
      .toObjects(EarnedLeaveRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    val allSlips = portalRef.collection("slipEdits").get().await()
      .toObjects(SlipEdit::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    val allRules = portalRef.collection("allowanceRules").get().await()
      .toObjects(AllowanceRule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      .sortedBy { it.sortOrder }
      .take(50)
    val allOverrides = portalRef.collection("allowanceOverrides").get().await()
      .toObjects(AllowanceOverride::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

    val ruleMaps = allRules.map { r ->
      mapOf(
        "ruleId" to r.id,
        "name" to r.name,
        "ruleType" to r.ruleType,
        "value" to r.value,
        "sortOrder" to r.sortOrder
      )
    }

    for (w in targetWorkers) {
      val docId = sanitizeDocId(w.id.ifBlank { w.workerId })
      val attMaps = allAttendance
        .filter { it.workerId == w.workerId }
        .sortedByDescending { it.date }
        .take(400)
        .map { a ->
          mapOf(
            "id" to a.id.ifBlank { "${a.workerId}_${a.date}" },
            "workerId" to a.workerId,
            "month" to a.month,
            "date" to a.date,
            "status" to a.status,
            "inTime" to a.inTime,
            "outTime" to a.outTime,
            "otHours" to a.otHours
          )
        }
      val elMaps = allEl
        .filter { it.workerId == w.workerId }
        .sortedByDescending { it.month }
        .take(60)
        .map { e ->
          mapOf(
            "workerId" to e.workerId,
            "month" to e.month,
            "elDays" to e.elDays,
            "elRate" to e.elRate
          )
        }
      val slipMaps = allSlips
        .filter { it.workerId == w.workerId }
        .sortedByDescending { it.month }
        .take(60)
        .map { s ->
          mapOf(
            "workerId" to s.workerId,
            "month" to s.month,
            "nature" to s.nature,
            "advance" to s.advance,
            "profTax" to s.profTax,
            "pf" to s.pf,
            "esic" to s.esic,
            "canteen" to s.canteen,
            "lwf" to s.lwf,
            "contractorName" to s.contractorName,
            "contractorAddress" to s.contractorAddress,
            "principalEmployer" to s.principalEmployer,
            "siteOffice" to s.siteOffice
          )
        }
      val ovMaps = allOverrides
        .filter { it.workerId == w.workerId }
        .take(50)
        .map { o ->
          mapOf(
            "workerId" to o.workerId,
            "ruleId" to o.ruleId,
            "enabled" to o.enabled,
            "customValue" to o.customValue
          )
        }

      val viewRef = portalRef.collection("workerViews").document(docId)
      val existingView = viewRef.get().await()
      val mutableFields = mapOf(
        "workerId" to w.workerId,
        "name" to w.name,
        "passwordHash" to w.passwordHash,
        "dailyRate" to w.dailyRate,
        "otRate" to w.otRate,
        "otherAllow" to w.otherAllow,
        "nature" to w.nature,
        "contractorName" to contractorName,
        "contractorAddress" to contractorAddress,
        "principalEmployer" to principalEmployer,
        "siteOffice" to siteOffice,
        "attendanceItems" to attMaps,
        "elItems" to elMaps,
        "slipEditItems" to slipMaps,
        "allowanceRuleItems" to ruleMaps,
        "allowanceOverrideItems" to ovMaps,
        "updatedAt" to FieldValue.serverTimestamp()
      )
      if (existingView.exists()) {
        viewRef.update(mutableFields).await()
      } else {
        viewRef.set(mutableFields + ("createdAt" to FieldValue.serverTimestamp())).await()
      }
    }
  }

  /**
   * Authenticates a worker on ANY mobile device using Portal Code + Worker ID + Password,
   * verifies the cryptographic claim token under `/portals/{portalId}/workerClaims/{claimToken}`,
   * and registers `/portals/{portalId}/workerMembers/{uid}` so the worker can stream their own
   * `workerViews/{workerDocId}` document.
   */
  suspend fun authenticateAndLinkWorker(
    portalCodeInput: String,
    workerIdInput: String,
    password: String
  ): Result<WorkerSessionLink> {
    var path = "portalCodes"
    return try {
      val uid = requireUserId()
      val cleanWorkerInput = workerIdInput.trim()
      if (cleanWorkerInput.isEmpty() || password.isEmpty()) {
        return Result.failure(IllegalArgumentException("INVALID_WORKER_CREDENTIALS"))
      }

      val cleanCode = portalCodeInput.trim().uppercase(Locale.ROOT)
      val portalId: String
      val resolvedCode: String

      if (cleanCode.isEmpty()) {
        // Fallback for same-Google-account testing on Admin's own device
        val ownSnap = portalDoc(uid).get().await()
        if (!ownSnap.exists()) {
          return Result.failure(IllegalArgumentException("PORTAL_CODE_REQUIRED"))
        }
        portalId = uid
        resolvedCode = ownSnap.getString("portalCode").orEmpty()
      } else {
        if (!Regex("^[a-zA-Z0-9_\\-]{4,20}$").matches(cleanCode)) {
          return Result.failure(IllegalArgumentException("INVALID_PORTAL_CODE"))
        }
        val codeRef = db.collection("portalCodes").document(cleanCode)
        path = codeRef.path
        val codeSnap = codeRef.get().await()
        if (!codeSnap.exists()) {
          return Result.failure(IllegalArgumentException("INVALID_PORTAL_CODE"))
        }
        portalId = codeSnap.getString("portalId")
          ?: return Result.failure(IllegalArgumentException("INVALID_PORTAL_CODE"))
        resolvedCode = cleanCode
      }

      val passwordHash = sha256Hex(password)
      val claimToken = claimTokenFor(portalId, cleanWorkerInput, passwordHash)
      val claimRef = portalDoc(portalId).collection("workerClaims").document(claimToken)
      path = claimRef.path
      val claimSnap = claimRef.get().await()
      if (!claimSnap.exists()) {
        return Result.failure(IllegalArgumentException("INVALID_WORKER_CREDENTIALS"))
      }

      val workerDocId = claimSnap.getString("workerDocId")
        ?: return Result.failure(IllegalArgumentException("INVALID_WORKER_CREDENTIALS"))
      val canonicalWorkerId = claimSnap.getString("workerId")
        ?: return Result.failure(IllegalArgumentException("INVALID_WORKER_CREDENTIALS"))

      val memberRef = portalDoc(portalId).collection("workerMembers").document(uid)
      path = memberRef.path
      val existingMember = memberRef.get().await()
      if (existingMember.exists()) {
        memberRef.update(
          mapOf(
            "workerId" to canonicalWorkerId,
            "workerDocId" to workerDocId,
            "claimToken" to claimToken,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      } else {
        memberRef.set(
          mapOf(
            "memberUid" to uid,
            "workerId" to canonicalWorkerId,
            "workerDocId" to workerDocId,
            "claimToken" to claimToken,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      }

      Result.success(
        WorkerSessionLink(
          portalId = portalId,
          portalCode = resolvedCode,
          workerDocId = workerDocId,
          workerId = canonicalWorkerId
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, path)
      Result.failure(e)
    }
  }

  suspend fun updateAdminPassword(newPassword: String): Result<Unit> {
    var path = "portals/${auth.currentUser?.uid ?: "unauth"}"
    return try {
      val uid = requireUserId()
      require(newPassword.length >= 4) { "Admin password must be at least 4 characters." }
      val ref = portalDoc(uid)
      path = ref.path
      ref.update(
        mapOf(
          "adminPasswordHash" to sha256Hex(newPassword),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateContractorDefaults(
    contractorName: String,
    contractorAddress: String,
    principalEmployer: String,
    siteOffice: String
  ): Result<Unit> {
    var path = "portals/${auth.currentUser?.uid ?: "unauth"}"
    return try {
      val uid = requireUserId()
      val ref = portalDoc(uid)
      path = ref.path
      ref.update(
        mapOf(
          "contractorName" to contractorName.trim().take(120),
          "contractorAddress" to contractorAddress.trim().take(200),
          "principalEmployer" to principalEmployer.trim().take(150),
          "siteOffice" to siteOffice.trim().take(120),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).await()
      republishWorkerViews(uid, null)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun saveWorker(
    existingDocId: String?,
    workerId: String,
    name: String,
    plainPasswordOrBlank: String,
    existingPasswordHash: String?,
    dailyRate: Double,
    otRate: Double,
    otherAllow: Double,
    nature: String
  ): Result<Unit> {
    var path = "portals/${auth.currentUser?.uid ?: "unauth"}/workers"
    return try {
      val uid = requireUserId()
      val cleanId = workerId.trim().take(40)
      val cleanName = name.trim().take(80)
      require(cleanId.isNotEmpty()) { "Worker ID is required." }
      require(cleanName.isNotEmpty()) { "Worker Name is required." }
      require(dailyRate >= 0.0 && otRate >= 0.0 && otherAllow >= 0.0) { "Rates cannot be negative." }

      val passwordHash = when {
        plainPasswordOrBlank.isNotBlank() -> {
          require(plainPasswordOrBlank.length >= 6) { "Password must be at least 6 characters." }
          sha256Hex(plainPasswordOrBlank)
        }
        !existingPasswordHash.isNullOrBlank() && existingPasswordHash.length == 64 -> existingPasswordHash
        else -> throw IllegalArgumentException("Password (min 6 chars) is required for a new worker.")
      }

      val docId = sanitizeDocId(existingDocId?.takeIf { it.isNotBlank() } ?: cleanId)
      val portalRef = portalDoc(uid)
      val workerRef = portalRef.collection("workers").document(docId)
      path = workerRef.path

      val existingSnap = workerRef.get().await()
      val oldWorkerId = existingSnap.getString("workerId")
      val oldPasswordHash = existingSnap.getString("passwordHash")

      if (existingSnap.exists()) {
        workerRef.update(
          mapOf(
            "workerId" to cleanId,
            "name" to cleanName,
            "passwordHash" to passwordHash,
            "dailyRate" to dailyRate,
            "otRate" to otRate,
            "otherAllow" to otherAllow,
            "nature" to nature.trim().take(200),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      } else {
        workerRef.set(
          mapOf(
            "workerId" to cleanId,
            "name" to cleanName,
            "passwordHash" to passwordHash,
            "dailyRate" to dailyRate,
            "otRate" to otRate,
            "otherAllow" to otherAllow,
            "nature" to nature.trim().take(200),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      }

      if (!oldWorkerId.isNullOrBlank() && !oldPasswordHash.isNullOrBlank() && oldPasswordHash.length == 64) {
        val oldToken = claimTokenFor(uid, oldWorkerId, oldPasswordHash)
        val newToken = claimTokenFor(uid, cleanId, passwordHash)
        if (oldToken != newToken) {
          runCatching { portalRef.collection("workerClaims").document(oldToken).delete().await() }
        }
      }

      ensureClaimDocument(uid, docId, cleanId, passwordHash)
      republishWorkerViews(uid, setOf(cleanId))
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteWorker(workerDocId: String): Result<Unit> {
    var path = "portals/${auth.currentUser?.uid ?: "unauth"}/workers/$workerDocId"
    return try {
      val uid = requireUserId()
      val cleanDocId = sanitizeDocId(workerDocId)
      val portalRef = portalDoc(uid)
      val workerRef = portalRef.collection("workers").document(cleanDocId)
      val viewRef = portalRef.collection("workerViews").document(cleanDocId)
      path = workerRef.path

      val snap = workerRef.get().await()
      val workerId = snap.getString("workerId").orEmpty()
      val pwHash = snap.getString("passwordHash").orEmpty()

      val batch = db.batch()
      batch.delete(workerRef)
      batch.delete(viewRef)
      if (workerId.isNotBlank() && pwHash.length == 64) {
        val token = claimTokenFor(uid, workerId, pwHash)
        batch.delete(portalRef.collection("workerClaims").document(token))
      }
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun saveAttendanceBatch(entries: List<AttendanceEntry>): Result<Unit> {
    var path = "portals/${auth.currentUser?.uid ?: "unauth"}/attendance"
    return try {
      val uid = requireUserId()
      if (entries.isEmpty()) return Result.success(Unit)

      val affectedWorkers = mutableSetOf<String>()
      val colRef = portalDoc(uid).collection("attendance")
      for (chunk in entries.chunked(200)) {
        val batch = db.batch()
        for (entry in chunk) {
          val cleanWorkerId = entry.workerId.trim().take(40)
          val cleanDate = entry.date.trim()
          require(cleanWorkerId.isNotEmpty()) { "Worker ID required." }
          require(Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleanDate)) { "Invalid date format (YYYY-MM-DD)." }
          affectedWorkers += cleanWorkerId
          val month = cleanDate.take(7)
          val status = AttendanceStatus.fromCode(entry.status).code
          val ot = entry.otHours.coerceIn(0.0, 24.0)
          val docId = sanitizeDocId("${cleanWorkerId}_${cleanDate}")
          val docRef = colRef.document(docId)
          path = docRef.path

          val snap = docRef.get().await()
          if (snap.exists()) {
            batch.update(
              docRef,
              mapOf(
                "workerId" to cleanWorkerId,
                "month" to month,
                "date" to cleanDate,
                "status" to status,
                "inTime" to entry.inTime.trim().take(12),
                "outTime" to entry.outTime.trim().take(12),
                "otHours" to ot,
                "updatedAt" to FieldValue.serverTimestamp()
              )
            )
          } else {
            batch.set(
              docRef,
              mapOf(
                "workerId" to cleanWorkerId,
                "month" to month,
                "date" to cleanDate,
                "status" to status,
                "inTime" to entry.inTime.trim().take(12),
                "outTime" to entry.outTime.trim().take(12),
                "otHours" to ot,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
              )
            )
          }
        }
        batch.commit().await()
      }
      republishWorkerViews(uid, affectedWorkers)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteAttendance(entryId: String): Result<Unit> {
    var path = "portals/${auth.currentUser?.uid ?: "unauth"}/attendance/$entryId"
    return try {
      val uid = requireUserId()
      val docRef = portalDoc(uid).collection("attendance").document(sanitizeDocId(entryId))
      path = docRef.path
      val snap = docRef.get().await()
      val affectedWorkerId = snap.getString("workerId")
      docRef.delete().await()
      if (!affectedWorkerId.isNullOrBlank()) {
        republishWorkerViews(uid, setOf(affectedWorkerId))
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun saveElRecord(workerId: String, month: String, elDays: Double, elRate: Double): Result<Unit> {
    var path = "portals/${auth.currentUser?.uid ?: "unauth"}/elRecords"
    return try {
      val uid = requireUserId()
      val cleanWorkerId = workerId.trim().take(40)
      require(cleanWorkerId.isNotEmpty()) { "Worker ID required." }
      require(Regex("^\\d{4}-\\d{2}$").matches(month)) { "Invalid month format." }
      val clampedDays = elDays.coerceIn(0.0, 31.0)
      val clampedRate = elRate.coerceAtLeast(0.0)
      val docId = sanitizeDocId("${cleanWorkerId}_${month}")
      val docRef = portalDoc(uid).collection("elRecords").document(docId)
      path = docRef.path

      val snap = docRef.get().await()
      if (snap.exists()) {
        docRef.update(
          mapOf(
            "elDays" to clampedDays,
            "elRate" to clampedRate,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      } else {
        docRef.set(
          mapOf(
            "workerId" to cleanWorkerId,
            "month" to month,
            "elDays" to clampedDays,
            "elRate" to clampedRate,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      }
      republishWorkerViews(uid, setOf(cleanWorkerId))
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun saveSlipEditForWorker(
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
  ): Result<Unit> {
    var path = "portals/${auth.currentUser?.uid ?: "unauth"}/slipEdits"
    return try {
      val uid = requireUserId()
      val cleanWorkerId = worker.workerId.trim().take(40)
      val cleanNature = nature.trim().take(200)
      require(cleanWorkerId.isNotEmpty()) { "Worker ID required." }
      require(Regex("^\\d{4}-\\d{2}$").matches(month)) { "Invalid month format." }

      val portalRef = portalDoc(uid)
      val slipDocId = sanitizeDocId("${cleanWorkerId}_${month}")
      val slipRef = portalRef.collection("slipEdits").document(slipDocId)
      val workerDocId = sanitizeDocId(worker.id.ifBlank { cleanWorkerId })
      val workerRef = portalRef.collection("workers").document(workerDocId)
      path = slipRef.path

      val slipSnap = slipRef.get().await()
      val workerSnap = workerRef.get().await()

      val batch = db.batch()
      if (slipSnap.exists()) {
        batch.update(
          slipRef,
          mapOf(
            "nature" to cleanNature,
            "advance" to advance.coerceAtLeast(0.0),
            "profTax" to profTax.coerceAtLeast(0.0),
            "pf" to pf.coerceAtLeast(0.0),
            "esic" to esic.coerceAtLeast(0.0),
            "canteen" to canteen.coerceAtLeast(0.0),
            "lwf" to lwf.coerceAtLeast(0.0),
            "contractorName" to contractorName.trim().take(120),
            "contractorAddress" to contractorAddress.trim().take(200),
            "principalEmployer" to principalEmployer.trim().take(150),
            "siteOffice" to siteOffice.trim().take(120),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )
      } else {
        batch.set(
          slipRef,
          mapOf(
            "workerId" to cleanWorkerId,
            "month" to month,
            "nature" to cleanNature,
            "advance" to advance.coerceAtLeast(0.0),
            "profTax" to profTax.coerceAtLeast(0.0),
            "pf" to pf.coerceAtLeast(0.0),
            "esic" to esic.coerceAtLeast(0.0),
            "canteen" to canteen.coerceAtLeast(0.0),
            "lwf" to lwf.coerceAtLeast(0.0),
            "contractorName" to contractorName.trim().take(120),
            "contractorAddress" to contractorAddress.trim().take(200),
            "principalEmployer" to principalEmployer.trim().take(150),
            "siteOffice" to siteOffice.trim().take(120),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )
      }

      if (workerSnap.exists()) {
        batch.update(
          workerRef,
          mapOf("nature" to cleanNature, "updatedAt" to FieldValue.serverTimestamp())
        )
      }
      batch.commit().await()
      republishWorkerViews(uid, setOf(cleanWorkerId))
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun saveAllowanceRule(
    ruleId: String?,
    name: String,
    ruleType: String,
    value: Double,
    sortOrder: Long
  ): Result<Unit> {
    var path = "portals/${auth.currentUser?.uid ?: "unauth"}/allowanceRules"
    return try {
      val uid = requireUserId()
      val cleanName = name.trim().take(60)
      require(cleanName.isNotEmpty()) { "Rule name is required." }
      val cleanType = if (ruleType == "percent") "percent" else "fixed"
      val docId = sanitizeDocId(ruleId?.takeIf { it.isNotBlank() } ?: cleanName.lowercase())
      val docRef = portalDoc(uid).collection("allowanceRules").document(docId)
      path = docRef.path

      val snap = docRef.get().await()
      if (snap.exists()) {
        docRef.update(
          mapOf(
            "name" to cleanName,
            "ruleType" to cleanType,
            "value" to value.coerceAtLeast(0.0),
            "sortOrder" to sortOrder.coerceIn(0L, 1000L),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      } else {
        docRef.set(
          mapOf(
            "name" to cleanName,
            "ruleType" to cleanType,
            "value" to value.coerceAtLeast(0.0),
            "sortOrder" to sortOrder.coerceIn(0L, 1000L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      }
      republishWorkerViews(uid, null)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteAllowanceRule(ruleId: String): Result<Unit> {
    var path = "portals/${auth.currentUser?.uid ?: "unauth"}/allowanceRules/$ruleId"
    return try {
      val uid = requireUserId()
      val docRef = portalDoc(uid).collection("allowanceRules").document(sanitizeDocId(ruleId))
      path = docRef.path
      docRef.delete().await()
      republishWorkerViews(uid, null)
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun saveAllowanceOverride(
    workerId: String,
    ruleId: String,
    enabled: Boolean,
    customValue: Double
  ): Result<Unit> {
    var path = "portals/${auth.currentUser?.uid ?: "unauth"}/allowanceOverrides"
    return try {
      val uid = requireUserId()
      val cleanWorkerId = workerId.trim().take(40)
      val cleanRuleId = ruleId.trim().take(64)
      require(cleanWorkerId.isNotEmpty() && cleanRuleId.isNotEmpty())
      val docId = sanitizeDocId("${cleanWorkerId}_${cleanRuleId}")
      val docRef = portalDoc(uid).collection("allowanceOverrides").document(docId)
      path = docRef.path

      val snap = docRef.get().await()
      if (snap.exists()) {
        docRef.update(
          mapOf(
            "enabled" to enabled,
            "customValue" to customValue.coerceAtLeast(0.0),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      } else {
        docRef.set(
          mapOf(
            "workerId" to cleanWorkerId,
            "ruleId" to cleanRuleId,
            "enabled" to enabled,
            "customValue" to customValue.coerceAtLeast(0.0),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      }
      republishWorkerViews(uid, setOf(cleanWorkerId))
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  companion object {
    fun portalCodeForUid(uid: String): String =
      "WP" + sha256Hex("portalCode:$uid").take(6).uppercase(Locale.ROOT)

    fun claimTokenFor(portalId: String, workerId: String, passwordHash: String): String {
      val normWorker = ExcelTimesheetParser.normalizeKey(workerId)
      return sha256Hex("${portalId}|${normWorker}|${passwordHash}")
    }
  }
}
