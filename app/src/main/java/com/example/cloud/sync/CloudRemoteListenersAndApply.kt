package com.example.cloud

import androidx.core.content.edit
import com.example.data.LeaveRecord
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.sync.withLock


internal suspend fun FirestoreCloudSyncManager.observeRemotePersonnel(
    db: FirebaseFirestore,
    uid: String
) {
    db.collection("users").document(uid).collection("personnel")
        .snapshots()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            handleFirestoreError(Exception(root), OperationType.LIST, "users/$uid/personnel")
        }
        .collect { snapshot: QuerySnapshot ->
            if (snapshot.metadata.hasPendingWrites()) return@collect
            syncMutex.withLock {
                if (hasDirtyLocalEdits && !activeIsReadOnly) return@withLock
                val remoteList = snapshot.documents.mapNotNull { doc ->
                    FirestoreSyncMapper.personnelFromSnapshot(doc)?.first?.also {
                        knownRemotePersonnelIds.add(doc.id)
                    }
                }
                applyRemotePersonnelOnly(
                    remoteList = remoteList,
                    allowDeleteMissing = !snapshot.metadata.isFromCache
                )
                markSyncedSuccess(
                    personnelCount = remoteList.size,
                    leavesCount = _syncState.value.syncedLeavesCount,
                    permanenceCount = _syncState.value.syncedPermanenceCount
                )
            }
        }
}

internal suspend fun FirestoreCloudSyncManager.observeRemoteLeaves(
    db: FirebaseFirestore,
    uid: String
) {
    db.collection("users").document(uid).collection("leaves")
        .snapshots()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            handleFirestoreError(Exception(root), OperationType.LIST, "users/$uid/leaves")
        }
        .collect { snapshot: QuerySnapshot ->
            if (snapshot.metadata.hasPendingWrites()) return@collect
            syncMutex.withLock {
                if (hasDirtyLocalEdits && !activeIsReadOnly) return@withLock
                val remoteList = snapshot.documents.mapNotNull { doc ->
                    FirestoreSyncMapper.leaveFromSnapshot(doc)?.first?.also {
                        knownRemoteLeaveIds.add(doc.id)
                    }
                }
                applyRemoteLeavesOnly(
                    remoteList = remoteList,
                    allowDeleteMissing = !snapshot.metadata.isFromCache
                )
                markSyncedSuccess(
                    personnelCount = _syncState.value.syncedPersonnelCount,
                    leavesCount = remoteList.size,
                    permanenceCount = _syncState.value.syncedPermanenceCount
                )
            }
        }
}

internal suspend fun FirestoreCloudSyncManager.observeRemotePermanence(
    db: FirebaseFirestore,
    uid: String
) {
    db.collection("users").document(uid).collection("permanence")
        .snapshots()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            handleFirestoreError(Exception(root), OperationType.LIST, "users/$uid/permanence")
        }
        .collect { snapshot: QuerySnapshot ->
            if (snapshot.metadata.hasPendingWrites()) return@collect
            syncMutex.withLock {
                if (hasDirtyLocalEdits && !activeIsReadOnly) return@withLock
                val remoteList = snapshot.documents.mapNotNull { doc ->
                    FirestoreSyncMapper.permanenceFromSnapshot(doc)?.also {
                        knownRemotePermanenceIds.add(doc.id)
                    }
                }
                applyRemotePermanenceOnly(
                    remoteList = remoteList,
                    allowDeleteMissing = !snapshot.metadata.isFromCache
                )
                markSyncedSuccess(
                    personnelCount = _syncState.value.syncedPersonnelCount,
                    leavesCount = _syncState.value.syncedLeavesCount,
                    permanenceCount = remoteList.size
                )
            }
        }
}

internal suspend fun FirestoreCloudSyncManager.observeRemoteSettings(db: FirebaseFirestore, uid: String) {
    db.collection("users").document(uid).collection("preferences").document("app_settings")
        .snapshots()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            handleFirestoreError(Exception(root), OperationType.GET, "users/$uid/preferences/app_settings")
        }
        .collect { doc: DocumentSnapshot ->
            if (!doc.exists() || doc.metadata.hasPendingWrites()) return@collect
            syncMutex.withLock {
                if (activeIsReadOnly) {
                    val remoteSettings = FirestoreSyncMapper.settingsFromSnapshot(doc) ?: return@withLock
                    withRemoteApplySuppressed {
                        onPolicyThresholdSynced?.invoke(remoteSettings.dutyThresholdDays)
                        onUserNotificationScheduleSynced?.invoke(
                            remoteSettings.userNotificationHour,
                            remoteSettings.userNotificationMinute
                        )
                    }
                    return@withLock
                }
                if (hasDirtyLocalEdits) return@withLock
                knownRemoteSettingsExists = true
                val remoteSettings = FirestoreSyncMapper.settingsFromSnapshot(doc) ?: return@withLock
                applyRemoteSettingsOnly(remoteSettings)
            }
        }
}

