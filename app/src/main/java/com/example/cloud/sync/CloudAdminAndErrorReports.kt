package com.example.cloud

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await


internal suspend fun FirestoreCloudSyncManager.observeSubAdminAuthorization(db: FirebaseFirestore, adminUid: String) {
    db.collection("approved_admins").document(adminUid)
        .snapshots()
        .catch { err ->
            if (err is CancellationException) throw err
            val fe = err as? FirebaseFirestoreException
            if (fe?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                onAdminAuthorizationInvalidated?.invoke(AdminAccountStatus.REVOKED)
            }
        }
        .collect { doc ->
            if (doc.metadata.hasPendingWrites()) return@collect
            if (!doc.exists()) {
                if (!doc.metadata.isFromCache) {
                    onAdminAuthorizationInvalidated?.invoke(AdminAccountStatus.REVOKED)
                }
                return@collect
            }
            val record = FirestoreSyncMapper.approvedAdminFromSnapshot(doc) ?: return@collect
            if (record.status == AdminAccountStatus.PAUSED || record.status == AdminAccountStatus.REVOKED) {
                onAdminAuthorizationInvalidated?.invoke(record.status)
            }
        }
}

internal suspend fun FirestoreCloudSyncManager.observeSuperAdminConsole(db: FirebaseFirestore) {
    _isSuperAdminConsoleLoading.value = true
    kotlinx.coroutines.coroutineScope {
        launch {
            db.collection("admin_access_requests")
                .snapshots()
                .catch { err ->
                    _isSuperAdminConsoleLoading.value = false
                    if (err is CancellationException) throw err
                    handleFirestoreError(Exception(err), OperationType.LIST, "admin_access_requests")
                }
                .collect { snap ->
                    _isSuperAdminConsoleLoading.value = false
                    _adminAccessRequests.value = snap.documents
                        .mapNotNull { FirestoreSyncMapper.adminAccessRequestFromSnapshot(it) }
                        .sortedByDescending { it.requestedAtMillis }
                }
        }
        launch {
            db.collection("admin_activation_codes")
                .snapshots()
                .catch { err ->
                    if (err is CancellationException) throw err
                    handleFirestoreError(Exception(err), OperationType.LIST, "admin_activation_codes")
                }
                .collect { snap ->
                    _adminActivationCodes.value = snap.documents
                        .mapNotNull { FirestoreSyncMapper.adminActivationCodeFromSnapshot(it) }
                        .sortedByDescending { it.claimedAtMillis }
                }
        }
        launch {
            db.collection("approved_admins")
                .snapshots()
                .catch { err ->
                    if (err is CancellationException) throw err
                    handleFirestoreError(Exception(err), OperationType.LIST, "approved_admins")
                }
                .collect { snap ->
                    _approvedAdmins.value = snap.documents
                        .mapNotNull { FirestoreSyncMapper.approvedAdminFromSnapshot(it) }
                        .sortedByDescending { it.approvedAtMillis }
                }
        }
        launch {
            db.collection("error_reports")
                .snapshots()
                .catch { err ->
                    if (err is CancellationException) throw err
                    handleFirestoreError(Exception(err), OperationType.LIST, "error_reports")
                }
                .collect { snap ->
                    _errorReports.value = snap.documents
                        .mapNotNull { FirestoreSyncMapper.errorReportFromSnapshot(it) }
                        .sortedByDescending { it.timestampMillis }
                }
        }
    }
}

