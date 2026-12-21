package com.example.cloud

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await


internal suspend fun FirestoreCloudSyncManager.ensureAdminWorkspaceReadyImpl(): Result<WorkspaceActivationConfig> {
    val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
    val authUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        ?: return Result.failure(IllegalStateException("Admin not signed in"))
    val existing = ensureAdminWorkspaceInitialized(
        db = db,
        adminUid = authUser.uid,
        adminEmail = authUser.email ?: activeEmail.orEmpty()
    )
    return if (existing != null) Result.success(existing)
    else Result.failure(IllegalStateException("Unable to initialize workspace key"))
}

internal suspend fun FirestoreCloudSyncManager.ensureAdminWorkspaceInitialized(
    db: FirebaseFirestore,
    adminUid: String,
    adminEmail: String
): WorkspaceActivationConfig? {
    return try {
        val workspaceRef = db.collection("users").document(adminUid)
            .collection("workspace").document("activation")
        val existingSnap = workspaceRef.get().await()
        val existingConfig = FirestoreSyncMapper.workspaceActivationFromSnapshot(existingSnap)
        if (existingConfig != null) {
            val membersSnap = db.collection("users").document(adminUid)
                .collection("members").get().await()
            val members = membersSnap.documents.mapNotNull {
                FirestoreSyncMapper.workspaceMemberFromSnapshot(it)
            }
            _workspaceMembers.value = members.sortedByDescending { it.joinedAtMillis }
            val approvedUids = members
                .filter { it.status == WorkspaceMemberStatus.APPROVED && it.joinedKeyEpoch >= existingConfig.minValidEpoch }
                .map { it.memberUid }
                .distinct()
                .take(100)
            activeAllowedMemberUids = approvedUids
            val syncedConfig = if (existingConfig.activeMembersCount != approvedUids.size) {
                existingConfig.copy(activeMembersCount = approvedUids.size).also { updated ->
                    runCatchingSuspend {
                        workspaceRef.update(FirestoreSyncMapper.activationKeyToMap(updated, includeCreatedAt = false)).await()
                        db.collection("activation_keys").document(updated.keyCode)
                            .update(FirestoreSyncMapper.activationKeyToMap(updated, includeCreatedAt = false)).await()
                    }
                }
            } else {
                existingConfig
            }
            // Ensure the public lookup doc exists too
            val registryRef = db.collection("activation_keys").document(syncedConfig.keyCode)
            val regSnap = runCatchingSuspend { registryRef.get().await() }.getOrNull()
            if (regSnap == null || !regSnap.exists()) {
                registryRef.set(FirestoreSyncMapper.activationKeyToMap(syncedConfig, includeCreatedAt = true)).await()
            }
            syncClaimedPersonnelWithMembers(db, adminUid, syncedConfig, members)
            _workspaceConfig.value = syncedConfig
            return syncedConfig
        }

        // Generate a unique collision-free XXXX-XXXX key
        var chosenKey: String? = null
        for (attempt in 0 until 6) {
            val candidate = WorkspaceActivationCodec.generateRandomKey()
            val check = runCatchingSuspend { db.collection("activation_keys").document(candidate).get().await() }.getOrNull()
            if (check == null || !check.exists() || check.getString("adminUid") == adminUid) {
                chosenKey = candidate
                break
            }
        }
        val finalKey = chosenKey ?: WorkspaceActivationCodec.generateRandomKey()
        val newConfig = WorkspaceActivationConfig(
            keyCode = finalKey,
            adminUid = adminUid,
            adminEmail = adminEmail.take(200),
            workspaceTitle = adminEmail.substringBefore('@').take(120).ifBlank { "Workspace" },
            paused = false,
            requireApproval = false,
            expiresAtMillis = 0L,
            maxMembers = 0,
            activeMembersCount = 0,
            keyEpoch = 1,
            minValidEpoch = 1
        )
        val payload = FirestoreSyncMapper.activationKeyToMap(newConfig, includeCreatedAt = true)
        workspaceRef.set(payload).await()
        db.collection("activation_keys").document(finalKey).set(payload).await()
        activeAllowedMemberUids = emptyList()
        _workspaceMembers.value = emptyList()
        _workspaceConfig.value = newConfig
        newConfig
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$adminUid/workspace/activation")
        null
    }
}

