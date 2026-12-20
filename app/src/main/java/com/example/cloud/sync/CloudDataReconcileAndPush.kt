package com.example.cloud

import android.util.Log
import com.example.data.LeaveRecord
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.util.Locale


internal suspend fun FirestoreCloudSyncManager.reconcileWithCloud(
    db: FirebaseFirestore,
    uid: String,
    isReadOnly: Boolean
) {
    val currentAuthUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
    if (currentAuthUid == null || currentAuthUid != activeAuthUid || uid != activeHostUid) return

    _syncState.value = _syncState.value.copy(
        phase = CloudSyncPhase.SYNCING,
        signedInEmail = activeEmail,
        isReadOnly = isReadOnly,
        errorMessage = null
    )

    syncMutex.withLock {
        try {
            val userDoc = db.collection("users").document(uid)
            val pSnap = userDoc.collection("personnel").get().await()
            val lSnap = userDoc.collection("leaves").get().await()
            val permSnap = userDoc.collection("permanence").get().await()
            val settingsSnap = runCatchingSuspend {
                userDoc.collection("preferences").document("app_settings").get().await()
            }.getOrNull()

            val remotePersonnel = pSnap.documents.mapNotNull { doc ->
                FirestoreSyncMapper.personnelFromSnapshot(doc)?.also {
                    knownRemotePersonnelIds.add(doc.id)
                }
            }
            val remoteLeaves = lSnap.documents.mapNotNull { doc ->
                FirestoreSyncMapper.leaveFromSnapshot(doc)?.also {
                    knownRemoteLeaveIds.add(doc.id)
                }
            }
            val remotePermanence = permSnap.documents.mapNotNull { doc ->
                FirestoreSyncMapper.permanenceFromSnapshot(doc)?.also {
                    knownRemotePermanenceIds.add(doc.id)
                }
            }
            val remoteSettings = settingsSnap?.let {
                FirestoreSyncMapper.settingsFromSnapshot(it)?.also {
                    knownRemoteSettingsExists = true
                }
            }

            val isFirstSyncForUid = initialMergeUid != uid
            val pendingEdits = hasDirtyLocalEdits
            val cloudCompletelyEmpty = remotePersonnel.isEmpty() &&
                remoteLeaves.isEmpty() &&
                remotePermanence.isEmpty() &&
                remoteSettings == null

            if (isReadOnly) {
                // User mode: retrieve all operational data (personnel, leaves, permanence) and
                // official dutyThresholdDays policy while keeping local appearance, language, and UI settings intact.
                applyRemoteStateAuthoritativeToLocal(
                    remotePersonnel = remotePersonnel.map { it.first },
                    remoteLeaves = remoteLeaves.map { it.first },
                    remotePermanence = remotePermanence,
                    remoteSettings = remoteSettings,
                    allowDeleteMissing = !pSnap.metadata.isFromCache,
                    allowDeleteMissingLeaves = !lSnap.metadata.isFromCache,
                    allowDeleteMissingPermanence = !permSnap.metadata.isFromCache,
                    isReadOnlyMode = true
                )
                initialMergeUid = uid
                markSyncedSuccess(
                    personnelCount = remotePersonnel.size,
                    leavesCount = remoteLeaves.size,
                    permanenceCount = remotePermanence.size
                )
                return@withLock
            }

            // Administrator bidirectional reconciliation
            val localPersonnel = repository.getAllPersonnelIncludingDeletedOnce()
            val localLeaves = repository.getAllLeavesOnce()
            val localPermanence = repository.getAllPermanenceOnce()
            val localSettings = readLocalSettings()

            if (cloudCompletelyEmpty) {
                // Push everything local to Cloud for initial backup
                pushAllLocalRecordsToCloud(
                    db = db,
                    uid = uid,
                    personnel = localPersonnel,
                    leaves = localLeaves,
                    permanence = localPermanence,
                    settings = localSettings
                )
                initialMergeUid = uid
                hasDirtyLocalEdits = false
                hasDirtyPermanenceEdits = false
                markSyncedSuccess(
                    personnelCount = localPersonnel.size,
                    leavesCount = localLeaves.size,
                    permanenceCount = localPermanence.size
                )
            } else if (isFirstSyncForUid || pendingEdits) {
                // Smart bidirectional merge preserving local offline edits and pulling remote items
                val preferCloudPermanenceOnColdStart = isFirstSyncForUid && !hasDirtyPermanenceEdits
                val mergeSucceeded = mergeLocalAndRemoteAdmin(
                    db = db,
                    uid = uid,
                    localPersonnel = localPersonnel,
                    localLeaves = localLeaves,
                    localPermanence = localPermanence,
                    localSettings = localSettings,
                    remotePersonnel = remotePersonnel,
                    remoteLeaves = remoteLeaves,
                    remotePermanence = remotePermanence,
                    remoteSettings = remoteSettings,
                    preferLocalSettings = (pendingEdits && remoteSettings == null) ||
                        (pendingEdits && localSettings.updatedAtMillis >= (remoteSettings?.updatedAtMillis ?: 0L)),
                    preferCloudPermanenceOnColdStart = preferCloudPermanenceOnColdStart
                )
                initialMergeUid = uid
                hasDirtyLocalEdits = !mergeSucceeded
                if (mergeSucceeded) {
                    hasDirtyPermanenceEdits = false
                }
            } else {
                // Clean synced device: apply cloud state so multi-device edits propagate reliably
                applyRemoteStateAuthoritativeToLocal(
                    remotePersonnel = remotePersonnel.map { it.first },
                    remoteLeaves = remoteLeaves.map { it.first },
                    remotePermanence = remotePermanence,
                    remoteSettings = remoteSettings,
                    allowDeleteMissing = !pSnap.metadata.isFromCache,
                    allowDeleteMissingLeaves = !lSnap.metadata.isFromCache,
                    allowDeleteMissingPermanence = !permSnap.metadata.isFromCache
                )
                markSyncedSuccess(
                    personnelCount = remotePersonnel.size,
                    leavesCount = remoteLeaves.size,
                    permanenceCount = remotePermanence.size
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val path = "users/$uid"
            handleFirestoreError(e, OperationType.GET, path)
            val isOffline = (e as? FirebaseFirestoreException)?.code ==
                FirebaseFirestoreException.Code.UNAVAILABLE
            _syncState.value = _syncState.value.copy(
                phase = if (isOffline) CloudSyncPhase.OFFLINE_PENDING else CloudSyncPhase.ERROR,
                signedInEmail = activeEmail,
                isReadOnly = isReadOnly,
                errorMessage = e.localizedMessage
            )
        }
    }
}

internal suspend fun FirestoreCloudSyncManager.mergeLocalAndRemoteAdmin(
    db: FirebaseFirestore,
    uid: String,
    localPersonnel: List<Personnel>,
    localLeaves: List<LeaveRecord>,
    localPermanence: List<PermanenceAssignment>,
    localSettings: SyncedAppSettings,
    remotePersonnel: List<Pair<Personnel, Long>>,
    remoteLeaves: List<Pair<LeaveRecord, Long>>,
    remotePermanence: List<PermanenceAssignment>,
    remoteSettings: SyncedAppSettings?,
    preferLocalSettings: Boolean,
    preferCloudPermanenceOnColdStart: Boolean = false
): Boolean {
    val remoteById = remotePersonnel.associate { it.first.id to it }.toMutableMap()
    val remoteByReg = remotePersonnel
        .filter { it.first.registrationNumber.isNotBlank() }
        .associateBy { it.first.registrationNumber.trim().lowercase(Locale.ROOT) }

    var nextFreeId = maxOf(
        localPersonnel.maxOfOrNull { it.id } ?: 0L,
        remotePersonnel.maxOfOrNull { it.first.id } ?: 0L
    ) + 1L

    val idRemap = mutableMapOf<Long, Long>()
    val finalLocalPersonnel = mutableListOf<Personnel>()
    val personnelToPush = mutableListOf<Personnel>()

    for (lp in localPersonnel) {
        val normReg = lp.registrationNumber.trim().lowercase(Locale.ROOT)
        val matchedById = remoteById[lp.id]
        val matchedByReg = if (normReg.isNotBlank()) remoteByReg[normReg] else null

        when {
            matchedById != null && (
                normReg.isBlank() ||
                    matchedById.first.registrationNumber.trim().lowercase(Locale.ROOT) == normReg
                ) -> {
                val cloudLp = stripPinForCloud(lp)
                val cloudMatched = stripPinForCloud(matchedById.first)
                val chosenLocal = if (hasDirtyLocalEdits) lp else cloudMatched.copy(
                    isPinned = lp.isPinned,
                    pinnedAtMillis = lp.pinnedAtMillis
                )
                finalLocalPersonnel.add(chosenLocal)
                if (FirestoreSyncMapper.personnelSignature(stripPinForCloud(chosenLocal)) !=
                    FirestoreSyncMapper.personnelSignature(cloudMatched)
                ) {
                    personnelToPush.add(stripPinForCloud(chosenLocal))
                }
            }
            matchedByReg != null -> {
                // Same person existed under another ID -> adopt Cloud ID
                val targetId = matchedByReg.first.id
                idRemap[lp.id] = targetId
                val cloudMatched = stripPinForCloud(matchedByReg.first)
                val chosenLocal = if (hasDirtyLocalEdits) lp.copy(id = targetId) else cloudMatched.copy(
                    isPinned = lp.isPinned,
                    pinnedAtMillis = lp.pinnedAtMillis
                )
                finalLocalPersonnel.add(chosenLocal)
                if (FirestoreSyncMapper.personnelSignature(stripPinForCloud(chosenLocal)) !=
                    FirestoreSyncMapper.personnelSignature(cloudMatched)
                ) {
                    personnelToPush.add(stripPinForCloud(chosenLocal))
                }
            }
            matchedById != null -> {
                // ID collision with a different remote person -> allocate fresh ID for local item
                val assignedId = nextFreeId++
                idRemap[lp.id] = assignedId
                val reassigned = lp.copy(id = assignedId)
                finalLocalPersonnel.add(reassigned)
                personnelToPush.add(stripPinForCloud(reassigned))
            }
            else -> {
                // Purely new local person -> push as-is (without pin state)
                finalLocalPersonnel.add(lp)
                personnelToPush.add(stripPinForCloud(lp))
            }
        }
    }

    // Add any remote personnel that didn't exist locally (always local pin = false),
    // excluding items explicitly deleted offline while disconnected.
    val pendingDeletedPersonnelIds = getPendingDeletedPersonnelIds()
    val localPersonnelIdsBefore = localPersonnel.map { it.id }.toSet()
    val effectivePendingDeletedPersonnelIds = pendingDeletedPersonnelIds.filter { it !in localPersonnelIdsBefore }.toSet()
    removePendingDeletedPersonnelIds(pendingDeletedPersonnelIds.filter { it in localPersonnelIdsBefore })

    val localIdsAfterMerge = finalLocalPersonnel.map { it.id }.toSet()
    for ((rp, _) in remotePersonnel) {
        if (rp.id !in localIdsAfterMerge && rp.id !in effectivePendingDeletedPersonnelIds) {
            finalLocalPersonnel.add(stripPinForCloud(rp))
        }
    }

    // Merge leaves
    var nextFreeLeaveId = maxOf(
        localLeaves.maxOfOrNull { it.id } ?: 0L,
        remoteLeaves.maxOfOrNull { it.first.id } ?: 0L
    ) + 1L

    fun leaveNaturalKey(l: LeaveRecord): String =
        "${l.registrationNumber.trim().lowercase(Locale.ROOT)}|${l.startDateMillis}|${l.returnDateMillis}"

    val remoteLeavesByNatural = remoteLeaves.associate { leaveNaturalKey(it.first) to it.first }
    val remoteLeavesById = remoteLeaves.associate { it.first.id to it.first }
    val finalLocalLeaves = mutableListOf<LeaveRecord>()
    val leavesToPush = mutableListOf<LeaveRecord>()

    for (ll in localLeaves) {
        val remappedPid = idRemap[ll.personnelId] ?: ll.personnelId
        val adjustedLocal = ll.copy(personnelId = remappedPid)
        val natKey = leaveNaturalKey(adjustedLocal)
        val matchedNatural = remoteLeavesByNatural[natKey]
        val matchedById = remoteLeavesById[adjustedLocal.id]

        when {
            matchedNatural != null -> {
                finalLocalLeaves.add(matchedNatural)
            }
            matchedById != null -> {
                val assignedId = nextFreeLeaveId++
                val reassigned = adjustedLocal.copy(id = assignedId)
                finalLocalLeaves.add(reassigned)
                leavesToPush.add(reassigned)
            }
            else -> {
                finalLocalLeaves.add(adjustedLocal)
                leavesToPush.add(adjustedLocal)
            }
        }
    }
    val pendingDeletedLeaveIds = getPendingDeletedLeaveIds()
    val localLeaveIds = localLeaves.map { it.id }.toSet()
    val effectivePendingDeletedLeaveIds = pendingDeletedLeaveIds.filter { it !in localLeaveIds }.toSet()

    val mergedLeaveNaturalKeys = finalLocalLeaves.map { leaveNaturalKey(it) }.toSet()
    for ((rl, _) in remoteLeaves) {
        if (rl.id !in effectivePendingDeletedLeaveIds && leaveNaturalKey(rl) !in mergedLeaveNaturalKeys) {
            finalLocalLeaves.add(rl)
        }
    }

    // Merge permanence slots by natural key YYYY-MM_day
    val localPermMap = localPermanence.associateBy { FirestoreSyncMapper.permanenceDocId(it) }
    val remotePermMap = remotePermanence.associateBy { FirestoreSyncMapper.permanenceDocId(it) }
    val pendingDeletedPermKeys = getPendingDeletedPermanenceKeys()
    val effectivePendingDeletedPermKeys = pendingDeletedPermKeys.filter { it !in localPermMap.keys }.toSet()
    removePendingDeletedPermanenceKeys(pendingDeletedPermKeys.filter { it in localPermMap.keys })

    val remoteMonthsWithData = remotePermanence.map { it.yearMonth }.toSet()
    val allPermKeys = (localPermMap.keys + remotePermMap.keys).distinct()
    val finalPermanence = mutableListOf<PermanenceAssignment>()
    val permToPush = mutableListOf<PermanenceAssignment>()

    for (key in allPermKeys) {
        val lp = localPermMap[key]?.let { slot ->
            slot.copy(personnelId = idRemap[slot.personnelId] ?: slot.personnelId)
        }
        val rp = remotePermMap[key]
        when {
            lp != null && rp != null -> {
                val chosen = if (preferCloudPermanenceOnColdStart) {
                    rp
                } else if (lp.updatedAtMillis >= rp.updatedAtMillis) {
                    lp
                } else {
                    rp
                }
                finalPermanence.add(chosen)
                if (!preferCloudPermanenceOnColdStart &&
                    chosen == lp &&
                    FirestoreSyncMapper.permanenceSignature(lp) != FirestoreSyncMapper.permanenceSignature(rp)
                ) {
                    permToPush.add(lp)
                }
            }
            lp != null -> {
                // On cold start / fresh install, never clobber an already cloud-backed month with unedited auto-generated rows
                if (preferCloudPermanenceOnColdStart && lp.yearMonth in remoteMonthsWithData && !lp.isLocked) {
                    continue
                }
                finalPermanence.add(lp)
                permToPush.add(lp)
            }
            rp != null && key !in effectivePendingDeletedPermKeys -> {
                finalPermanence.add(rp)
            }
        }
    }

    // Apply merged data into Room cleanly under remoteApply suppression
    withRemoteApplySuppressed {
        if (idRemap.isNotEmpty()) {
            repository.clearPersonnel()
        }
        if (finalLocalPersonnel.isNotEmpty()) {
            repository.insertAll(finalLocalPersonnel)
        }
        if (idRemap.isNotEmpty() || finalLocalLeaves.isNotEmpty()) {
            repository.insertAllLeaves(finalLocalLeaves)
        }
        if (finalPermanence.isNotEmpty()) {
            val existingLocalSlots = repository.getAllPermanenceOnce()
                .associateBy { FirestoreSyncMapper.permanenceDocId(it) }
            val normalizedSlots = finalPermanence.map { slot ->
                val existingSlot = existingLocalSlots[FirestoreSyncMapper.permanenceDocId(slot)]
                slot.copy(id = existingSlot?.id ?: 0L)
            }
            repository.upsertPermanenceAll(normalizedSlots)
        }

        if (remoteSettings != null && !preferLocalSettings) {
            applyRemoteSettings(remoteSettings)
            syncedSettingsSignature = FirestoreSyncMapper.settingsSignature(remoteSettings)
        } else if (idRemap.isNotEmpty()) {
            val remappedOrder = localSettings.permanenceCustomOrderIds.map { idRemap[it] ?: it }.distinct()
            val updatedSettings = localSettings.copy(permanenceCustomOrderIds = remappedOrder)
            applyRemoteSettings(updatedSettings)
        }
    }

    // Push local deltas & propagate pending deletions to Cloud
    var allDeletesSucceeded = true

    val remotePersonnelIdsSet = remotePersonnel.map { it.first.id }.toSet()
    val deletedPersonnelSucceeded = mutableListOf<Long>()
    for (delId in effectivePendingDeletedPersonnelIds) {
        val needsRemoteDelete = delId in remotePersonnelIdsSet || delId.toString() in knownRemotePersonnelIds
        if (!needsRemoteDelete || deletePersonnelDoc(db, uid, delId.toString())) {
            deletedPersonnelSucceeded.add(delId)
        } else {
            allDeletesSucceeded = false
        }
    }
    removePendingDeletedPersonnelIds(deletedPersonnelSucceeded)
    personnelToPush.forEach { pushPersonnelDoc(db, uid, it) }

    val remoteLeaveIdsSet = remoteLeaves.map { it.first.id }.toSet()
    val deletedLeavesSucceeded = mutableListOf<Long>()
    for (delId in effectivePendingDeletedLeaveIds) {
        val needsRemoteDelete = delId in remoteLeaveIdsSet || delId.toString() in knownRemoteLeaveIds
        if (!needsRemoteDelete || deleteLeaveDoc(db, uid, delId.toString())) {
            deletedLeavesSucceeded.add(delId)
        } else {
            allDeletesSucceeded = false
        }
    }
    removePendingDeletedLeaveIds(deletedLeavesSucceeded)
    removePendingDeletedLeaveIds(pendingDeletedLeaveIds.filter { it in localLeaveIds })
    leavesToPush.forEach { pushLeaveDoc(db, uid, it) }

    val deletedPermSucceeded = mutableListOf<String>()
    for (delKey in effectivePendingDeletedPermKeys) {
        val needsRemoteDelete = delKey in remotePermMap.keys || delKey in knownRemotePermanenceIds
        if (!needsRemoteDelete || deletePermanenceDoc(db, uid, delKey)) {
            deletedPermSucceeded.add(delKey)
        } else {
            allDeletesSucceeded = false
        }
    }
    removePendingDeletedPermanenceKeys(deletedPermSucceeded)
    permToPush.forEach { pushPermanenceDoc(db, uid, it) }

    if (remoteSettings == null || preferLocalSettings || idRemap.isNotEmpty()) {
        pushSettingsDoc(db, uid, readLocalSettings())
    }

    refreshKnownSignatures(
        personnel = repository.getAllPersonnelIncludingDeletedOnce(),
        leaves = repository.getAllLeavesOnce(),
        permanence = repository.getAllPermanenceOnce(),
        settings = readLocalSettings()
    )
    markSyncedSuccess(
        personnelCount = finalLocalPersonnel.size,
        leavesCount = finalLocalLeaves.size,
        permanenceCount = finalPermanence.size
    )
    return allDeletesSucceeded
}

internal suspend fun FirestoreCloudSyncManager.pushAllLocalRecordsToCloud(
    db: FirebaseFirestore,
    uid: String,
    personnel: List<Personnel>,
    leaves: List<LeaveRecord>,
    permanence: List<PermanenceAssignment>,
    settings: SyncedAppSettings
) {
    personnel.forEach { pushPersonnelDoc(db, uid, it) }
    leaves.forEach { pushLeaveDoc(db, uid, it) }
    permanence.forEach { pushPermanenceDoc(db, uid, it) }
    pushSettingsDoc(db, uid, settings)
    refreshKnownSignatures(personnel, leaves, permanence, settings)
}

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
    docRef: com.google.firebase.firestore.DocumentReference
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
