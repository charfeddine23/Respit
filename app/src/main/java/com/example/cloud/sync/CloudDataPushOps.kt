package com.example.cloud

import android.util.Log
import com.example.data.LeaveRecord
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.util.Locale

internal suspend fun FirestoreCloudSyncManager.pushLocalDeltaToCloud(db: FirebaseFirestore, uid: String) {
    if (activeIsReadOnly || remoteApplyDepth.get() > 0) return
    if (runCatching { Firebase.auth.currentUser?.uid }.getOrNull() != uid) return

    syncMutex.withLock {
        if (activeIsReadOnly || remoteApplyDepth.get() > 0) return@withLock
        try {
            val localPersonnel = repository.getAllPersonnelIncludingDeletedOnce()
            val localLeaves = repository.getAllLeavesOnce()
            val localPermanence = repository.getAllPermanenceOnce()
            val localSettings = readLocalSettings()

            var anyPushed = false
            var allDeletesSucceeded = true

            // 1. Personnel upserts & deletions
            val currentPersonnelIds = localPersonnel.map { it.id }.toSet()
            val pendingDelPersonnel = getPendingDeletedPersonnelIds().filter { it !in currentPersonnelIds }
            val deletedPersonnelIds = (syncedPersonnelSignatures.keys.filter { it !in currentPersonnelIds } + pendingDelPersonnel).distinct()
            for (delId in deletedPersonnelIds) {
                if (deletePersonnelDoc(db, uid, delId.toString())) {
                    removePendingDeletedPersonnelIds(listOf(delId))
                    syncedPersonnelSignatures.remove(delId)
                    anyPushed = true
                } else {
                    addPendingDeletedPersonnelIds(listOf(delId))
                    allDeletesSucceeded = false
                }
            }
            for (p in localPersonnel) {
                removePendingDeletedPersonnelIds(listOf(p.id))
                val cloudPersonnel = stripPinForCloud(p)
                val sig = FirestoreSyncMapper.personnelSignature(cloudPersonnel)
                if (syncedPersonnelSignatures[p.id] != sig) {
                    pushPersonnelDoc(db, uid, cloudPersonnel)
                    syncedPersonnelSignatures[p.id] = sig
                    anyPushed = true
                }
            }

            // 2. Leave record upserts & deletions
            val currentLeaveIds = localLeaves.map { it.id }.toSet()
            val pendingDelLeaves = getPendingDeletedLeaveIds().filter { it !in currentLeaveIds }
            val deletedLeaveIds = (syncedLeaveSignatures.keys.filter { it !in currentLeaveIds } + pendingDelLeaves).distinct()
            for (delId in deletedLeaveIds) {
                if (deleteLeaveDoc(db, uid, delId.toString())) {
                    removePendingDeletedLeaveIds(listOf(delId))
                    syncedLeaveSignatures.remove(delId)
                    anyPushed = true
                } else {
                    addPendingDeletedLeaveId(delId)
                    allDeletesSucceeded = false
                }
            }
            for (leave in localLeaves) {
                removePendingDeletedLeaveIds(listOf(leave.id))
                val sig = FirestoreSyncMapper.leaveSignature(leave)
                if (syncedLeaveSignatures[leave.id] != sig) {
                    pushLeaveDoc(db, uid, leave)
                    syncedLeaveSignatures[leave.id] = sig
                    anyPushed = true
                }
            }

            // 3. Permanence assignments upserts & deletions
            val currentPermMap = localPermanence.associateBy { FirestoreSyncMapper.permanenceDocId(it) }
            val pendingDelPerm = getPendingDeletedPermanenceKeys().filter { it !in currentPermMap.keys }
            val deletedPermKeys = (syncedPermanenceSignatures.keys.filter { it !in currentPermMap.keys } + pendingDelPerm).distinct()
            for (delKey in deletedPermKeys) {
                if (deletePermanenceDoc(db, uid, delKey)) {
                    removePendingDeletedPermanenceKeys(listOf(delKey))
                    syncedPermanenceSignatures.remove(delKey)
                    anyPushed = true
                } else {
                    addPendingDeletedPermanenceKeys(listOf(delKey))
                    allDeletesSucceeded = false
                }
            }
            for ((key, pa) in currentPermMap) {
                removePendingDeletedPermanenceKeys(listOf(key))
                val sig = FirestoreSyncMapper.permanenceSignature(pa)
                if (syncedPermanenceSignatures[key] != sig) {
                    pushPermanenceDoc(db, uid, pa)
                    syncedPermanenceSignatures[key] = sig
                    anyPushed = true
                }
            }

            // 4. Settings upsert
            val settingsSig = FirestoreSyncMapper.settingsSignature(localSettings)
            if (syncedSettingsSignature != settingsSig) {
                pushSettingsDoc(db, uid, localSettings)
                syncedSettingsSignature = settingsSig
                anyPushed = true
            }

            if (allDeletesSucceeded) {
                hasDirtyLocalEdits = false
                hasDirtyPermanenceEdits = false
                if (anyPushed) {
                    markSyncedSuccess(
                        personnelCount = localPersonnel.size,
                        leavesCount = localLeaves.size,
                        permanenceCount = localPermanence.size
                    )
                }
            } else {
                hasDirtyLocalEdits = true
                _syncState.value = _syncState.value.copy(
                    phase = CloudSyncPhase.OFFLINE_PENDING,
                    errorMessage = null
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            val isOffline = (e as? FirebaseFirestoreException)?.code ==
                FirebaseFirestoreException.Code.UNAVAILABLE
            _syncState.value = _syncState.value.copy(
                phase = if (isOffline) CloudSyncPhase.OFFLINE_PENDING else CloudSyncPhase.ERROR,
                errorMessage = e.localizedMessage
            )
        }
    }
}

internal suspend fun FirestoreCloudSyncManager.pushLocalSettingsOnly(db: FirebaseFirestore, uid: String) {
    if (activeIsReadOnly || remoteApplyDepth.get() > 0) return
    if (runCatching { Firebase.auth.currentUser?.uid }.getOrNull() != uid) return

    syncMutex.withLock {
        if (activeIsReadOnly || remoteApplyDepth.get() > 0) return@withLock
        try {
            val localSettings = readLocalSettings()
            val sig = FirestoreSyncMapper.settingsSignature(localSettings)
            if (syncedSettingsSignature != sig) {
                pushSettingsDoc(db, uid, localSettings)
                syncedSettingsSignature = sig
                markSyncedSuccess(
                    personnelCount = _syncState.value.syncedPersonnelCount,
                    leavesCount = _syncState.value.syncedLeavesCount,
                    permanenceCount = _syncState.value.syncedPermanenceCount
                )
            }
            val hasPendingDeletes = getPendingDeletedPersonnelIds().isNotEmpty() ||
                getPendingDeletedLeaveIds().isNotEmpty() ||
                getPendingDeletedPermanenceKeys().isNotEmpty()
            if (!hasPendingDeletes) {
                hasDirtyLocalEdits = false
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/preferences/app_settings")
        }
    }
}

internal fun FirestoreCloudSyncManager.stripPinForCloud(p: Personnel): Personnel =
    if (!p.isPinned && p.pinnedAtMillis == 0L) p else p.copy(isPinned = false, pinnedAtMillis = 0L)

internal suspend fun FirestoreCloudSyncManager.fetchCloudPersonnelForSelectionImpl(
    hostUid: String? = activeHostUid
): Result<List<Personnel>> {
    val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
    val currentAuthUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        ?: return Result.failure(IllegalStateException("User not signed in"))
    val safeHostUid = hostUid?.trim()?.takeIf { it.isNotBlank() } ?: return Result.success(emptyList())
    return try {
        val snap = db.collection("users")
            .document(safeHostUid)
            .collection("personnel")
            .get()
            .await()
        val claimedSnap = runCatchingSuspend {
            db.collection("users")
                .document(safeHostUid)
                .collection("claimed_personnel")
                .get()
                .await()
        }.getOrNull()
        val ownersMap = claimedSnap?.documents
            ?.mapNotNull { FirestoreSyncMapper.claimedPersonnelFromSnapshot(it) }
            ?.associate { it.personnelId to it.claimedByUid }
            ?: emptyMap()
        _claimedPersonnelOwners.value = ownersMap
        val claimedByOthers = ownersMap
            .filterValues { ownerUid -> ownerUid.isNotBlank() && ownerUid != currentAuthUid }
            .keys
        _claimedByOtherPersonnelIds.value = claimedByOthers

        val remoteList = snap.documents.mapNotNull { doc ->
            FirestoreSyncMapper.personnelFromSnapshot(doc)?.first?.let { stripPinForCloud(it) }
        }
        val activeRemote = remoteList.filter { !it.isDeleted }
        _lastFetchedRemotePersonnelCount.value = activeRemote.size
        syncMutex.withLock {
            if (!hasDirtyLocalEdits || activeIsReadOnly) {
                applyRemotePersonnelOnly(
                    remoteList = remoteList,
                    allowDeleteMissing = !snap.metadata.isFromCache
                )
            }
        }
        Result.success(
            activeRemote
                .filter { it.id !in claimedByOthers }
                .sortedBy { it.fullName.lowercase(Locale.ROOT) }
        )
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "users/$safeHostUid/personnel")
        Result.failure(e)
    }
}

internal suspend fun FirestoreCloudSyncManager.observeClaimedPersonnel(
    db: FirebaseFirestore,
    hostUid: String,
    currentMemberUid: String
) {
    db.collection("users").document(hostUid).collection("claimed_personnel")
        .snapshots()
        .catch { err ->
            if (err is CancellationException) throw err
            handleFirestoreError(Exception(err), OperationType.LIST, "users/$hostUid/claimed_personnel")
        }
        .collect { snap ->
            val owners = snap.documents
                .mapNotNull { FirestoreSyncMapper.claimedPersonnelFromSnapshot(it) }
                .associate { it.personnelId to it.claimedByUid }
            _claimedPersonnelOwners.value = owners
            _claimedByOtherPersonnelIds.value = owners
                .filterValues { ownerUid -> ownerUid.isNotBlank() && ownerUid != currentMemberUid }
                .keys
        }
}

internal suspend fun FirestoreCloudSyncManager.pushPersonnelDoc(db: FirebaseFirestore, uid: String, personnel: Personnel) {
    if (personnel.id <= 0L) return
    val cloudPersonnel = stripPinForCloud(personnel)
    val docId = FirestoreSyncMapper.personnelDocId(cloudPersonnel)
    val docRef = db.collection("users").document(uid).collection("personnel").document(docId)
    val now = System.currentTimeMillis()
    val allowedUids = activeAllowedMemberUids
    upsertWithCreatedAtPreservation(
        docKeySet = knownRemotePersonnelIds,
        docId = docId,
        path = "users/$uid/personnel/$docId",
        createPayload = {
            FirestoreSyncMapper.personnelToMap(
                p = cloudPersonnel,
                updatedAtMillis = now,
                includeCreatedAt = true,
                allowedMemberUids = allowedUids
            )
        },
        updatePayload = {
            FirestoreSyncMapper.personnelToMap(
                p = cloudPersonnel,
                updatedAtMillis = now,
                includeCreatedAt = false,
                allowedMemberUids = allowedUids
            )
        },
        docRef = docRef
    )
}

internal suspend fun FirestoreCloudSyncManager.deletePersonnelDoc(db: FirebaseFirestore, uid: String, docId: String): Boolean {
    val path = "users/$uid/personnel/$docId"
    return try {
        db.collection("users").document(uid).collection("personnel").document(docId).delete().await()
        knownRemotePersonnelIds.remove(docId)
        true
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, path)
        false
    }
}

internal suspend fun FirestoreCloudSyncManager.pushLeaveDoc(db: FirebaseFirestore, uid: String, leave: LeaveRecord) {
    if (leave.id <= 0L) return
    val docId = FirestoreSyncMapper.leaveDocId(leave)
    val docRef = db.collection("users").document(uid).collection("leaves").document(docId)
    val now = System.currentTimeMillis()
    val allowedUids = activeAllowedMemberUids
    upsertWithCreatedAtPreservation(
        docKeySet = knownRemoteLeaveIds,
        docId = docId,
        path = "users/$uid/leaves/$docId",
        createPayload = {
            FirestoreSyncMapper.leaveToMap(
                leave = leave,
                updatedAtMillis = now,
                includeCreatedAt = true,
                allowedMemberUids = allowedUids
            )
        },
        updatePayload = {
            FirestoreSyncMapper.leaveToMap(
                leave = leave,
                updatedAtMillis = now,
                includeCreatedAt = false,
                allowedMemberUids = allowedUids
            )
        },
        docRef = docRef
    )
}

internal suspend fun FirestoreCloudSyncManager.deleteLeaveDoc(db: FirebaseFirestore, uid: String, docId: String): Boolean {
    val path = "users/$uid/leaves/$docId"
    return try {
        db.collection("users").document(uid).collection("leaves").document(docId).delete().await()
        knownRemoteLeaveIds.remove(docId)
        true
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, path)
        false
    }
}