internal suspend fun FirestoreCloudSyncManager.observeAdminWorkspaceAndMembers(db: FirebaseFirestore, adminUid: String) {
    kotlinx.coroutines.coroutineScope {
        launch {
            db.collection("users").document(adminUid).collection("workspace").document("activation")
                .snapshots()
                .catch { err ->
                    if (err is CancellationException) throw err
                    handleFirestoreError(Exception(err), OperationType.GET, "users/$adminUid/workspace/activation")
                }
                .collect { doc ->
                    val cfg = FirestoreSyncMapper.workspaceActivationFromSnapshot(doc) ?: return@collect
                    _workspaceConfig.value = cfg
                    recomputeAndPropagateApprovedMembers(db, adminUid, cfg, _workspaceMembers.value)
                }
        }
        launch {
            _isWorkspaceMembersLoading.value = true
            db.collection("users").document(adminUid).collection("members")
                .snapshots()
                .catch { err ->
                    _isWorkspaceMembersLoading.value = false
                    if (err is CancellationException) throw err
                    handleFirestoreError(Exception(err), OperationType.LIST, "users/$adminUid/members")
                }
                .collect { snapshot ->
                    _isWorkspaceMembersLoading.value = false
                    val list = snapshot.documents
                        .mapNotNull { FirestoreSyncMapper.workspaceMemberFromSnapshot(it) }
                        .sortedByDescending { it.joinedAtMillis }
                    _workspaceMembers.value = list
                    val cfg = _workspaceConfig.value
                    if (cfg != null) {
                        recomputeAndPropagateApprovedMembers(db, adminUid, cfg, list)
                    }
                }
        }
    }
}

internal suspend fun FirestoreCloudSyncManager.recomputeAndPropagateApprovedMembers(
    db: FirebaseFirestore,
    adminUid: String,
    config: WorkspaceActivationConfig,
    members: List<WorkspaceMember>
) {
    val approvedUids = members
        .filter { it.status == WorkspaceMemberStatus.APPROVED && it.joinedKeyEpoch >= config.minValidEpoch }
        .map { it.memberUid }
        .distinct()
        .take(100)

    val previousUids = activeAllowedMemberUids
    val uidsChanged = previousUids.toSet() != approvedUids.toSet()
    activeAllowedMemberUids = approvedUids

    if (config.activeMembersCount != approvedUids.size) {
        val updated = config.copy(activeMembersCount = approvedUids.size)
        _workspaceConfig.value = updated
        runCatchingSuspend {
            val updateMap = FirestoreSyncMapper.activationKeyToMap(updated, includeCreatedAt = false)
            db.collection("users").document(adminUid).collection("workspace").document("activation")
                .update(updateMap).await()
            db.collection("activation_keys").document(updated.keyCode)
                .update(updateMap).await()
        }
    }

    if (uidsChanged) {
        syncAllowedMemberUidsAcrossAdminDocs(db, adminUid, approvedUids)
    }
    syncClaimedPersonnelWithMembers(db, adminUid, config, members)
}

