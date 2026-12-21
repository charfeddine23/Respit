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

internal suspend fun FirestoreCloudSyncManager.approveWorkspaceMemberImpl(memberUid: String): Result<Unit> {
    val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
    val adminUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        ?: return Result.failure(IllegalStateException("Admin not signed in"))
    val currentConfig = _workspaceConfig.value
    val docRef = db.collection("users").document(adminUid).collection("members").document(memberUid)
    return try {
        val existingSnap = docRef.get().await()
        val currentMember = FirestoreSyncMapper.workspaceMemberFromSnapshot(existingSnap)
        if (currentConfig != null &&
            currentConfig.maxMembers > 0 &&
            currentMember?.status != WorkspaceMemberStatus.APPROVED &&
            currentConfig.activeMembersCount >= currentConfig.maxMembers
        ) {
            return Result.failure(IllegalStateException("Workspace member limit reached"))
        }
        val targetEpoch = currentConfig?.keyEpoch ?: 1
        docRef.update(
            mapOf(
                "status" to WorkspaceMemberStatus.APPROVED.code,
                "joinedKeyEpoch" to targetEpoch,
                "lastActiveAtMillis" to System.currentTimeMillis(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        val refreshedMembers = db.collection("users").document(adminUid).collection("members")
            .get().await().documents.mapNotNull { FirestoreSyncMapper.workspaceMemberFromSnapshot(it) }
        _workspaceMembers.value = refreshedMembers.sortedByDescending { it.joinedAtMillis }
        val cfg = currentConfig ?: _workspaceConfig.value
        if (cfg != null) {
            recomputeAndPropagateApprovedMembers(db, adminUid, cfg, refreshedMembers)
        }
        Result.success(Unit)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$adminUid/members/$memberUid")
        Result.failure(e)
    }
}

internal suspend fun FirestoreCloudSyncManager.revokeWorkspaceMemberImpl(memberUid: String): Result<Unit> {
    val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
    val adminUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        ?: return Result.failure(IllegalStateException("Admin not signed in"))
    val docRef = db.collection("users").document(adminUid).collection("members").document(memberUid)
    return try {
        val existingMember = runCatchingSuspend {
            FirestoreSyncMapper.workspaceMemberFromSnapshot(docRef.get().await())
        }.getOrNull()
        val oldBoundId = existingMember?.boundPersonnelId ?: 0L
        docRef.update(
            mapOf(
                "status" to WorkspaceMemberStatus.REVOKED.code,
                "boundPersonnelId" to 0L,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        if (oldBoundId > 0L) {
            runCatchingSuspend {
                db.collection("users").document(adminUid)
                    .collection("claimed_personnel").document(oldBoundId.toString())
                    .delete().await()
            }
        }
        val refreshedMembers = db.collection("users").document(adminUid).collection("members")
            .get().await().documents.mapNotNull { FirestoreSyncMapper.workspaceMemberFromSnapshot(it) }
        _workspaceMembers.value = refreshedMembers.sortedByDescending { it.joinedAtMillis }
        val cfg = _workspaceConfig.value
        if (cfg != null) {
            recomputeAndPropagateApprovedMembers(db, adminUid, cfg, refreshedMembers)
        }
        Result.success(Unit)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$adminUid/members/$memberUid")
        Result.failure(e)
    }
}

internal suspend fun FirestoreCloudSyncManager.removeWorkspaceMemberImpl(memberUid: String): Result<Unit> {
    val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
    val adminUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        ?: return Result.failure(IllegalStateException("Admin not signed in"))
    return try {
        val memberRef = db.collection("users").document(adminUid).collection("members").document(memberUid)
        val existingMember = runCatchingSuspend {
            FirestoreSyncMapper.workspaceMemberFromSnapshot(memberRef.get().await())
        }.getOrNull()
        val oldBoundId = existingMember?.boundPersonnelId ?: 0L
        memberRef.delete().await()
        if (oldBoundId > 0L) {
            runCatchingSuspend {
                db.collection("users").document(adminUid)
                    .collection("claimed_personnel").document(oldBoundId.toString())
                    .delete().await()
            }
        }
        val refreshedMembers = db.collection("users").document(adminUid).collection("members")
            .get().await().documents.mapNotNull { FirestoreSyncMapper.workspaceMemberFromSnapshot(it) }
        _workspaceMembers.value = refreshedMembers.sortedByDescending { it.joinedAtMillis }
        val cfg = _workspaceConfig.value
        if (cfg != null) {
            recomputeAndPropagateApprovedMembers(db, adminUid, cfg, refreshedMembers)
        }
        Result.success(Unit)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/$adminUid/members/$memberUid")
        Result.failure(e)
    }
}

internal suspend fun FirestoreCloudSyncManager.assignMemberPersonnelImpl(memberUid: String, personnelId: Long): Result<Unit> {
    val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
    val adminUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        ?: return Result.failure(IllegalStateException("Admin not signed in"))
    val safePersonnelId = personnelId.coerceAtLeast(0L)
    return try {
        val userDoc = db.collection("users").document(adminUid)
        val memberRef = userDoc.collection("members").document(memberUid)
        val now = System.currentTimeMillis()
        db.runTransaction { tx ->
            val memberSnap = tx.get(memberRef)
            val oldBoundId = (memberSnap.getLong("boundPersonnelId") ?: 0L).coerceAtLeast(0L)
            val newClaimRef = if (safePersonnelId > 0L) {
                userDoc.collection("claimed_personnel").document(safePersonnelId.toString())
            } else null
            val newClaimSnap = newClaimRef?.let { tx.get(it) }
            if (newClaimSnap != null && newClaimSnap.exists()) {
                val existingOwner = newClaimSnap.getString("claimedByUid").orEmpty()
                if (existingOwner.isNotBlank() && existingOwner != memberUid) {
                    throw PersonnelAlreadyClaimedException(safePersonnelId)
                }
            }
            if (oldBoundId > 0L && oldBoundId != safePersonnelId) {
                val oldClaimRef = userDoc.collection("claimed_personnel").document(oldBoundId.toString())
                val oldClaimSnap = tx.get(oldClaimRef)
                if (oldClaimSnap.exists()) {
                    val oldOwner = oldClaimSnap.getString("claimedByUid").orEmpty()
                    if (oldOwner.isBlank() || oldOwner == memberUid) {
                        tx.delete(oldClaimRef)
                    }
                }
            }
            if (newClaimRef != null && newClaimSnap != null) {
                val payload = FirestoreSyncMapper.claimedPersonnelToMap(
                    ClaimedPersonnelEntry(safePersonnelId, memberUid, now),
                    includeCreatedAt = !newClaimSnap.exists()
                )
                if (newClaimSnap.exists()) {
                    tx.update(newClaimRef, payload)
                } else {
                    tx.set(newClaimRef, payload)
                }
            }
            tx.update(
                memberRef,
                mapOf(
                    "boundPersonnelId" to safePersonnelId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }.await()
        Result.success(Unit)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$adminUid/members/$memberUid")
        Result.failure(e)
    }
}

internal suspend fun FirestoreCloudSyncManager.observeUserMembershipAndWorkspace(
    db: FirebaseFirestore,
    hostUid: String,
    memberUid: String
) {
    kotlinx.coroutines.coroutineScope {
        launch {
            db.collection("users").document(hostUid).collection("members").document(memberUid)
                .snapshots()
                .catch { err ->
                    if (err is CancellationException) throw err
                    val fe = err as? FirebaseFirestoreException
                    if (fe?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        onWorkspaceMembershipInvalidated?.invoke(true)
                    }
                }
                .collect { doc ->
                    if (doc.metadata.hasPendingWrites()) return@collect
                    if (!doc.exists()) {
                        if (!doc.metadata.isFromCache) {
                            onWorkspaceMembershipInvalidated?.invoke(true)
                        }
                        return@collect
                    }
                    val member = FirestoreSyncMapper.workspaceMemberFromSnapshot(doc) ?: return@collect
                    val minEpoch = _workspaceConfig.value?.minValidEpoch ?: 1
                    when {
                        member.status == WorkspaceMemberStatus.REVOKED ||
                            member.joinedKeyEpoch < minEpoch -> {
                            onWorkspaceMembershipInvalidated?.invoke(true)
                        }
                        member.status == WorkspaceMemberStatus.PENDING -> {
                            onWorkspaceMembershipInvalidated?.invoke(false)
                        }
                        member.status == WorkspaceMemberStatus.APPROVED -> {
                            val bindWindowActive = System.currentTimeMillis() < pendingLocalPersonaBindMillis
                            if (member.boundPersonnelId > 0L) {
                                pendingLocalPersonaBindMillis = 0L
                                onBoundPersonnelFromCloudSynced?.invoke(member.boundPersonnelId, true)
                            } else if (!doc.metadata.isFromCache && !bindWindowActive) {
                                onBoundPersonnelFromCloudSynced?.invoke(0L, false)
                            }
                        }
                    }
                }
        }
        launch {
            db.collection("users").document(hostUid).collection("workspace").document("activation")
                .snapshots()
                .catch { err ->
                    if (err is CancellationException) throw err
                }
                .collect { doc ->
                    val cfg = FirestoreSyncMapper.workspaceActivationFromSnapshot(doc) ?: return@collect
                    _workspaceConfig.value = cfg
                    val memberDoc = runCatchingSuspend {
                        db.collection("users").document(hostUid).collection("members").document(memberUid)
                            .get().await()
                    }.getOrNull()
                    val member = memberDoc?.let { FirestoreSyncMapper.workspaceMemberFromSnapshot(it) }
                    if (member != null && member.joinedKeyEpoch < cfg.minValidEpoch) {
                        onWorkspaceMembershipInvalidated?.invoke(true)
                    }
                }
        }
    }
}

internal suspend fun FirestoreCloudSyncManager.resolveExistingUserWorkspaceStatusImpl(memberUid: String): FirestoreCloudSyncManager.UserWorkspaceResolution? {
    val db = firestore ?: return null
    return try {
        val bindingSnap = db.collection("users").document(memberUid)
            .collection("user_bindings").document("workspace").get().await()
        val binding = FirestoreSyncMapper.userBindingFromSnapshot(bindingSnap) ?: return null
        val memberSnap = db.collection("users").document(binding.adminUid)
            .collection("members").document(memberUid).get().await()
        val member = FirestoreSyncMapper.workspaceMemberFromSnapshot(memberSnap)
        val workspaceSnap = if (member != null) {
            runCatchingSuspend {
                db.collection("users").document(binding.adminUid)
                    .collection("workspace").document("activation").get().await()
            }.getOrNull()
        } else null
        val config = workspaceSnap?.let { FirestoreSyncMapper.workspaceActivationFromSnapshot(it) }
        FirestoreCloudSyncManager.UserWorkspaceResolution(
            binding = binding,
            config = config,
            member = member
        )
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "users/$memberUid/user_bindings/workspace")
        null
    }
}

internal suspend fun FirestoreCloudSyncManager.joinWorkspaceByKeyImpl(
    rawKey: String,
    email: String,
    displayName: String,
    deviceInfo: String
): ActivationJoinResult {
    val normalizedKey = WorkspaceActivationCodec.normalizeActivationKey(rawKey)
        ?: return ActivationJoinResult.Failed(ActivationKeyJoinError.INVALID_FORMAT)
    val db = firestore ?: return ActivationJoinResult.Failed(ActivationKeyJoinError.NETWORK_ERROR)
    val authUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        ?: return ActivationJoinResult.Failed(ActivationKeyJoinError.UNKNOWN, "Not signed in")
    if (!authUser.isEmailVerified) {
        return ActivationJoinResult.Failed(ActivationKeyJoinError.UNKNOWN, "Verified email required")
    }

    return try {
        val keySnap = db.collection("activation_keys").document(normalizedKey).get().await()
        val config = FirestoreSyncMapper.workspaceActivationFromSnapshot(keySnap)
            ?: return ActivationJoinResult.Failed(ActivationKeyJoinError.NOT_FOUND)

        val now = System.currentTimeMillis()
        if (config.paused) {
            return ActivationJoinResult.Failed(ActivationKeyJoinError.PAUSED)
        }
        if (config.isExpired(now)) {
            return ActivationJoinResult.Failed(ActivationKeyJoinError.EXPIRED)
        }

        val memberUid = authUser.uid
        val enforcedEmail = authUser.email?.takeIf { it.isNotBlank() } ?: email.trim()
        val memberRef = db.collection("users").document(config.adminUid)
            .collection("members").document(memberUid)
        val existingMemberSnap = memberRef.get().await()
        val existingMember = FirestoreSyncMapper.workspaceMemberFromSnapshot(existingMemberSnap)

        if (existingMember != null && existingMember.status == WorkspaceMemberStatus.REVOKED) {
            return ActivationJoinResult.Failed(ActivationKeyJoinError.REVOKED)
        }
        val isAlreadyApprovedOnSameKey = existingMember != null &&
            existingMember.status == WorkspaceMemberStatus.APPROVED &&
            existingMember.joinedKeyCode == config.keyCode &&
            existingMember.joinedKeyEpoch >= config.minValidEpoch
        if (!isAlreadyApprovedOnSameKey &&
            config.maxMembers > 0 &&
            config.activeMembersCount >= config.maxMembers
        ) {
            return ActivationJoinResult.Failed(ActivationKeyJoinError.MAX_MEMBERS_REACHED)
        }

        val desiredStatus = if (isAlreadyApprovedOnSameKey || !config.requireApproval) {
            WorkspaceMemberStatus.APPROVED
        } else {
            WorkspaceMemberStatus.PENDING
        }
        val nextBoundPersonnel = when {
            existingMember == null -> 0L
            existingMember.joinedKeyCode != config.keyCode -> 0L
            else -> existingMember.boundPersonnelId
        }
        val memberObj = WorkspaceMember(
            memberUid = memberUid,
            email = enforcedEmail,
            displayName = displayName.ifBlank { enforcedEmail.substringBefore('@') }.take(160),
            deviceInfo = deviceInfo.take(160),
            status = desiredStatus,
            boundPersonnelId = nextBoundPersonnel,
            joinedKeyCode = config.keyCode,
            joinedKeyEpoch = config.keyEpoch,
            joinedAtMillis = existingMember?.joinedAtMillis?.takeIf { it > 0L } ?: now,
            lastActiveAtMillis = now
        )

        if (existingMemberSnap.exists()) {
            memberRef.update(FirestoreSyncMapper.workspaceMemberToMap(memberObj, includeCreatedAt = false)).await()
        } else {
            memberRef.set(FirestoreSyncMapper.workspaceMemberToMap(memberObj, includeCreatedAt = true)).await()
        }

        val bindingRef = db.collection("users").document(memberUid)
            .collection("user_bindings").document("workspace")
        val bindingObj = UserWorkspaceBinding(
            userId = memberUid,
            adminUid = config.adminUid,
            keyCode = config.keyCode,
            joinedKeyEpoch = config.keyEpoch,
            updatedAtMillis = now
        )
        val existingBindingSnap = bindingRef.get().await()
        if (existingBindingSnap.exists()) {
            bindingRef.update(FirestoreSyncMapper.userBindingToMap(bindingObj, includeCreatedAt = false)).await()
        } else {
            bindingRef.set(FirestoreSyncMapper.userBindingToMap(bindingObj, includeCreatedAt = true)).await()
        }

        _workspaceConfig.value = config
        if (desiredStatus == WorkspaceMemberStatus.APPROVED) {
            ActivationJoinResult.Approved(config, memberObj)
        } else {
            ActivationJoinResult.PendingApproval(config, memberObj)
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: FirebaseFirestoreException) {
        handleFirestoreError(e, OperationType.WRITE, "activation_keys/$normalizedKey")
        val mapped = when (e.code) {
            FirebaseFirestoreException.Code.UNAVAILABLE -> ActivationKeyJoinError.NETWORK_ERROR
            FirebaseFirestoreException.Code.PERMISSION_DENIED -> ActivationKeyJoinError.PAUSED
            else -> ActivationKeyJoinError.UNKNOWN
        }
        ActivationJoinResult.Failed(mapped, e.localizedMessage)
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "activation_keys/$normalizedKey")
        ActivationJoinResult.Failed(ActivationKeyJoinError.UNKNOWN, e.localizedMessage)
    }
}

internal suspend fun FirestoreCloudSyncManager.bindUserPersonaOnceImpl(
    adminUid: String,
    memberUid: String,
    personnelId: Long
): Result<Unit> {
    val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
    if (adminUid.isBlank() || memberUid.isBlank() || personnelId <= 0L) {
        return Result.failure(IllegalArgumentException("Invalid persona binding args"))
    }
    pendingLocalPersonaBindMillis = System.currentTimeMillis() + 15_000L
    return try {
        val userDoc = db.collection("users").document(adminUid)
        val memberRef = userDoc.collection("members").document(memberUid)
        val claimRef = userDoc.collection("claimed_personnel").document(personnelId.toString())
        val now = System.currentTimeMillis()
        db.runTransaction { tx ->
            val claimSnap = tx.get(claimRef)
            if (claimSnap.exists()) {
                val ownerUid = claimSnap.getString("claimedByUid").orEmpty()
                if (ownerUid.isNotBlank() && ownerUid != memberUid) {
                    throw PersonnelAlreadyClaimedException(personnelId)
                }
            }
            val memberSnap = tx.get(memberRef)
            if (memberSnap.exists()) {
                val currentBound = (memberSnap.getLong("boundPersonnelId") ?: 0L).coerceAtLeast(0L)
                if (currentBound > 0L && currentBound != personnelId) {
                    throw IllegalStateException("Persona already bound")
                }
            }
            tx.update(
                memberRef,
                mapOf(
                    "boundPersonnelId" to personnelId,
                    "lastActiveAtMillis" to now,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val claimPayload = FirestoreSyncMapper.claimedPersonnelToMap(
                ClaimedPersonnelEntry(personnelId, memberUid, now),
                includeCreatedAt = !claimSnap.exists()
            )
            if (claimSnap.exists()) {
                tx.update(claimRef, claimPayload)
            } else {
                tx.set(claimRef, claimPayload)
            }
        }.await()
        val updatedOwners = _claimedPersonnelOwners.value.toMutableMap()
        updatedOwners[personnelId] = memberUid
        _claimedPersonnelOwners.value = updatedOwners
        Result.success(Unit)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: PersonnelAlreadyClaimedException) {
        pendingLocalPersonaBindMillis = 0L
        handleFirestoreError(e, OperationType.UPDATE, "users/$adminUid/claimed_personnel/$personnelId")
        Result.failure(e)
    } catch (e: Exception) {
        pendingLocalPersonaBindMillis = 0L
        handleFirestoreError(e, OperationType.UPDATE, "users/$adminUid/members/$memberUid")
        Result.failure(e)
    }
}

internal suspend fun FirestoreCloudSyncManager.leaveWorkspaceAsUserImpl(memberUid: String): Result<Unit> {
    val db = firestore ?: return Result.success(Unit)
    return try {
        db.collection("users").document(memberUid)
            .collection("user_bindings").document("workspace")
            .delete().await()
        Result.success(Unit)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/$memberUid/user_bindings/workspace")
        Result.failure(e)
    }
}