internal suspend fun FirestoreCloudSyncManager.pushPermanenceDoc(db: FirebaseFirestore, uid: String, pa: PermanenceAssignment) {
    val docId = FirestoreSyncMapper.permanenceDocId(pa)
    val docRef = db.collection("users").document(uid).collection("permanence").document(docId)
    val now = maxOf(System.currentTimeMillis(), pa.updatedAtMillis)
    val allowedUids = activeAllowedMemberUids
    upsertWithCreatedAtPreservation(
        docKeySet = knownRemotePermanenceIds,
        docId = docId,
        path = "users/$uid/permanence/$docId",
        createPayload = {
            FirestoreSyncMapper.permanenceToMap(
                pa = pa,
                updatedAtMillis = now,
                includeCreatedAt = true,
                allowedMemberUids = allowedUids
            )
        },
        updatePayload = {
            FirestoreSyncMapper.permanenceToMap(
                pa = pa,
                updatedAtMillis = now,
                includeCreatedAt = false,
                allowedMemberUids = allowedUids
            )
        },
        docRef = docRef
    )
}

internal suspend fun FirestoreCloudSyncManager.deletePermanenceDoc(db: FirebaseFirestore, uid: String, docId: String): Boolean {
    val path = "users/$uid/permanence/$docId"
    return try {
        db.collection("users").document(uid).collection("permanence").document(docId).delete().await()
        knownRemotePermanenceIds.remove(docId)
        true
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, path)
        false
    }
}