internal suspend fun FirestoreCloudSyncManager.syncClaimedPersonnelWithMembers(
    db: FirebaseFirestore,
    adminUid: String,
    config: WorkspaceActivationConfig,
    members: List<WorkspaceMember>
) {
    try {
        val activeOwners = linkedMapOf<Long, String>()
        members
            .filter {
                it.status != WorkspaceMemberStatus.REVOKED &&
                    it.joinedKeyEpoch >= config.minValidEpoch &&
                    it.boundPersonnelId > 0L
            }
            .forEach { member ->
                activeOwners.putIfAbsent(member.boundPersonnelId, member.memberUid)
            }
        _claimedPersonnelOwners.value = activeOwners
        _claimedByOtherPersonnelIds.value = emptySet()

        val claimedCol = db.collection("users").document(adminUid).collection("claimed_personnel")
        val existingSnap = claimedCol.get().await()
        val existingByPid = existingSnap.documents
            .mapNotNull { doc ->
                FirestoreSyncMapper.claimedPersonnelFromSnapshot(doc)?.let { it.personnelId to doc.id }
            }
            .toMap()
        val existingEntries = existingSnap.documents
            .mapNotNull { FirestoreSyncMapper.claimedPersonnelFromSnapshot(it) }
            .associateBy { it.personnelId }

        val now = System.currentTimeMillis()
        var batch = db.batch()
        var ops = 0

        suspend fun flushBatchIfNeeded(force: Boolean = false) {
            if (ops > 0 && (force || ops >= 400)) {
                batch.commit().await()
                if (!force) {
                    batch = db.batch()
                }
                ops = 0
            }
        }

        // Backfill missing or mismatched claims
        for ((pid, ownerUid) in activeOwners) {
            val existingEntry = existingEntries[pid]
            val docRef = claimedCol.document(pid.toString())
            if (existingEntry == null) {
                batch.set(
                    docRef,
                    FirestoreSyncMapper.claimedPersonnelToMap(
                        ClaimedPersonnelEntry(pid, ownerUid, now),
                        includeCreatedAt = true
                    )
                )
                ops++
                flushBatchIfNeeded()
            } else if (existingEntry.claimedByUid != ownerUid) {
                batch.update(
                    docRef,
                    FirestoreSyncMapper.claimedPersonnelToMap(
                        ClaimedPersonnelEntry(pid, ownerUid, now),
                        includeCreatedAt = false
                    )
                )
                ops++
                flushBatchIfNeeded()
            }
        }

        // Delete stale claims whose personnel are no longer bound to any active member
        for ((pid, docId) in existingByPid) {
            if (pid !in activeOwners) {
                batch.delete(claimedCol.document(docId))
                ops++
                flushBatchIfNeeded()
            }
        }

        flushBatchIfNeeded(force = true)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$adminUid/claimed_personnel")
    }
}