internal suspend fun FirestoreCloudSyncManager.applyRemoteStateAuthoritativeToLocalImpl(
    remotePersonnel: List<Personnel>,
    remoteLeaves: List<LeaveRecord>,
    remotePermanence: List<PermanenceAssignment>,
    remoteSettings: SyncedAppSettings?,
    allowDeleteMissing: Boolean,
    isReadOnlyMode: Boolean = activeIsReadOnly,
    allowDeleteMissingLeaves: Boolean = allowDeleteMissing,
    allowDeleteMissingPermanence: Boolean = allowDeleteMissing
) {
    applyRemotePersonnelOnly(remotePersonnel, allowDeleteMissing)
    applyRemoteLeavesOnly(remoteLeaves, allowDeleteMissingLeaves)
    applyRemotePermanenceOnly(remotePermanence, allowDeleteMissingPermanence)
    if (remoteSettings != null) {
        if (isReadOnlyMode) {
            withRemoteApplySuppressed {
                onPolicyThresholdSynced?.invoke(remoteSettings.dutyThresholdDays)
                onUserNotificationScheduleSynced?.invoke(
                    remoteSettings.userNotificationHour,
                    remoteSettings.userNotificationMinute
                )
            }
        } else {
            applyRemoteSettingsOnly(remoteSettings)
        }
    }
}

internal suspend fun FirestoreCloudSyncManager.applyRemotePersonnelOnly(
    remoteList: List<Personnel>,
    allowDeleteMissing: Boolean
) {
    withRemoteApplySuppressed {
        val pendingDeletedIds = getPendingDeletedPersonnelIds()
        val effectiveRemote = remoteList.filter { it.id !in pendingDeletedIds }
        val localList = repository.getAllPersonnelIncludingDeletedOnce()
        val localById = localList.associateBy { it.id }
        val remoteIds = effectiveRemote.map { it.id }.toSet()

        val toUpsert = effectiveRemote.mapNotNull { rawRp ->
            val lp = localById[rawRp.id]
            // Never overwrite phone-local pinning from Cloud Sync
            val merged = stripPinForCloud(rawRp).copy(
                isPinned = lp?.isPinned ?: false,
                pinnedAtMillis = lp?.pinnedAtMillis ?: 0L
            )
            val rpSig = FirestoreSyncMapper.personnelSignature(stripPinForCloud(merged))
            val lpSig = lp?.let { FirestoreSyncMapper.personnelSignature(stripPinForCloud(it)) }
            if (lp == null || lpSig != rpSig) merged else null
        }
        if (toUpsert.isNotEmpty()) {
            repository.insertAll(toUpsert)
        }
        if (allowDeleteMissing) {
            val toDelete = localList.filter { it.id !in remoteIds }
            toDelete.forEach { repository.deleteById(it.id) }
        }
        syncedPersonnelSignatures.clear()
        repository.getAllPersonnelIncludingDeletedOnce().forEach { p ->
            syncedPersonnelSignatures[p.id] = FirestoreSyncMapper.personnelSignature(stripPinForCloud(p))
        }
    }
}

internal suspend fun FirestoreCloudSyncManager.applyRemoteLeavesOnly(
    remoteList: List<LeaveRecord>,
    allowDeleteMissing: Boolean = false
) {
    withRemoteApplySuppressed {
        val pendingDeletedIds = getPendingDeletedLeaveIds()
        val effectiveRemote = remoteList.filter { it.id !in pendingDeletedIds }
        val localList = repository.getAllLeavesOnce()
        val localById = localList.associateBy { it.id }
        val remoteIds = effectiveRemote.map { it.id }.toSet()

        val toUpsert = effectiveRemote.filter { rl ->
            val ll = localById[rl.id]
            ll == null || FirestoreSyncMapper.leaveSignature(ll) != FirestoreSyncMapper.leaveSignature(rl)
        }
        if (toUpsert.isNotEmpty()) {
            repository.insertAllLeaves(toUpsert)
        }
        if (allowDeleteMissing) {
            val toDelete = localList.filter { it.id !in remoteIds }
            toDelete.forEach { repository.deleteLeaveById(it.id) }
        }
        syncedLeaveSignatures.clear()
        repository.getAllLeavesOnce().forEach { l ->
            syncedLeaveSignatures[l.id] = FirestoreSyncMapper.leaveSignature(l)
        }
    }
}