internal suspend fun FirestoreCloudSyncManager.pushSettingsDoc(db: FirebaseFirestore, uid: String, settings: SyncedAppSettings) {
    val docRef = db.collection("users").document(uid).collection("preferences").document("app_settings")
    val path = "users/$uid/preferences/app_settings"
    val now = System.currentTimeMillis()
    val allowedUids = activeAllowedMemberUids
    try {
        if (knownRemoteSettingsExists) {
            try {
                docRef.update(
                    FirestoreSyncMapper.settingsToMap(
                        s = settings,
                        updatedAtMillis = now,
                        includeCreatedAt = false,
                        allowedMemberUids = allowedUids
                    )
                ).await()
                return
            } catch (e: FirebaseFirestoreException) {
                if (e.code != FirebaseFirestoreException.Code.NOT_FOUND) throw e
                knownRemoteSettingsExists = false
            }
        }
        val existing = try {
            docRef.get().await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (fetchErr: Exception) {
            Log.w(FirestoreCloudSyncManager.TAG, "Pre-write fetch failed for $path", fetchErr)
            null
        }
        if (existing?.exists() == true) {
            knownRemoteSettingsExists = true
            docRef.update(
                FirestoreSyncMapper.settingsToMap(
                    s = settings,
                    updatedAtMillis = now,
                    includeCreatedAt = false,
                    allowedMemberUids = allowedUids
                )
            ).await()
        } else {
            docRef.set(
                FirestoreSyncMapper.settingsToMap(
                    s = settings,
                    updatedAtMillis = now,
                    includeCreatedAt = true,
                    allowedMemberUids = allowedUids
                )
            ).await()
            knownRemoteSettingsExists = true
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, path)
        throw e
    }
}

internal suspend fun FirestoreCloudSyncManager.upsertWithCreatedAtPreservation(
    docKeySet: MutableSet<String>,
    docId: String,
    path: String,
    createPayload: () -> Map<String, Any>,
    updatePayload: () -> Map<String, Any>,
    docRef: DocumentReference
) {
    try {
        if (docId in docKeySet) {
            try {
                docRef.update(updatePayload()).await()
                return
            } catch (e: FirebaseFirestoreException) {
                if (e.code != FirebaseFirestoreException.Code.NOT_FOUND) throw e
                docKeySet.remove(docId)
            }
        }
        val existing = try {
            docRef.get().await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (fetchErr: Exception) {
            Log.w(FirestoreCloudSyncManager.TAG, "Pre-write fetch failed for $path", fetchErr)
            null
        }
        if (existing?.exists() == true) {
            docKeySet.add(docId)
            docRef.update(updatePayload()).await()
        } else {
            docRef.set(createPayload()).await()
            docKeySet.add(docId)
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, path)
        throw e
    }
}