internal suspend fun FirestoreCloudSyncManager.syncAllowedMemberUidsAcrossAdminDocs(
    db: FirebaseFirestore,
    adminUid: String,
    approvedUids: List<String>
) {
    try {
        val userDoc = db.collection("users").document(adminUid)
        val docRefs = mutableListOf<com.google.firebase.firestore.DocumentReference>()
        docRefs += userDoc.collection("personnel").get().await().documents.map { it.reference }
        docRefs += userDoc.collection("leaves").get().await().documents.map { it.reference }
        docRefs += userDoc.collection("permanence").get().await().documents.map { it.reference }
        val settingsRef = userDoc.collection("preferences").document("app_settings")
        if (runCatchingSuspend { settingsRef.get().await().exists() }.getOrDefault(false)) {
            docRefs += settingsRef
        }
        if (docRefs.isEmpty()) return
        for (chunk in docRefs.chunked(400)) {
            val batch = db.batch()
            chunk.forEach { ref ->
                batch.update(
                    ref,
                    mapOf(
                        "allowedMemberUids" to approvedUids,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$adminUid/* (allowedMemberUids)")
    }
}

internal suspend fun FirestoreCloudSyncManager.updateWorkspaceActivationSettingsImpl(
    paused: Boolean? = null,
    requireApproval: Boolean? = null,
    expiresAtMillis: Long? = null,
    maxMembers: Int? = null,
    workspaceTitle: String? = null
): Result<WorkspaceActivationConfig> {
    val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
    val authUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        ?: return Result.failure(IllegalStateException("Admin not signed in"))
    val adminUid = authUser.uid
    val base = _workspaceConfig.value
        ?: ensureAdminWorkspaceInitialized(db, adminUid, authUser.email.orEmpty())
        ?: return Result.failure(IllegalStateException("Workspace config unavailable"))

    val updated = base.copy(
        paused = paused ?: base.paused,
        requireApproval = requireApproval ?: base.requireApproval,
        expiresAtMillis = expiresAtMillis ?: base.expiresAtMillis,
        maxMembers = (maxMembers ?: base.maxMembers).coerceIn(0, 500),
        workspaceTitle = (workspaceTitle ?: base.workspaceTitle).take(120)
    )
    return try {
        val payload = FirestoreSyncMapper.activationKeyToMap(updated, includeCreatedAt = false)
        db.collection("users").document(adminUid).collection("workspace").document("activation")
            .update(payload).await()
        val regRef = db.collection("activation_keys").document(updated.keyCode)
        val regExists = runCatchingSuspend { regRef.get().await().exists() }.getOrDefault(false)
        if (regExists) {
            regRef.update(payload).await()
        } else {
            regRef.set(FirestoreSyncMapper.activationKeyToMap(updated, includeCreatedAt = true)).await()
        }
        _workspaceConfig.value = updated
        Result.success(updated)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$adminUid/workspace/activation")
        Result.failure(e)
    }
}

internal suspend fun FirestoreCloudSyncManager.rotateActivationKeyImpl(revokeExistingSessions: Boolean): Result<WorkspaceActivationConfig> {
    val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
    val authUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        ?: return Result.failure(IllegalStateException("Admin not signed in"))
    val adminUid = authUser.uid
    val current = _workspaceConfig.value
        ?: ensureAdminWorkspaceInitialized(db, adminUid, authUser.email.orEmpty())
        ?: return Result.failure(IllegalStateException("Workspace config unavailable"))

    var candidateKey: String? = null
    for (attempt in 0 until 6) {
        val candidate = WorkspaceActivationCodec.generateRandomKey()
        if (candidate == current.keyCode) continue
        val existing = runCatchingSuspend { db.collection("activation_keys").document(candidate).get().await() }.getOrNull()
        if (existing == null || !existing.exists()) {
            candidateKey = candidate
            break
        }
    }
    val newKey = candidateKey ?: WorkspaceActivationCodec.generateRandomKey()
    val newEpoch = current.keyEpoch + 1
    val newMinEpoch = if (revokeExistingSessions) newEpoch else current.minValidEpoch
    val updated = current.copy(
        keyCode = newKey,
        keyEpoch = newEpoch,
        minValidEpoch = newMinEpoch,
        activeMembersCount = if (revokeExistingSessions) 0 else current.activeMembersCount
    )

    return try {
        // Create new public lookup key first, delete old key, update workspace config
        db.collection("activation_keys").document(newKey)
            .set(FirestoreSyncMapper.activationKeyToMap(updated, includeCreatedAt = true))
            .await()
        db.collection("users").document(adminUid).collection("workspace").document("activation")
            .update(FirestoreSyncMapper.activationKeyToMap(updated, includeCreatedAt = false))
            .await()
        if (current.keyCode != newKey) {
            try {
                db.collection("activation_keys").document(current.keyCode).delete().await()
            } catch (ce: CancellationException) {
                throw ce
            } catch (deleteErr: Exception) {
                handleFirestoreError(deleteErr, OperationType.DELETE, "activation_keys/${current.keyCode}")
            }
        }
        if (revokeExistingSessions) {
            val membersSnap = db.collection("users").document(adminUid).collection("members").get().await()
            for (chunk in membersSnap.documents.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "status" to WorkspaceMemberStatus.REVOKED.code,
                            "boundPersonnelId" to 0L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            val claimedSnap = db.collection("users").document(adminUid).collection("claimed_personnel").get().await()
            for (chunk in claimedSnap.documents.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            _claimedPersonnelOwners.value = emptyMap()
            activeAllowedMemberUids = emptyList()
            syncAllowedMemberUidsAcrossAdminDocs(db, adminUid, emptyList())
        }
        _workspaceConfig.value = updated
        Result.success(updated)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$adminUid/workspace/activation")
        Result.failure(e)
    }
}