internal suspend fun FirestoreCloudSyncManager.applyRemotePermanenceOnly(
    remoteList: List<PermanenceAssignment>,
    allowDeleteMissing: Boolean
) {
    withRemoteApplySuppressed {
        val pendingDeletedKeys = getPendingDeletedPermanenceKeys()
        val effectiveRemote = remoteList.filter { FirestoreSyncMapper.permanenceDocId(it) !in pendingDeletedKeys }
        val localList = repository.getAllPermanenceOnce()
        val localByKey = localList.associateBy { FirestoreSyncMapper.permanenceDocId(it) }
        val remoteByKey = effectiveRemote.associateBy { FirestoreSyncMapper.permanenceDocId(it) }

        val toUpsert = effectiveRemote.mapNotNull { rp ->
            val key = FirestoreSyncMapper.permanenceDocId(rp)
            val lp = localByKey[key]
            if (lp == null || FirestoreSyncMapper.permanenceSignature(lp) != FirestoreSyncMapper.permanenceSignature(rp)) {
                rp.copy(id = lp?.id ?: 0L)
            } else {
                null
            }
        }
        if (toUpsert.isNotEmpty()) {
            repository.upsertPermanenceAll(toUpsert)
        }
        if (allowDeleteMissing && effectiveRemote.isEmpty() && localList.isNotEmpty()) {
            repository.clearAllPermanence()
        } else if (allowDeleteMissing) {
            val missingKeys = localByKey.keys.filter { it !in remoteByKey.keys }
            if (missingKeys.isNotEmpty()) {
                val remaining = effectiveRemote.map { rp ->
                    val lp = localByKey[FirestoreSyncMapper.permanenceDocId(rp)]
                    rp.copy(id = lp?.id ?: 0L)
                }
                repository.clearAllPermanence()
                if (remaining.isNotEmpty()) {
                    repository.upsertPermanenceAll(remaining)
                }
            }
        }
        syncedPermanenceSignatures.clear()
        repository.getAllPermanenceOnce().forEach { pa ->
            syncedPermanenceSignatures[FirestoreSyncMapper.permanenceDocId(pa)] =
                FirestoreSyncMapper.permanenceSignature(pa)
        }
    }
}

internal suspend fun FirestoreCloudSyncManager.applyRemoteSettingsOnly(remoteSettings: SyncedAppSettings) {
    if (activeIsReadOnly) return
    val currentLocal = readLocalSettings()
    val remoteSig = FirestoreSyncMapper.settingsSignature(remoteSettings)
    val localSig = FirestoreSyncMapper.settingsSignature(currentLocal)
    val lastAppliedTs = syncPrefs.getLong(FirestoreCloudSyncManager.KEY_LAST_APPLIED_SETTINGS_TS, 0L)
    if (remoteSig != localSig && (remoteSettings.updatedAtMillis >= lastAppliedTs || syncedSettingsSignature == null)) {
        withRemoteApplySuppressed {
            applyRemoteSettings(remoteSettings)
        }
        syncPrefs.edit { putLong(FirestoreCloudSyncManager.KEY_LAST_APPLIED_SETTINGS_TS, remoteSettings.updatedAtMillis) }
    }
    syncedSettingsSignature = remoteSig
}

internal fun FirestoreCloudSyncManager.refreshKnownSignatures(
    personnel: List<Personnel>,
    leaves: List<LeaveRecord>,
    permanence: List<PermanenceAssignment>,
    settings: SyncedAppSettings
) {
    syncedPersonnelSignatures.clear()
    personnel.forEach { syncedPersonnelSignatures[it.id] = FirestoreSyncMapper.personnelSignature(stripPinForCloud(it)) }
    syncedLeaveSignatures.clear()
    leaves.forEach { syncedLeaveSignatures[it.id] = FirestoreSyncMapper.leaveSignature(it) }
    syncedPermanenceSignatures.clear()
    permanence.forEach {
        syncedPermanenceSignatures[FirestoreSyncMapper.permanenceDocId(it)] =
            FirestoreSyncMapper.permanenceSignature(it)
    }
    syncedSettingsSignature = FirestoreSyncMapper.settingsSignature(settings)
}

internal fun FirestoreCloudSyncManager.markSyncedSuccess(
    personnelCount: Int,
    leavesCount: Int,
    permanenceCount: Int
) {
    val now = System.currentTimeMillis()
    syncPrefs.edit { putLong(FirestoreCloudSyncManager.KEY_LAST_SYNC_TIME, now) }
    onLastBackupTimestampSynced(now)
    _syncState.value = CloudSyncStatusSnapshot(
        phase = CloudSyncPhase.SYNCED,
        lastSyncTimeMillis = now,
        syncedPersonnelCount = personnelCount,
        syncedLeavesCount = leavesCount,
        syncedPermanenceCount = permanenceCount,
        signedInEmail = activeEmail,
        isReadOnly = activeIsReadOnly,
        errorMessage = null
    )
}

internal suspend fun FirestoreCloudSyncManager.withRemoteApplySuppressed(block: suspend () -> Unit) {
    remoteApplyDepth.incrementAndGet()
    try {
        block()
    } finally {
        remoteApplyDepth.decrementAndGet()
    }
}
