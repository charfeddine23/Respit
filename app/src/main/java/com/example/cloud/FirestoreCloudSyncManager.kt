package com.example.cloud

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import com.example.data.LeaveRecord
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.example.data.PersonnelRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.snapshots
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

@OptIn(FlowPreview::class)
class FirestoreCloudSyncManager(
    context: Context,
    private val repository: PersonnelRepository,
    private val firestore: FirebaseFirestore?,
    private val scope: CoroutineScope,
    private val readLocalSettings: () -> SyncedAppSettings,
    private val applyRemoteSettings: suspend (SyncedAppSettings) -> Unit,
    private val onLastBackupTimestampSynced: (Long) -> Unit,
    private val onPolicyThresholdSynced: (suspend (Int) -> Unit)? = null,
    private val onUserNotificationScheduleSynced: (suspend (Int, Int) -> Unit)? = null
) {
    private val syncPrefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("cloud_sync_meta_prefs", Context.MODE_PRIVATE)

    private val syncMutex = Mutex()
    private val remoteApplyDepth = AtomicInteger(0)

    private val _syncState = MutableStateFlow(
        CloudSyncStatusSnapshot(
            phase = CloudSyncPhase.LOCAL_ONLY_GUEST,
            lastSyncTimeMillis = syncPrefs.getLong(KEY_LAST_SYNC_TIME, 0L)
        )
    )
    val syncState: StateFlow<CloudSyncStatusSnapshot> = _syncState.asStateFlow()

    private val _userAccessLogs = MutableStateFlow<List<UserAccessLogEntry>>(emptyList())
    val userAccessLogs: StateFlow<List<UserAccessLogEntry>> = _userAccessLogs.asStateFlow()

    private val _isUserAccessLogsLoading = MutableStateFlow(false)
    val isUserAccessLogsLoading: StateFlow<Boolean> = _isUserAccessLogsLoading.asStateFlow()

    private val settingsDirtyTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 32)
    private val dataDirtyTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 32)

    private var activeSessionJob: Job? = null
    private var activeUid: String? = null
    private var activeIsReadOnly: Boolean = false
    private var activeEmail: String? = null
    private var lastSessionStartMillis: Long = 0L

    // Known remote existence flags so updates preserve createdAt cleanly
    private val knownRemotePersonnelIds = mutableSetOf<String>()
    private val knownRemoteLeaveIds = mutableSetOf<String>()
    private val knownRemotePermanenceIds = mutableSetOf<String>()
    private var knownRemoteSettingsExists = false

    // Last pushed/applied signatures to prevent echo loops
    private val syncedPersonnelSignatures = mutableMapOf<Long, String>()
    private val syncedLeaveSignatures = mutableMapOf<Long, String>()
    private val syncedPermanenceSignatures = mutableMapOf<String, String>()
    private var syncedSettingsSignature: String? = null

    companion object {
        private const val TAG = "CloudSync"
        private const val KEY_INITIAL_MERGE_UID = "pref_cloud_initial_merge_uid"
        private const val KEY_LAST_SYNC_TIME = "pref_cloud_last_sync_time"
        private const val KEY_DIRTY_LOCAL_EDITS = "pref_cloud_dirty_local_edits"
        private const val KEY_LAST_APPLIED_SETTINGS_TS = "pref_cloud_last_applied_settings_ts"
        private const val KEY_PENDING_DELETED_LEAVE_IDS = "pref_cloud_pending_deleted_leave_ids"
    }

    private var hasDirtyLocalEdits: Boolean
        get() = syncPrefs.getBoolean(KEY_DIRTY_LOCAL_EDITS, false)
        set(value) = syncPrefs.edit { putBoolean(KEY_DIRTY_LOCAL_EDITS, value) }

    private var initialMergeUid: String
        get() = syncPrefs.getString(KEY_INITIAL_MERGE_UID, "") ?: ""
        set(value) = syncPrefs.edit { putString(KEY_INITIAL_MERGE_UID, value) }

    private fun getPendingDeletedLeaveIds(): Set<Long> =
        syncPrefs.getStringSet(KEY_PENDING_DELETED_LEAVE_IDS, emptySet())
            ?.mapNotNull { it.toLongOrNull() }
            ?.filter { it > 0L }
            ?.toSet()
            ?: emptySet()

    private fun addPendingDeletedLeaveId(leaveId: Long) {
        if (leaveId <= 0L) return
        val updated = (syncPrefs.getStringSet(KEY_PENDING_DELETED_LEAVE_IDS, emptySet()) ?: emptySet())
            .toMutableSet()
        updated.add(leaveId.toString())
        syncPrefs.edit { putStringSet(KEY_PENDING_DELETED_LEAVE_IDS, updated) }
    }

    private fun removePendingDeletedLeaveIds(leaveIds: Collection<Long>) {
        if (leaveIds.isEmpty()) return
        val current = (syncPrefs.getStringSet(KEY_PENDING_DELETED_LEAVE_IDS, emptySet()) ?: emptySet())
            .toMutableSet()
        var changed = false
        for (id in leaveIds) {
            if (current.remove(id.toString())) changed = true
        }
        if (changed) {
            syncPrefs.edit { putStringSet(KEY_PENDING_DELETED_LEAVE_IDS, current) }
        }
    }

    fun markLeaveDeletedLocally(leaveId: Long) {
        if (remoteApplyDepth.get() > 0) return
        if (activeIsReadOnly) return
        addPendingDeletedLeaveId(leaveId)
        hasDirtyLocalEdits = true
        dataDirtyTrigger.tryEmit(Unit)
    }

    fun clearPendingLeaveDeletion(leaveId: Long) {
        if (leaveId <= 0L) return
        removePendingDeletedLeaveIds(listOf(leaveId))
    }

    fun markLocalDataChanged() {
        if (remoteApplyDepth.get() > 0) return
        if (activeIsReadOnly) return
        hasDirtyLocalEdits = true
        dataDirtyTrigger.tryEmit(Unit)
    }

    fun markLocalSettingsChanged() {
        if (remoteApplyDepth.get() > 0) return
        if (activeIsReadOnly) return
        hasDirtyLocalEdits = true
        settingsDirtyTrigger.tryEmit(Unit)
    }

    fun startOrRefreshSession(uid: String?, email: String?, isReadOnly: Boolean) {
        val db = firestore
        val authUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        val verifiedUid = uid?.takeIf { it.isNotBlank() && authUser?.uid == it }

        if (db == null || verifiedUid == null) {
            stopSession(reason = "unauthenticated_or_guest")
            return
        }

        val sameSession = activeSessionJob?.isActive == true &&
            activeUid == verifiedUid &&
            activeIsReadOnly == isReadOnly

        if (sameSession) {
            activeEmail = email ?: authUser?.email
            val now = System.currentTimeMillis()
            if (now - lastSessionStartMillis > 1_500L) {
                lastSessionStartMillis = now
                triggerSyncNow(reason = "app_entry_refresh")
            }
            return
        }

        stopSession(clearState = false)
        lastSessionStartMillis = System.currentTimeMillis()
        activeUid = verifiedUid
        activeIsReadOnly = isReadOnly
        activeEmail = email ?: authUser?.email

        knownRemotePersonnelIds.clear()
        knownRemoteLeaveIds.clear()
        knownRemotePermanenceIds.clear()
        knownRemoteSettingsExists = false
        syncedPersonnelSignatures.clear()
        syncedLeaveSignatures.clear()
        syncedPermanenceSignatures.clear()
        syncedSettingsSignature = null

        _syncState.value = _syncState.value.copy(
            phase = CloudSyncPhase.SYNCING,
            signedInEmail = activeEmail,
            isReadOnly = isReadOnly,
            errorMessage = null
        )

        activeSessionJob = scope.launch(Dispatchers.IO) {
            // 1. Immediate full reconciliation on session start / app entry
            reconcileWithCloud(db = db, uid = verifiedUid, isReadOnly = isReadOnly)

            // 2. Attach real-time Firestore snapshot listeners on data collections + policy threshold observer
            launch { observeRemotePersonnel(db, verifiedUid) }
            launch { observeRemoteLeaves(db, verifiedUid) }
            launch { observeRemotePermanence(db, verifiedUid) }
            launch { observeRemoteSettings(db, verifiedUid) }
            if (!isReadOnly) {
                launch { observeUserAccessLogs(db, verifiedUid) }
            }

            // 3. For Administrator: automatically push local Room & Settings changes
            if (!isReadOnly) {
                launch {
                    repository.allPersonnelIncludingDeleted
                        .drop(1)
                        .debounce(450L)
                        .collect {
                            pushLocalDeltaToCloud(db, verifiedUid)
                        }
                }
                launch {
                    repository.allLeaves
                        .drop(1)
                        .debounce(450L)
                        .collect {
                            pushLocalDeltaToCloud(db, verifiedUid)
                        }
                }
                launch {
                    repository.allPermanenceAssignments
                        .drop(1)
                        .debounce(450L)
                        .collect {
                            pushLocalDeltaToCloud(db, verifiedUid)
                        }
                }
                launch {
                    dataDirtyTrigger
                        .debounce(350L)
                        .collect {
                            pushLocalDeltaToCloud(db, verifiedUid)
                        }
                }
                launch {
                    settingsDirtyTrigger
                        .debounce(400L)
                        .collect {
                            pushLocalSettingsOnly(db, verifiedUid)
                        }
                }
            }
        }
    }

    fun triggerSyncNow(reason: String = "manual") {
        val db = firestore ?: return
        val uid = activeUid?.takeIf { it.isNotBlank() } ?: return
        val authUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        if (authUid != uid) return

        scope.launch(Dispatchers.IO) {
            Log.d(TAG, "Triggering cloud sync ($reason) for uid=$uid")
            reconcileWithCloud(db = db, uid = uid, isReadOnly = activeIsReadOnly)
        }
    }

    fun stopSession(clearState: Boolean = true, reason: String = "stopped") {
        activeSessionJob?.cancel()
        activeSessionJob = null
        activeUid = null
        activeEmail = null
        activeIsReadOnly = false
        knownRemotePersonnelIds.clear()
        knownRemoteLeaveIds.clear()
        knownRemotePermanenceIds.clear()
        knownRemoteSettingsExists = false
        syncedPersonnelSignatures.clear()
        syncedLeaveSignatures.clear()
        syncedPermanenceSignatures.clear()
        syncedSettingsSignature = null
        _userAccessLogs.value = emptyList()
        _isUserAccessLogsLoading.value = false
        if (clearState) {
            _syncState.value = CloudSyncStatusSnapshot(
                phase = CloudSyncPhase.LOCAL_ONLY_GUEST,
                lastSyncTimeMillis = syncPrefs.getLong(KEY_LAST_SYNC_TIME, 0L),
                signedInEmail = null,
                isReadOnly = false,
                errorMessage = null
            )
        }
        Log.d(TAG, "Cloud sync session stopped ($reason)")
    }

    suspend fun logUserAccess(entry: UserAccessLogEntry): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        val authUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        val uid = activeUid?.takeIf { it.isNotBlank() && authUser?.uid == it } ?: authUser?.uid
            ?: return Result.failure(IllegalStateException("User not signed in"))
        val ts = if (entry.timestampMillis > 0L) entry.timestampMillis else System.currentTimeMillis()
        val logId = "log_${ts}_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val path = "users/$uid/user_access_logs/$logId"
        return try {
            val payload = FirestoreSyncMapper.userAccessLogToMap(
                entry.copy(timestampMillis = ts, docId = logId)
            )
            db.collection("users")
                .document(uid)
                .collection("user_access_logs")
                .document(logId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun refreshUserAccessLogs(): Result<List<UserAccessLogEntry>> {
        if (activeIsReadOnly) return Result.success(emptyList())
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        val authUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        val uid = activeUid?.takeIf { it.isNotBlank() && it == authUid } ?: authUid
            ?: return Result.failure(IllegalStateException("User not signed in"))
        _isUserAccessLogsLoading.value = true
        return try {
            val snap = db.collection("users")
                .document(uid)
                .collection("user_access_logs")
                .orderBy("timestampMillis", Query.Direction.DESCENDING)
                .limit(200)
                .get()
                .await()
            val list = snap.documents.mapNotNull { FirestoreSyncMapper.userAccessLogFromSnapshot(it) }
            _userAccessLogs.value = list
            Result.success(list)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/$uid/user_access_logs")
            Result.failure(e)
        } finally {
            _isUserAccessLogsLoading.value = false
        }
    }

    suspend fun clearAllUserAccessLogs(): Result<Unit> {
        if (activeIsReadOnly) return Result.failure(IllegalStateException("Read-only access"))
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        val authUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        val uid = activeUid?.takeIf { it.isNotBlank() && it == authUid } ?: authUid
            ?: return Result.failure(IllegalStateException("User not signed in"))
        return try {
            val col = db.collection("users").document(uid).collection("user_access_logs")
            val snap = col.get().await()
            val docs = snap.documents
            for (chunk in docs.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            _userAccessLogs.value = emptyList()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/user_access_logs")
            Result.failure(e)
        }
    }

    private suspend fun observeUserAccessLogs(db: FirebaseFirestore, uid: String) {
        db.collection("users")
            .document(uid)
            .collection("user_access_logs")
            .orderBy("timestampMillis", Query.Direction.DESCENDING)
            .limit(200)
            .snapshots()
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                handleFirestoreError(Exception(root), OperationType.LIST, "users/$uid/user_access_logs")
            }
            .collect { snapshot ->
                val entries = snapshot.documents.mapNotNull { FirestoreSyncMapper.userAccessLogFromSnapshot(it) }
                _userAccessLogs.value = entries
            }
    }

    private suspend fun reconcileWithCloud(
        db: FirebaseFirestore,
        uid: String,
        isReadOnly: Boolean
    ) {
        if (runCatching { Firebase.auth.currentUser?.uid }.getOrNull() != uid) return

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
                val settingsSnap = userDoc.collection("preferences").document("app_settings").get().await()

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
                    markSyncedSuccess(
                        personnelCount = localPersonnel.size,
                        leavesCount = localLeaves.size,
                        permanenceCount = localPermanence.size
                    )
                } else if (isFirstSyncForUid || pendingEdits) {
                    // Smart bidirectional merge preserving local offline edits and pulling remote items
                    mergeLocalAndRemoteAdmin(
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
                        preferLocalSettings = pendingEdits && remoteSettings == null ||
                            (pendingEdits && localSettings.updatedAtMillis >= (remoteSettings?.updatedAtMillis ?: 0L))
                    )
                    initialMergeUid = uid
                    hasDirtyLocalEdits = false
                } else {
                    // Clean synced device: apply cloud state so multi-device edits propagate reliably
                    applyRemoteStateAuthoritativeToLocal(
                        remotePersonnel = remotePersonnel.map { it.first },
                        remoteLeaves = remoteLeaves.map { it.first },
                        remotePermanence = remotePermanence,
                        remoteSettings = remoteSettings,
                        allowDeleteMissing = !pSnap.metadata.isFromCache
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

    private suspend fun mergeLocalAndRemoteAdmin(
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
        preferLocalSettings: Boolean
    ) {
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

        // Add any remote personnel that didn't exist locally (always local pin = false)
        val localIdsAfterMerge = finalLocalPersonnel.map { it.id }.toSet()
        for ((rp, _) in remotePersonnel) {
            if (rp.id !in localIdsAfterMerge) {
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
                    val chosen = if (lp.updatedAtMillis >= rp.updatedAtMillis) lp else rp
                    finalPermanence.add(chosen)
                    if (chosen == lp && FirestoreSyncMapper.permanenceSignature(lp) != FirestoreSyncMapper.permanenceSignature(rp)) {
                        permToPush.add(lp)
                    }
                }
                lp != null -> {
                    finalPermanence.add(lp)
                    permToPush.add(lp)
                }
                rp != null -> {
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

        // Push local deltas to Cloud
        personnelToPush.forEach { pushPersonnelDoc(db, uid, it) }
        val leavesToDeleteInMerge = effectivePendingDeletedLeaveIds.filter { delId ->
            remoteLeaves.any { it.first.id == delId } || delId.toString() in knownRemoteLeaveIds
        }
        for (delId in leavesToDeleteInMerge) {
            deleteLeaveDoc(db, uid, delId.toString())
        }
        removePendingDeletedLeaveIds(effectivePendingDeletedLeaveIds)
        leavesToPush.forEach { pushLeaveDoc(db, uid, it) }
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
    }

    private suspend fun pushAllLocalRecordsToCloud(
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

    private suspend fun pushLocalDeltaToCloud(db: FirebaseFirestore, uid: String) {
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

                // 1. Personnel upserts & deletions
                val currentPersonnelIds = localPersonnel.map { it.id }.toSet()
                val deletedPersonnelIds = syncedPersonnelSignatures.keys.filter { it !in currentPersonnelIds }
                for (delId in deletedPersonnelIds) {
                    deletePersonnelDoc(db, uid, delId.toString())
                    syncedPersonnelSignatures.remove(delId)
                    anyPushed = true
                }
                for (p in localPersonnel) {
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
                    }
                    syncedLeaveSignatures.remove(delId)
                    anyPushed = true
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
                val deletedPermKeys = syncedPermanenceSignatures.keys.filter { it !in currentPermMap.keys }
                for (delKey in deletedPermKeys) {
                    deletePermanenceDoc(db, uid, delKey)
                    syncedPermanenceSignatures.remove(delKey)
                    anyPushed = true
                }
                for ((key, pa) in currentPermMap) {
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

                hasDirtyLocalEdits = false
                if (anyPushed) {
                    markSyncedSuccess(
                        personnelCount = localPersonnel.size,
                        leavesCount = localLeaves.size,
                        permanenceCount = localPermanence.size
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

    private suspend fun pushLocalSettingsOnly(db: FirebaseFirestore, uid: String) {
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
                hasDirtyLocalEdits = false
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, "users/$uid/preferences/app_settings")
            }
        }
    }

    private fun stripPinForCloud(p: Personnel): Personnel =
        if (!p.isPinned && p.pinnedAtMillis == 0L) p else p.copy(isPinned = false, pinnedAtMillis = 0L)

    suspend fun fetchCloudPersonnelForSelection(
        uid: String? = activeUid ?: runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
    ): Result<List<Personnel>> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        val safeUid = uid ?: return Result.failure(IllegalStateException("User not signed in"))
        return try {
            val snap = db.collection("users").document(safeUid).collection("personnel").get().await()
            val remoteList = snap.documents.mapNotNull { doc ->
                FirestoreSyncMapper.personnelFromSnapshot(doc)?.first?.let { stripPinForCloud(it) }
            }
            if (!hasDirtyLocalEdits || activeIsReadOnly) {
                applyRemotePersonnelOnly(
                    remoteList = remoteList,
                    allowDeleteMissing = !snap.metadata.isFromCache
                )
            }
            Result.success(
                remoteList.filter { !it.isDeleted }.sortedBy { it.fullName.lowercase(Locale.ROOT) }
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/$safeUid/personnel")
            Result.failure(e)
        }
    }

    private suspend fun pushPersonnelDoc(db: FirebaseFirestore, uid: String, personnel: Personnel) {
        if (personnel.id <= 0L) return
        val cloudPersonnel = stripPinForCloud(personnel)
        val docId = FirestoreSyncMapper.personnelDocId(cloudPersonnel)
        val docRef = db.collection("users").document(uid).collection("personnel").document(docId)
        val now = System.currentTimeMillis()
        upsertWithCreatedAtPreservation(
            docKeySet = knownRemotePersonnelIds,
            docId = docId,
            path = "users/$uid/personnel/$docId",
            createPayload = { FirestoreSyncMapper.personnelToMap(cloudPersonnel, now, includeCreatedAt = true) },
            updatePayload = { FirestoreSyncMapper.personnelToMap(cloudPersonnel, now, includeCreatedAt = false) },
            docRef = docRef
        )
    }

    private suspend fun deletePersonnelDoc(db: FirebaseFirestore, uid: String, docId: String) {
        val path = "users/$uid/personnel/$docId"
        try {
            db.collection("users").document(uid).collection("personnel").document(docId).delete().await()
            knownRemotePersonnelIds.remove(docId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
        }
    }

    private suspend fun pushLeaveDoc(db: FirebaseFirestore, uid: String, leave: LeaveRecord) {
        if (leave.id <= 0L) return
        val docId = FirestoreSyncMapper.leaveDocId(leave)
        val docRef = db.collection("users").document(uid).collection("leaves").document(docId)
        val now = System.currentTimeMillis()
        upsertWithCreatedAtPreservation(
            docKeySet = knownRemoteLeaveIds,
            docId = docId,
            path = "users/$uid/leaves/$docId",
            createPayload = { FirestoreSyncMapper.leaveToMap(leave, now, includeCreatedAt = true) },
            updatePayload = { FirestoreSyncMapper.leaveToMap(leave, now, includeCreatedAt = false) },
            docRef = docRef
        )
    }

    private suspend fun deleteLeaveDoc(db: FirebaseFirestore, uid: String, docId: String): Boolean {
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

    private suspend fun pushPermanenceDoc(db: FirebaseFirestore, uid: String, pa: PermanenceAssignment) {
        val docId = FirestoreSyncMapper.permanenceDocId(pa)
        val docRef = db.collection("users").document(uid).collection("permanence").document(docId)
        val now = maxOf(System.currentTimeMillis(), pa.updatedAtMillis)
        upsertWithCreatedAtPreservation(
            docKeySet = knownRemotePermanenceIds,
            docId = docId,
            path = "users/$uid/permanence/$docId",
            createPayload = { FirestoreSyncMapper.permanenceToMap(pa, now, includeCreatedAt = true) },
            updatePayload = { FirestoreSyncMapper.permanenceToMap(pa, now, includeCreatedAt = false) },
            docRef = docRef
        )
    }

    private suspend fun deletePermanenceDoc(db: FirebaseFirestore, uid: String, docId: String) {
        val path = "users/$uid/permanence/$docId"
        try {
            db.collection("users").document(uid).collection("permanence").document(docId).delete().await()
            knownRemotePermanenceIds.remove(docId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
        }
    }

    private suspend fun pushSettingsDoc(db: FirebaseFirestore, uid: String, settings: SyncedAppSettings) {
        val docRef = db.collection("users").document(uid).collection("preferences").document("app_settings")
        val path = "users/$uid/preferences/app_settings"
        val now = System.currentTimeMillis()
        try {
            if (knownRemoteSettingsExists) {
                try {
                    docRef.update(FirestoreSyncMapper.settingsToMap(settings, now, includeCreatedAt = false)).await()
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
                Log.w(TAG, "Pre-write fetch failed for $path", fetchErr)
                null
            }
            if (existing?.exists() == true) {
                knownRemoteSettingsExists = true
                docRef.update(FirestoreSyncMapper.settingsToMap(settings, now, includeCreatedAt = false)).await()
            } else {
                docRef.set(FirestoreSyncMapper.settingsToMap(settings, now, includeCreatedAt = true)).await()
                knownRemoteSettingsExists = true
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            throw e
        }
    }

    private suspend fun upsertWithCreatedAtPreservation(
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
                Log.w(TAG, "Pre-write fetch failed for $path", fetchErr)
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

    private suspend fun observeRemotePersonnel(db: FirebaseFirestore, uid: String) {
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

    private suspend fun observeRemoteLeaves(db: FirebaseFirestore, uid: String) {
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

    private suspend fun observeRemotePermanence(db: FirebaseFirestore, uid: String) {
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

    private suspend fun observeRemoteSettings(db: FirebaseFirestore, uid: String) {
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

    internal suspend fun applyRemoteStateAuthoritativeToLocal(
        remotePersonnel: List<Personnel>,
        remoteLeaves: List<LeaveRecord>,
        remotePermanence: List<PermanenceAssignment>,
        remoteSettings: SyncedAppSettings?,
        allowDeleteMissing: Boolean,
        isReadOnlyMode: Boolean = activeIsReadOnly
    ) {
        applyRemotePersonnelOnly(remotePersonnel, allowDeleteMissing)
        applyRemoteLeavesOnly(remoteLeaves, allowDeleteMissing)
        applyRemotePermanenceOnly(remotePermanence, allowDeleteMissing)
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

    private suspend fun applyRemotePersonnelOnly(
        remoteList: List<Personnel>,
        allowDeleteMissing: Boolean
    ) {
        withRemoteApplySuppressed {
            val localList = repository.getAllPersonnelIncludingDeletedOnce()
            val localById = localList.associateBy { it.id }
            val remoteIds = remoteList.map { it.id }.toSet()

            val toUpsert = remoteList.mapNotNull { rawRp ->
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

    private suspend fun applyRemoteLeavesOnly(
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

    private suspend fun applyRemotePermanenceOnly(
        remoteList: List<PermanenceAssignment>,
        allowDeleteMissing: Boolean
    ) {
        withRemoteApplySuppressed {
            val localList = repository.getAllPermanenceOnce()
            val localByKey = localList.associateBy { FirestoreSyncMapper.permanenceDocId(it) }
            val remoteByKey = remoteList.associateBy { FirestoreSyncMapper.permanenceDocId(it) }

            val toUpsert = remoteList.mapNotNull { rp ->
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
            if (allowDeleteMissing && remoteList.isEmpty() && localList.isNotEmpty()) {
                repository.clearAllPermanence()
            } else if (allowDeleteMissing) {
                val missingKeys = localByKey.keys.filter { it !in remoteByKey.keys }
                if (missingKeys.isNotEmpty()) {
                    val remaining = remoteList.map { rp ->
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

    private suspend fun applyRemoteSettingsOnly(remoteSettings: SyncedAppSettings) {
        if (activeIsReadOnly) return
        val currentLocal = readLocalSettings()
        val remoteSig = FirestoreSyncMapper.settingsSignature(remoteSettings)
        val localSig = FirestoreSyncMapper.settingsSignature(currentLocal)
        val lastAppliedTs = syncPrefs.getLong(KEY_LAST_APPLIED_SETTINGS_TS, 0L)
        if (remoteSig != localSig && (remoteSettings.updatedAtMillis >= lastAppliedTs || syncedSettingsSignature == null)) {
            withRemoteApplySuppressed {
                applyRemoteSettings(remoteSettings)
            }
            syncPrefs.edit { putLong(KEY_LAST_APPLIED_SETTINGS_TS, remoteSettings.updatedAtMillis) }
        }
        syncedSettingsSignature = remoteSig
    }

    private fun refreshKnownSignatures(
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

    private fun markSyncedSuccess(
        personnelCount: Int,
        leavesCount: Int,
        permanenceCount: Int
    ) {
        val now = System.currentTimeMillis()
        syncPrefs.edit { putLong(KEY_LAST_SYNC_TIME, now) }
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

    private suspend fun withRemoteApplySuppressed(block: suspend () -> Unit) {
        remoteApplyDepth.incrementAndGet()
        try {
            block()
        } finally {
            remoteApplyDepth.decrementAndGet()
        }
    }
}