internal suspend fun FirestoreCloudSyncManager.resolveAdminAccessAfterGoogleSignInImpl(): AdminAccessResolution {
    val authUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        ?: return AdminAccessResolution.Failed(AdminActivationError.UNKNOWN, "Not signed in")
    val authEmail = authUser.email?.trim().orEmpty()
    if (authEmail.isBlank() || !authUser.isEmailVerified) {
        return AdminAccessResolution.Failed(AdminActivationError.EMAIL_MISMATCH, "Verified email required")
    }
    if (FirestoreCloudSyncManager.isSuperAdminEmail(authEmail)) {
        return AdminAccessResolution.AuthorizedSuperAdmin(authEmail)
    }
    val db = firestore ?: return AdminAccessResolution.Failed(AdminActivationError.NETWORK_ERROR)

    return try {
        val approvedSnap = db.collection("approved_admins").document(authUser.uid).get().await()
        val approvedRecord = FirestoreSyncMapper.approvedAdminFromSnapshot(approvedSnap)
        if (approvedRecord != null) {
            when (approvedRecord.status) {
                AdminAccountStatus.ACTIVE -> {
                    val codeEntry = runCatchingSuspend {
                        db.collection("admin_activation_codes").document(approvedRecord.activationCode).get().await()
                            .let { FirestoreSyncMapper.adminActivationCodeFromSnapshot(it) }
                    }.getOrNull()
                    if (codeEntry?.revoked == true) {
                        return AdminAccessResolution.BlockedStatus(
                            AdminAccountStatus.REVOKED,
                            "admin_gate_error_revoked"
                        )
                    }
                    if (codeEntry?.paused == true) {
                        return AdminAccessResolution.BlockedStatus(
                            AdminAccountStatus.PAUSED,
                            "admin_gate_error_paused"
                        )
                    }
                    runCatchingSuspend {
                        db.collection("approved_admins").document(authUser.uid).update(
                            mapOf(
                                "lastActiveAtMillis" to System.currentTimeMillis(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                    return AdminAccessResolution.AuthorizedSubAdmin(approvedRecord)
                }
                AdminAccountStatus.PAUSED -> {
                    return AdminAccessResolution.BlockedStatus(
                        AdminAccountStatus.PAUSED,
                        "admin_gate_error_paused"
                    )
                }
                AdminAccountStatus.REVOKED -> {
                    return AdminAccessResolution.BlockedStatus(
                        AdminAccountStatus.REVOKED,
                        "admin_gate_error_revoked"
                    )
                }
                else -> Unit
            }
        }

        val reqSnap = db.collection("admin_access_requests").document(authUser.uid).get().await()
        val req = FirestoreSyncMapper.adminAccessRequestFromSnapshot(reqSnap)
        if (req != null && req.status == AdminAccountStatus.REVOKED) {
            return AdminAccessResolution.BlockedStatus(
                AdminAccountStatus.REVOKED,
                "admin_gate_error_revoked"
            )
        }
        val suggested = req?.takeIf { it.status == AdminAccountStatus.APPROVED }
            ?.assignedCode
            ?.takeIf { AdminActivationCodec.isValidCodeFormat(it) }
        AdminAccessResolution.NeedsActivationOrRequest(
            existingRequest = req,
            suggestedCode = suggested
        )
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: FirebaseFirestoreException) {
        handleFirestoreError(e, OperationType.GET, "approved_admins/${authUser.uid}")
        val err = if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE) {
            AdminActivationError.NETWORK_ERROR
        } else {
            AdminActivationError.UNKNOWN
        }
        AdminAccessResolution.Failed(err, e.localizedMessage)
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "approved_admins/${authUser.uid}")
        AdminAccessResolution.Failed(AdminActivationError.UNKNOWN, e.localizedMessage)
    }
}

internal suspend fun FirestoreCloudSyncManager.submitAdminAccessRequestImpl(
    workspaceTitle: String,
    deviceInfo: String
): Result<AdminAccessRequest> {
    val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
    val authUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        ?: return Result.failure(IllegalStateException("Not signed in"))
    val email = authUser.email?.trim().orEmpty()
    if (email.isBlank() || !authUser.isEmailVerified) {
        return Result.failure(IllegalStateException("Verified email required"))
    }
    val uid = authUser.uid
    val displayName = authUser.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore('@')
    val now = System.currentTimeMillis()
    return try {
        val reqRef = db.collection("admin_access_requests").document(uid)
        val existingSnap = reqRef.get().await()
        val existing = FirestoreSyncMapper.adminAccessRequestFromSnapshot(existingSnap)
        if (existing != null && existing.status == AdminAccountStatus.APPROVED && existing.assignedCode.isNotBlank()) {
            return Result.success(existing)
        }
        if (existing != null && existing.status == AdminAccountStatus.REVOKED) {
            return Result.failure(IllegalStateException("REVOKED"))
        }
        val obj = AdminAccessRequest(
            applicantUid = uid,
            email = email.take(200),
            displayName = displayName.take(160),
            workspaceTitle = workspaceTitle.trim().take(120).ifBlank { displayName.take(120) },
            deviceInfo = deviceInfo.take(160),
            status = AdminAccountStatus.PENDING,
            assignedCode = "",
            requestedAtMillis = existing?.requestedAtMillis?.takeIf { it > 0L } ?: now,
            reviewedAtMillis = 0L
        )
        if (existingSnap.exists()) {
            reqRef.update(FirestoreSyncMapper.adminAccessRequestToMap(obj, includeCreatedAt = false)).await()
        } else {
            reqRef.set(FirestoreSyncMapper.adminAccessRequestToMap(obj, includeCreatedAt = true)).await()
        }
        Result.success(obj)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "admin_access_requests/$uid")
        Result.failure(e)
    }
}

internal suspend fun FirestoreCloudSyncManager.redeemAdminActivationCodeImpl(rawCode: String): AdminCodeRedeemResult {
    val normalized = AdminActivationCodec.normalizeActivationCode(rawCode)
        ?: return AdminCodeRedeemResult.Failed(AdminActivationError.INVALID_FORMAT)
    val db = firestore ?: return AdminCodeRedeemResult.Failed(AdminActivationError.NETWORK_ERROR)
    val authUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        ?: return AdminCodeRedeemResult.Failed(AdminActivationError.UNKNOWN, "Not signed in")
    val authEmail = authUser.email?.trim().orEmpty()
    if (authEmail.isBlank() || !authUser.isEmailVerified) {
        return AdminCodeRedeemResult.Failed(AdminActivationError.EMAIL_MISMATCH)
    }
    val uid = authUser.uid
    val displayName = authUser.displayName?.takeIf { it.isNotBlank() } ?: authEmail.substringBefore('@')
    val now = System.currentTimeMillis()

    return try {
        val codeRef = db.collection("admin_activation_codes").document(normalized)
        val codeSnap = codeRef.get().await()
        val codeEntry = FirestoreSyncMapper.adminActivationCodeFromSnapshot(codeSnap)
            ?: return AdminCodeRedeemResult.Failed(AdminActivationError.NOT_FOUND)

        if (codeEntry.revoked) {
            return AdminCodeRedeemResult.Failed(AdminActivationError.REVOKED)
        }
        if (codeEntry.paused) {
            return AdminCodeRedeemResult.Failed(AdminActivationError.PAUSED)
        }
        if (!codeEntry.targetEmail.trim().equals(authEmail, ignoreCase = true)) {
            return AdminCodeRedeemResult.Failed(AdminActivationError.EMAIL_MISMATCH)
        }
        if (codeEntry.assignedAdminUid.isNotBlank() && codeEntry.assignedAdminUid != uid) {
            return AdminCodeRedeemResult.Failed(AdminActivationError.ALREADY_CLAIMED)
        }

        val approvedRef = db.collection("approved_admins").document(uid)
        val approvedSnap = approvedRef.get().await()
        val existingApproved = FirestoreSyncMapper.approvedAdminFromSnapshot(approvedSnap)
        if (existingApproved != null) {
            if (existingApproved.status == AdminAccountStatus.REVOKED) {
                return AdminCodeRedeemResult.Failed(AdminActivationError.REVOKED)
            }
            if (existingApproved.status == AdminAccountStatus.PAUSED) {
                return AdminCodeRedeemResult.Failed(AdminActivationError.PAUSED)
            }
        }

        val record = ApprovedAdminRecord(
            adminUid = uid,
            email = authEmail.take(200),
            displayName = displayName.take(160),
            workspaceTitle = codeEntry.workspaceTitle.ifBlank { existingApproved?.workspaceTitle.orEmpty() }
                .ifBlank { displayName }.take(120),
            activationCode = normalized,
            status = AdminAccountStatus.ACTIVE,
            approvedAtMillis = existingApproved?.approvedAtMillis?.takeIf { it > 0L } ?: now,
            lastActiveAtMillis = now
        )

        val batch = db.batch()
        batch.update(
            codeRef,
            mapOf(
                "assignedAdminUid" to uid,
                "claimedAtMillis" to (codeEntry.claimedAtMillis.takeIf { it > 0L } ?: now),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        if (approvedSnap.exists()) {
            batch.update(approvedRef, FirestoreSyncMapper.approvedAdminToMap(record, includeCreatedAt = false))
        } else {
            batch.set(approvedRef, FirestoreSyncMapper.approvedAdminToMap(record, includeCreatedAt = true))
        }
        batch.commit().await()
        AdminCodeRedeemResult.Activated(record)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: FirebaseFirestoreException) {
        handleFirestoreError(e, OperationType.WRITE, "admin_activation_codes/$normalized")
        val mapped = when (e.code) {
            FirebaseFirestoreException.Code.UNAVAILABLE -> AdminActivationError.NETWORK_ERROR
            FirebaseFirestoreException.Code.PERMISSION_DENIED -> AdminActivationError.EMAIL_MISMATCH
            else -> AdminActivationError.UNKNOWN
        }
        AdminCodeRedeemResult.Failed(mapped, e.localizedMessage)
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "admin_activation_codes/$normalized")
        AdminCodeRedeemResult.Failed(AdminActivationError.UNKNOWN, e.localizedMessage)
    }
}

internal suspend fun FirestoreCloudSyncManager.generateUniqueAdminActivationCode(db: FirebaseFirestore): String {
    for (attempt in 0 until 8) {
        val candidate = AdminActivationCodec.generateRandomCode()
        val snap = runCatchingSuspend {
            db.collection("admin_activation_codes").document(candidate).get().await()
        }.getOrNull()
        if (snap == null || !snap.exists()) {
            return candidate
        }
    }
    return AdminActivationCodec.generateRandomCode()
}

internal suspend fun FirestoreCloudSyncManager.approveAdminRequestImpl(applicantUid: String): Result<AdminActivationCodeEntry> {
    val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
    val superUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        ?: return Result.failure(IllegalStateException("Not signed in"))
    val superEmail = superUser.email?.trim().orEmpty()
    if (!FirestoreCloudSyncManager.isSuperAdminEmail(superEmail)) {
        return Result.failure(IllegalAccessException("Super Admin required"))
    }
    return try {
        val reqRef = db.collection("admin_access_requests").document(applicantUid)
        val reqSnap = reqRef.get().await()
        val req = FirestoreSyncMapper.adminAccessRequestFromSnapshot(reqSnap)
            ?: return Result.failure(IllegalStateException("Request not found"))

        val code = req.assignedCode.takeIf { AdminActivationCodec.isValidCodeFormat(it) }
            ?: generateUniqueAdminActivationCode(db)
        val now = System.currentTimeMillis()
        val codeEntry = AdminActivationCodeEntry(
            code = code,
            targetEmail = req.email.trim().take(200),
            assignedAdminUid = "",
            workspaceTitle = req.workspaceTitle.ifBlank { req.displayName }.take(120),
            paused = false,
            revoked = false,
            claimedAtMillis = 0L,
            createdByEmail = superEmail.take(200)
        )
        val codeRef = db.collection("admin_activation_codes").document(code)
        val existingCodeSnap = runCatchingSuspend { codeRef.get().await() }.getOrNull()
        val batch = db.batch()
        if (existingCodeSnap != null && existingCodeSnap.exists()) {
            batch.update(
                codeRef,
                mapOf(
                    "paused" to false,
                    "revoked" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        } else {
            batch.set(codeRef, FirestoreSyncMapper.adminActivationCodeToMap(codeEntry, includeCreatedAt = true))
        }
        batch.update(
            reqRef,
            mapOf(
                "status" to AdminAccountStatus.APPROVED.code,
                "assignedCode" to code,
                "reviewedAtMillis" to now,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        Result.success(codeEntry)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "admin_access_requests/$applicantUid")
        Result.failure(e)
    }
}

internal suspend fun FirestoreCloudSyncManager.issueManualAdminActivationCodeImpl(
    targetEmail: String,
    workspaceTitle: String
): Result<AdminActivationCodeEntry> {
    val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
    val superUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        ?: return Result.failure(IllegalStateException("Not signed in"))
    val superEmail = superUser.email?.trim().orEmpty()
    if (!FirestoreCloudSyncManager.isSuperAdminEmail(superEmail)) {
        return Result.failure(IllegalAccessException("Super Admin required"))
    }
    val cleanEmail = targetEmail.trim().take(200)
    if (cleanEmail.length < 3) {
        return Result.failure(IllegalArgumentException("Invalid email"))
    }
    return try {
        val code = generateUniqueAdminActivationCode(db)
        val entry = AdminActivationCodeEntry(
            code = code,
            targetEmail = cleanEmail,
            assignedAdminUid = "",
            workspaceTitle = workspaceTitle.trim().ifBlank { cleanEmail.substringBefore('@') }.take(120),
            paused = false,
            revoked = false,
            claimedAtMillis = 0L,
            createdByEmail = superEmail.take(200)
        )
        db.collection("admin_activation_codes").document(code)
            .set(FirestoreSyncMapper.adminActivationCodeToMap(entry, includeCreatedAt = true))
            .await()
        Result.success(entry)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "admin_activation_codes")
        Result.failure(e)
    }
}

internal suspend fun FirestoreCloudSyncManager.revokeOrDeleteAdminRequestImpl(
    applicantUid: String,
    deleteEntirely: Boolean
): Result<Unit> {
    val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
    val superEmail = runCatching { Firebase.auth.currentUser?.email }.getOrNull()
    if (!FirestoreCloudSyncManager.isSuperAdminEmail(superEmail)) {
        return Result.failure(IllegalAccessException("Super Admin required"))
    }
    return try {
        val reqRef = db.collection("admin_access_requests").document(applicantUid)
        if (deleteEntirely) {
            reqRef.delete().await()
        } else {
            reqRef.update(
                mapOf(
                    "status" to AdminAccountStatus.REVOKED.code,
                    "reviewedAtMillis" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(Unit)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "admin_access_requests/$applicantUid")
        Result.failure(e)
    }
}

internal suspend fun FirestoreCloudSyncManager.setSubAdminAccessStatusImpl(
    adminUid: String,
    activationCode: String,
    targetStatus: AdminAccountStatus
): Result<Unit> {
    val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
    val superEmail = runCatching { Firebase.auth.currentUser?.email }.getOrNull()
    if (!FirestoreCloudSyncManager.isSuperAdminEmail(superEmail)) {
        return Result.failure(IllegalAccessException("Super Admin required"))
    }
    val normalizedCode = AdminActivationCodec.normalizeActivationCode(activationCode)
    return try {
        val batch = db.batch()
        if (adminUid.isNotBlank()) {
            val approvedRef = db.collection("approved_admins").document(adminUid)
            val approvedExists = runCatchingSuspend { approvedRef.get().await().exists() }.getOrDefault(false)
            if (approvedExists) {
                batch.update(
                    approvedRef,
                    mapOf(
                        "status" to targetStatus.code,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val reqRef = db.collection("admin_access_requests").document(adminUid)
            val reqExists = runCatchingSuspend { reqRef.get().await().exists() }.getOrDefault(false)
            if (reqExists && (targetStatus == AdminAccountStatus.REVOKED || targetStatus == AdminAccountStatus.ACTIVE)) {
                batch.update(
                    reqRef,
                    mapOf(
                        "status" to if (targetStatus == AdminAccountStatus.REVOKED) {
                            AdminAccountStatus.REVOKED.code
                        } else {
                            AdminAccountStatus.APPROVED.code
                        },
                        "reviewedAtMillis" to System.currentTimeMillis(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }
        if (normalizedCode != null) {
            val codeRef = db.collection("admin_activation_codes").document(normalizedCode)
            val codeExists = runCatchingSuspend { codeRef.get().await().exists() }.getOrDefault(false)
            if (codeExists) {
                batch.update(
                    codeRef,
                    mapOf(
                        "paused" to (targetStatus == AdminAccountStatus.PAUSED),
                        "revoked" to (targetStatus == AdminAccountStatus.REVOKED),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }
        batch.commit().await()
        Result.success(Unit)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "approved_admins/$adminUid")
        Result.failure(e)
    }
}

internal suspend fun FirestoreCloudSyncManager.rotateSubAdminActivationCodeImpl(
    adminUid: String,
    oldCode: String,
    targetEmail: String,
    workspaceTitle: String
): Result<AdminActivationCodeEntry> {
    val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
    val superEmail = runCatching { Firebase.auth.currentUser?.email }.getOrNull().orEmpty()
    if (!FirestoreCloudSyncManager.isSuperAdminEmail(superEmail)) {
        return Result.failure(IllegalAccessException("Super Admin required"))
    }
    return try {
        val newCode = generateUniqueAdminActivationCode(db)
        val newEntry = AdminActivationCodeEntry(
            code = newCode,
            targetEmail = targetEmail.trim().take(200),
            assignedAdminUid = adminUid.trim().take(128),
            workspaceTitle = workspaceTitle.trim().take(120),
            paused = false,
            revoked = false,
            claimedAtMillis = if (adminUid.isNotBlank()) System.currentTimeMillis() else 0L,
            createdByEmail = superEmail.take(200)
        )
        val batch = db.batch()
        val normalizedOld = AdminActivationCodec.normalizeActivationCode(oldCode)
        if (normalizedOld != null && normalizedOld != newCode) {
            val oldRef = db.collection("admin_activation_codes").document(normalizedOld)
            if (runCatchingSuspend { oldRef.get().await().exists() }.getOrDefault(false)) {
                batch.update(
                    oldRef,
                    mapOf(
                        "revoked" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }
        batch.set(
            db.collection("admin_activation_codes").document(newCode),
            FirestoreSyncMapper.adminActivationCodeToMap(newEntry, includeCreatedAt = true)
        )
        if (adminUid.isNotBlank()) {
            val approvedRef = db.collection("approved_admins").document(adminUid)
            if (runCatchingSuspend { approvedRef.get().await().exists() }.getOrDefault(false)) {
                batch.update(
                    approvedRef,
                    mapOf(
                        "activationCode" to newCode,
                        "status" to AdminAccountStatus.ACTIVE.code,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val reqRef = db.collection("admin_access_requests").document(adminUid)
            if (runCatchingSuspend { reqRef.get().await().exists() }.getOrDefault(false)) {
                batch.update(
                    reqRef,
                    mapOf(
                        "status" to AdminAccountStatus.APPROVED.code,
                        "assignedCode" to newCode,
                        "reviewedAtMillis" to System.currentTimeMillis(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }
        batch.commit().await()
        Result.success(newEntry)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "admin_activation_codes")
        Result.failure(e)
    }
}

internal suspend fun FirestoreCloudSyncManager.setErrorReportStatusImpl(docId: String, status: ErrorReportStatus): Result<Unit> {
    val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
    if (docId.isBlank()) return Result.failure(IllegalArgumentException("Invalid report ID"))
    return try {
        db.collection("error_reports")
            .document(docId)
            .update(
                mapOf(
                    "status" to status.code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            .await()
        Result.success(Unit)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "error_reports/$docId")
        Result.failure(e)
    }
}

internal suspend fun FirestoreCloudSyncManager.deleteErrorReportImpl(docId: String): Result<Unit> {
    val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
    if (docId.isBlank()) return Result.failure(IllegalArgumentException("Invalid report ID"))
    return try {
        db.collection("error_reports").document(docId).delete().await()
        Result.success(Unit)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "error_reports/$docId")
        Result.failure(e)
    }
}

internal suspend fun FirestoreCloudSyncManager.clearResolvedErrorReportsImpl(): Result<Int> {
    val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
    return try {
        val resolvedIds = _errorReports.value
            .filter { it.status == ErrorReportStatus.RESOLVED && it.docId.isNotBlank() }
            .map { it.docId }
        if (resolvedIds.isEmpty()) return Result.success(0)
        resolvedIds.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { id ->
                batch.delete(db.collection("error_reports").document(id))
            }
            batch.commit().await()
        }
        Result.success(resolvedIds.size)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "error_reports")
        Result.failure(e)
    }
}
