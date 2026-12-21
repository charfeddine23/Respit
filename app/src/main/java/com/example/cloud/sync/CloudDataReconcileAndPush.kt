package com.example.cloud

import com.example.data.LeaveRecord
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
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

