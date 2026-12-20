package com.example.cloud

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import com.example.BuildConfig
import com.example.data.LeaveRecord
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.example.data.PersonnelRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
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
import kotlinx.coroutines.tasks.await
import java.util.concurrent.atomic.AtomicInteger


@OptIn(FlowPreview::class)
class FirestoreCloudSyncManager(
    context: Context,
    internal val repository: PersonnelRepository,
    internal val firestore: FirebaseFirestore?,
    internal val scope: CoroutineScope,
    internal val readLocalSettings: () -> SyncedAppSettings,
    internal val applyRemoteSettings: suspend (SyncedAppSettings) -> Unit,
    internal val onLastBackupTimestampSynced: (Long) -> Unit,
    internal val onPolicyThresholdSynced: (suspend (Int) -> Unit)? = null,
    internal val onUserNotificationScheduleSynced: (suspend (Int, Int) -> Unit)? = null,
    internal val onWorkspaceMembershipInvalidated: (suspend (revoked: Boolean) -> Unit)? = null,
    internal val onBoundPersonnelFromCloudSynced: (suspend (personnelId: Long, isLocked: Boolean) -> Unit)? = null,
    internal val onAdminAuthorizationInvalidated: (suspend (AdminAccountStatus) -> Unit)? = null
) {
    internal val syncPrefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("cloud_sync_meta_prefs", Context.MODE_PRIVATE)

    internal val syncMutex = Mutex()
    internal val remoteApplyDepth = AtomicInteger(0)

    internal inline fun <T> runCatchingSuspend(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Result.failure(e)
    }

    internal val _syncState = MutableStateFlow(
        CloudSyncStatusSnapshot(
            phase = CloudSyncPhase.LOCAL_ONLY_GUEST,
            lastSyncTimeMillis = syncPrefs.getLong(KEY_LAST_SYNC_TIME, 0L)
        )
    )
    val syncState: StateFlow<CloudSyncStatusSnapshot> = _syncState.asStateFlow()

    internal val _userAccessLogs = MutableStateFlow<List<UserAccessLogEntry>>(emptyList())
    val userAccessLogs: StateFlow<List<UserAccessLogEntry>> = _userAccessLogs.asStateFlow()

    internal val _isUserAccessLogsLoading = MutableStateFlow(false)
    val isUserAccessLogsLoading: StateFlow<Boolean> = _isUserAccessLogsLoading.asStateFlow()

    internal val _workspaceConfig = MutableStateFlow<WorkspaceActivationConfig?>(null)
    val workspaceConfig: StateFlow<WorkspaceActivationConfig?> = _workspaceConfig.asStateFlow()

    internal val _workspaceMembers = MutableStateFlow<List<WorkspaceMember>>(emptyList())
    val workspaceMembers: StateFlow<List<WorkspaceMember>> = _workspaceMembers.asStateFlow()

    internal val _isWorkspaceMembersLoading = MutableStateFlow(false)
    val isWorkspaceMembersLoading: StateFlow<Boolean> = _isWorkspaceMembersLoading.asStateFlow()

    internal val _adminAccessRequests = MutableStateFlow<List<AdminAccessRequest>>(emptyList())
    val adminAccessRequests: StateFlow<List<AdminAccessRequest>> = _adminAccessRequests.asStateFlow()

    internal val _adminActivationCodes = MutableStateFlow<List<AdminActivationCodeEntry>>(emptyList())
    val adminActivationCodes: StateFlow<List<AdminActivationCodeEntry>> = _adminActivationCodes.asStateFlow()

    internal val _approvedAdmins = MutableStateFlow<List<ApprovedAdminRecord>>(emptyList())
    val approvedAdmins: StateFlow<List<ApprovedAdminRecord>> = _approvedAdmins.asStateFlow()

    internal val _isSuperAdminConsoleLoading = MutableStateFlow(false)
    val isSuperAdminConsoleLoading: StateFlow<Boolean> = _isSuperAdminConsoleLoading.asStateFlow()

    internal val _errorReports = MutableStateFlow<List<ErrorReportEntry>>(emptyList())
    val errorReports: StateFlow<List<ErrorReportEntry>> = _errorReports.asStateFlow()

    internal val _claimedPersonnelOwners = MutableStateFlow<Map<Long, String>>(emptyMap())
    val claimedPersonnelOwners: StateFlow<Map<Long, String>> = _claimedPersonnelOwners.asStateFlow()

    internal val _claimedByOtherPersonnelIds = MutableStateFlow<Set<Long>>(emptySet())
    val claimedByOtherPersonnelIds: StateFlow<Set<Long>> = _claimedByOtherPersonnelIds.asStateFlow()

    internal val _lastFetchedRemotePersonnelCount = MutableStateFlow(0)
    val lastFetchedRemotePersonnelCount: StateFlow<Int> = _lastFetchedRemotePersonnelCount.asStateFlow()

    internal val settingsDirtyTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 32)
    internal val dataDirtyTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 32)
    internal val flushDirtyTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 32)

    internal var activeSessionJob: Job? = null
    internal var activeUid: String? = null
    @Volatile internal var activeHostUid: String? = null
    @Volatile internal var activeAuthUid: String? = null
    @Volatile internal var activeAllowedMemberUids: List<String> = emptyList()
    internal var activeIsReadOnly: Boolean = false
    internal var activeEmail: String? = null
    internal var lastSessionStartMillis: Long = 0L
    @Volatile internal var pendingLocalPersonaBindMillis: Long = 0L

    // Known remote existence flags so updates preserve createdAt cleanly
    internal val knownRemotePersonnelIds = mutableSetOf<String>()
    internal val knownRemoteLeaveIds = mutableSetOf<String>()
    internal val knownRemotePermanenceIds = mutableSetOf<String>()
    internal var knownRemoteSettingsExists = false

    // Last pushed/applied signatures to prevent echo loops
    internal val syncedPersonnelSignatures = mutableMapOf<Long, String>()
    internal val syncedLeaveSignatures = mutableMapOf<Long, String>()
    internal val syncedPermanenceSignatures = mutableMapOf<String, String>()
    internal var syncedSettingsSignature: String? = null

    companion object {
        internal const val TAG = "CloudSync"
        const val SUPER_ADMIN_EMAIL = "charfeddine23aa@gmail.com"
        internal const val KEY_INITIAL_MERGE_UID = "pref_cloud_initial_merge_uid"
        internal const val KEY_LAST_SYNC_TIME = "pref_cloud_last_sync_time"
        internal const val KEY_DIRTY_LOCAL_EDITS = "pref_cloud_dirty_local_edits"
        internal const val KEY_DIRTY_PERMANENCE_EDITS = "pref_cloud_dirty_permanence_edits"
        internal const val KEY_LAST_APPLIED_SETTINGS_TS = "pref_cloud_last_applied_settings_ts"
        internal const val KEY_PENDING_DELETED_LEAVE_IDS = "pref_cloud_pending_deleted_leave_ids"
        internal const val KEY_PENDING_DELETED_PERSONNEL_IDS = "pref_cloud_pending_deleted_personnel_ids"
        internal const val KEY_PENDING_DELETED_PERMANENCE_KEYS = "pref_cloud_pending_deleted_permanence_keys"

        fun isSuperAdminEmail(email: String?): Boolean =
            email?.trim()?.equals(SUPER_ADMIN_EMAIL, ignoreCase = true) == true
    }

    internal var hasDirtyLocalEdits: Boolean
        get() = syncPrefs.getBoolean(KEY_DIRTY_LOCAL_EDITS, false)
        set(value) = syncPrefs.edit { putBoolean(KEY_DIRTY_LOCAL_EDITS, value) }

    internal var hasDirtyPermanenceEdits: Boolean
        get() = syncPrefs.getBoolean(KEY_DIRTY_PERMANENCE_EDITS, false)
        set(value) = syncPrefs.edit { putBoolean(KEY_DIRTY_PERMANENCE_EDITS, value) }

    internal var initialMergeUid: String
        get() = syncPrefs.getString(KEY_INITIAL_MERGE_UID, "") ?: ""
        set(value) = syncPrefs.edit { putString(KEY_INITIAL_MERGE_UID, value) }

    internal fun getPendingDeletedLeaveIds(): Set<Long> =
        syncPrefs.getStringSet(KEY_PENDING_DELETED_LEAVE_IDS, emptySet())
            ?.mapNotNull { it.toLongOrNull() }
            ?.filter { it > 0L }
            ?.toSet()
            ?: emptySet()

    internal fun addPendingDeletedLeaveId(leaveId: Long) {
        if (leaveId <= 0L) return
        val updated = (syncPrefs.getStringSet(KEY_PENDING_DELETED_LEAVE_IDS, emptySet()) ?: emptySet())
            .toMutableSet()
        updated.add(leaveId.toString())
        syncPrefs.edit { putStringSet(KEY_PENDING_DELETED_LEAVE_IDS, updated) }
    }

    internal fun removePendingDeletedLeaveIds(leaveIds: Collection<Long>) {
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

    internal fun getPendingDeletedPersonnelIds(): Set<Long> =
        syncPrefs.getStringSet(KEY_PENDING_DELETED_PERSONNEL_IDS, emptySet())
            ?.mapNotNull { it.toLongOrNull() }
            ?.filter { it > 0L }
            ?.toSet()
            ?: emptySet()

    internal fun addPendingDeletedPersonnelIds(personnelIds: Collection<Long>) {
        val valid = personnelIds.filter { it > 0L }
        if (valid.isEmpty()) return
        val updated = (syncPrefs.getStringSet(KEY_PENDING_DELETED_PERSONNEL_IDS, emptySet()) ?: emptySet())
            .toMutableSet()
        valid.forEach { updated.add(it.toString()) }
        syncPrefs.edit { putStringSet(KEY_PENDING_DELETED_PERSONNEL_IDS, updated) }
    }

    internal fun removePendingDeletedPersonnelIds(personnelIds: Collection<Long>) {
        if (personnelIds.isEmpty()) return
        val current = (syncPrefs.getStringSet(KEY_PENDING_DELETED_PERSONNEL_IDS, emptySet()) ?: emptySet())
            .toMutableSet()
        var changed = false
        for (id in personnelIds) {
            if (current.remove(id.toString())) changed = true
        }
        if (changed) {
            syncPrefs.edit { putStringSet(KEY_PENDING_DELETED_PERSONNEL_IDS, current) }
        }
    }

    fun markPersonnelDeletedLocally(personnelId: Long) {
        markPersonnelDeletedLocally(listOf(personnelId))
    }

    fun markPersonnelDeletedLocally(personnelIds: Collection<Long>) {
        if (remoteApplyDepth.get() > 0) return
        if (activeIsReadOnly) return
        val valid = personnelIds.filter { it > 0L }
        if (valid.isEmpty()) return
        addPendingDeletedPersonnelIds(valid)
        hasDirtyLocalEdits = true
        dataDirtyTrigger.tryEmit(Unit)
    }

    fun clearPendingPersonnelDeletion(personnelId: Long) {
        if (personnelId <= 0L) return
        removePendingDeletedPersonnelIds(listOf(personnelId))
    }

    fun clearPendingPersonnelDeletions(personnelIds: Collection<Long>) {
        val valid = personnelIds.filter { it > 0L }
        if (valid.isEmpty()) return
        removePendingDeletedPersonnelIds(valid)
    }

    internal fun getPendingDeletedPermanenceKeys(): Set<String> =
        syncPrefs.getStringSet(KEY_PENDING_DELETED_PERMANENCE_KEYS, emptySet())
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: emptySet()

    internal fun addPendingDeletedPermanenceKeys(keys: Collection<String>) {
        val valid = keys.filter { it.isNotBlank() }
        if (valid.isEmpty()) return
        val updated = (syncPrefs.getStringSet(KEY_PENDING_DELETED_PERMANENCE_KEYS, emptySet()) ?: emptySet())
            .toMutableSet()
        updated.addAll(valid)
        syncPrefs.edit { putStringSet(KEY_PENDING_DELETED_PERMANENCE_KEYS, updated) }
    }

    internal fun removePendingDeletedPermanenceKeys(keys: Collection<String>) {
        if (keys.isEmpty()) return
        val current = (syncPrefs.getStringSet(KEY_PENDING_DELETED_PERMANENCE_KEYS, emptySet()) ?: emptySet())
            .toMutableSet()
        if (current.removeAll(keys.toSet())) {
            syncPrefs.edit { putStringSet(KEY_PENDING_DELETED_PERMANENCE_KEYS, current) }
        }
    }

    fun markPermanenceDeletedLocally(keys: Collection<String>) {
        if (remoteApplyDepth.get() > 0) return
        if (activeIsReadOnly) return
        val valid = keys.filter { it.isNotBlank() }
        if (valid.isEmpty()) return
        addPendingDeletedPermanenceKeys(valid)
        hasDirtyPermanenceEdits = true
        hasDirtyLocalEdits = true
        dataDirtyTrigger.tryEmit(Unit)
    }

    fun clearPendingPermanenceDeletions(keys: Collection<String>) {
        val valid = keys.filter { it.isNotBlank() }
        if (valid.isEmpty()) return
        removePendingDeletedPermanenceKeys(valid)
    }

    fun markLocalDataChanged(immediate: Boolean = false) {
        if (remoteApplyDepth.get() > 0) return
        if (activeIsReadOnly) return
        hasDirtyLocalEdits = true
        if (immediate) {
            flushDirtyTrigger.tryEmit(Unit)
        } else {
            dataDirtyTrigger.tryEmit(Unit)
        }
    }

    fun markLocalPermanenceChanged(immediate: Boolean = false) {
        if (remoteApplyDepth.get() > 0) return
        if (activeIsReadOnly) return
        hasDirtyPermanenceEdits = true
        hasDirtyLocalEdits = true
        if (immediate) {
            flushDirtyTrigger.tryEmit(Unit)
        } else {
            dataDirtyTrigger.tryEmit(Unit)
        }
    }

    fun markLocalSettingsChanged(immediate: Boolean = false) {
        if (remoteApplyDepth.get() > 0) return
        if (activeIsReadOnly) return
        hasDirtyLocalEdits = true
        if (immediate) {
            flushDirtyTrigger.tryEmit(Unit)
        } else {
            settingsDirtyTrigger.tryEmit(Unit)
        }
    }

    fun isInitialCloudSyncPendingForAutoGen(): Boolean {
        if (firestore == null || activeIsReadOnly) return false
        val authUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: return false
        val hostUid = activeHostUid?.takeIf { it.isNotBlank() } ?: authUid
        if (initialMergeUid != hostUid) return true
        return _syncState.value.phase == CloudSyncPhase.SYNCING
    }

    fun startOrRefreshSession(
        uid: String?,
        email: String?,
        isReadOnly: Boolean,
        hostUid: String? = null,
        forceRefresh: Boolean = false
    ) {
        val db = firestore
        val authUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        val verifiedAuthUid = uid?.takeIf { it.isNotBlank() && authUser?.uid == it }
        val resolvedHostUid = if (isReadOnly) {
            hostUid?.trim()?.takeIf { it.isNotBlank() }
        } else {
            verifiedAuthUid
        }

        if (db == null || verifiedAuthUid == null || resolvedHostUid == null) {
            stopSession(
                reason = if (isReadOnly && resolvedHostUid == null) {
                    "missing_workspace_binding"
                } else {
                    "unauthenticated_or_guest"
                }
            )
            return
        }

        val sameSession = activeSessionJob?.isActive == true &&
            activeAuthUid == verifiedAuthUid &&
            activeHostUid == resolvedHostUid &&
            activeIsReadOnly == isReadOnly

        if (sameSession) {
            activeEmail = email ?: authUser?.email
            val now = System.currentTimeMillis()
            if (forceRefresh || now - lastSessionStartMillis > 1_500L) {
                lastSessionStartMillis = now
                triggerSyncNow(reason = if (forceRefresh) "forced_session_refresh" else "app_entry_refresh")
            }
            return
        }

        stopSession(clearState = false)
        lastSessionStartMillis = System.currentTimeMillis()
        activeAuthUid = verifiedAuthUid
        activeHostUid = resolvedHostUid
        activeUid = resolvedHostUid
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
            if (!isReadOnly) {
                ensureAdminWorkspaceInitialized(
                    db = db,
                    adminUid = verifiedAuthUid,
                    adminEmail = activeEmail.orEmpty()
                )
            }

            // 1. Immediate full reconciliation on session start / app entry
            reconcileWithCloud(db = db, uid = resolvedHostUid, isReadOnly = isReadOnly)

            // 2. Attach real-time Firestore snapshot listeners on data collections + workspace observers
            if (isReadOnly) {
                launch { observeUserMembershipAndWorkspace(db, resolvedHostUid, verifiedAuthUid) }
                launch { observeClaimedPersonnel(db, resolvedHostUid, verifiedAuthUid) }
                launch { observeRemotePersonnel(db, resolvedHostUid) }
                launch { observeRemoteLeaves(db, resolvedHostUid) }
                launch { observeRemotePermanence(db, resolvedHostUid) }
                launch { observeRemoteSettings(db, resolvedHostUid) }
            } else {
                if (isSuperAdminEmail(activeEmail)) {
                    launch { observeSuperAdminConsole(db) }
                } else {
                    launch { observeSubAdminAuthorization(db, verifiedAuthUid) }
                }
                launch { observeAdminWorkspaceAndMembers(db, resolvedHostUid) }
                launch { observeRemotePersonnel(db, resolvedHostUid) }
                launch { observeRemoteLeaves(db, resolvedHostUid) }
                launch { observeRemotePermanence(db, resolvedHostUid) }
                launch { observeRemoteSettings(db, resolvedHostUid) }
                launch { observeUserAccessLogs(db, resolvedHostUid) }
            }

            // 3. For Administrator: automatically push local Room & Settings changes
            if (!isReadOnly) {
                launch {
                    repository.allPersonnelIncludingDeleted
                        .drop(1)
                        .debounce(450L)
                        .collect {
                            pushLocalDeltaToCloud(db, resolvedHostUid)
                        }
                }
                launch {
                    repository.allLeaves
                        .drop(1)
                        .debounce(450L)
                        .collect {
                            pushLocalDeltaToCloud(db, resolvedHostUid)
                        }
                }
                launch {
                    repository.allPermanenceAssignments
                        .drop(1)
                        .debounce(450L)
                        .collect {
                            pushLocalDeltaToCloud(db, resolvedHostUid)
                        }
                }
                launch {
                    dataDirtyTrigger
                        .debounce(350L)
                        .collect {
                            pushLocalDeltaToCloud(db, resolvedHostUid)
                        }
                }
                launch {
                    settingsDirtyTrigger
                        .debounce(400L)
                        .collect {
                            pushLocalSettingsOnly(db, resolvedHostUid)
                        }
                }
                launch {
                    flushDirtyTrigger
                        .collect {
                            pushLocalDeltaToCloud(db, resolvedHostUid)
                        }
                }
            }
        }
    }

    fun triggerSyncNow(reason: String = "manual") {
        val db = firestore ?: return
        val hostUid = activeHostUid?.takeIf { it.isNotBlank() } ?: return
        val expectedAuthUid = activeAuthUid?.takeIf { it.isNotBlank() } ?: return
        val currentAuthUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        if (currentAuthUid != expectedAuthUid) return

        scope.launch(Dispatchers.IO) {
            if (BuildConfig.DEBUG) Log.d(TAG, "Triggering cloud sync ($reason)")
            reconcileWithCloud(db = db, uid = hostUid, isReadOnly = activeIsReadOnly)
        }
    }

    fun stopSession(clearState: Boolean = true, reason: String = "stopped") {
        activeSessionJob?.cancel()
        activeSessionJob = null
        activeUid = null
        activeHostUid = null
        activeAuthUid = null
        activeAllowedMemberUids = emptyList()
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
        _adminAccessRequests.value = emptyList()
        _adminActivationCodes.value = emptyList()
        _approvedAdmins.value = emptyList()
        _errorReports.value = emptyList()
        _isSuperAdminConsoleLoading.value = false
        if (clearState) {
            _workspaceConfig.value = null
            _workspaceMembers.value = emptyList()
            _isWorkspaceMembersLoading.value = false
            _claimedPersonnelOwners.value = emptyMap()
            _claimedByOtherPersonnelIds.value = emptySet()
            _lastFetchedRemotePersonnelCount.value = 0
            _syncState.value = CloudSyncStatusSnapshot(
                phase = CloudSyncPhase.LOCAL_ONLY_GUEST,
                lastSyncTimeMillis = syncPrefs.getLong(KEY_LAST_SYNC_TIME, 0L),
                signedInEmail = null,
                isReadOnly = false,
                errorMessage = null
            )
        }
        if (BuildConfig.DEBUG) Log.d(TAG, "Cloud sync session stopped ($reason)")
    }

    suspend fun logUserAccess(entry: UserAccessLogEntry): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        val authUser = runCatching { Firebase.auth.currentUser }.getOrNull()
            ?: return Result.failure(IllegalStateException("User not signed in"))
        val targetHostUid = activeHostUid?.takeIf { it.isNotBlank() } ?: authUser.uid
        val ts = if (entry.timestampMillis > 0L) entry.timestampMillis else System.currentTimeMillis()
        val logId = "log_${ts}_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val path = "users/$targetHostUid/user_access_logs/$logId"
        val enforcedEmail = authUser.email?.takeIf { it.isNotBlank() } ?: entry.email
        return try {
            val payload = FirestoreSyncMapper.userAccessLogToMap(
                entry.copy(timestampMillis = ts, docId = logId, email = enforcedEmail)
            )
            db.collection("users")
                .document(targetHostUid)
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


    // -------------------------------------------------------------------------
    // Delegated Cloud Operations (implemented in com.example.cloud.sync files)
    // -------------------------------------------------------------------------

    data class UserWorkspaceResolution(
        val binding: UserWorkspaceBinding,
        val config: WorkspaceActivationConfig?,
        val member: WorkspaceMember?
    )

    suspend fun fetchCloudPersonnelForSelection(
        hostUid: String? = activeHostUid
    ): Result<List<Personnel>> = fetchCloudPersonnelForSelectionImpl(hostUid)

    internal suspend fun applyRemoteStateAuthoritativeToLocal(
        remotePersonnel: List<Personnel>,
        remoteLeaves: List<LeaveRecord>,
        remotePermanence: List<PermanenceAssignment>,
        remoteSettings: SyncedAppSettings?,
        allowDeleteMissing: Boolean,
        isReadOnlyMode: Boolean = activeIsReadOnly,
        allowDeleteMissingLeaves: Boolean = allowDeleteMissing,
        allowDeleteMissingPermanence: Boolean = allowDeleteMissing
    ) = applyRemoteStateAuthoritativeToLocalImpl(
        remotePersonnel = remotePersonnel,
        remoteLeaves = remoteLeaves,
        remotePermanence = remotePermanence,
        remoteSettings = remoteSettings,
        allowDeleteMissing = allowDeleteMissing,
        isReadOnlyMode = isReadOnlyMode,
        allowDeleteMissingLeaves = allowDeleteMissingLeaves,
        allowDeleteMissingPermanence = allowDeleteMissingPermanence
    )

    suspend fun ensureAdminWorkspaceReady(): Result<WorkspaceActivationConfig> =
        ensureAdminWorkspaceReadyImpl()

    suspend fun updateWorkspaceActivationSettings(
        paused: Boolean? = null,
        requireApproval: Boolean? = null,
        expiresAtMillis: Long? = null,
        maxMembers: Int? = null,
        workspaceTitle: String? = null
    ): Result<WorkspaceActivationConfig> =
        updateWorkspaceActivationSettingsImpl(paused, requireApproval, expiresAtMillis, maxMembers, workspaceTitle)

    suspend fun rotateActivationKey(revokeExistingSessions: Boolean): Result<WorkspaceActivationConfig> =
        rotateActivationKeyImpl(revokeExistingSessions)

    suspend fun approveWorkspaceMember(memberUid: String): Result<Unit> =
        approveWorkspaceMemberImpl(memberUid)

    suspend fun revokeWorkspaceMember(memberUid: String): Result<Unit> =
        revokeWorkspaceMemberImpl(memberUid)

    suspend fun removeWorkspaceMember(memberUid: String): Result<Unit> =
        removeWorkspaceMemberImpl(memberUid)

    suspend fun assignMemberPersonnel(memberUid: String, personnelId: Long): Result<Unit> =
        assignMemberPersonnelImpl(memberUid, personnelId)

    suspend fun resolveExistingUserWorkspaceStatus(memberUid: String): UserWorkspaceResolution? =
        resolveExistingUserWorkspaceStatusImpl(memberUid)

    suspend fun joinWorkspaceByKey(
        rawKey: String,
        email: String,
        displayName: String,
        deviceInfo: String
    ): ActivationJoinResult =
        joinWorkspaceByKeyImpl(rawKey, email, displayName, deviceInfo)

    suspend fun bindUserPersonaOnce(
        adminUid: String,
        memberUid: String,
        personnelId: Long
    ): Result<Unit> =
        bindUserPersonaOnceImpl(adminUid, memberUid, personnelId)

    suspend fun leaveWorkspaceAsUser(memberUid: String): Result<Unit> =
        leaveWorkspaceAsUserImpl(memberUid)

    suspend fun resolveAdminAccessAfterGoogleSignIn(): AdminAccessResolution =
        resolveAdminAccessAfterGoogleSignInImpl()

    suspend fun submitAdminAccessRequest(
        workspaceTitle: String,
        deviceInfo: String
    ): Result<AdminAccessRequest> =
        submitAdminAccessRequestImpl(workspaceTitle, deviceInfo)

    suspend fun redeemAdminActivationCode(rawCode: String): AdminCodeRedeemResult =
        redeemAdminActivationCodeImpl(rawCode)

    suspend fun approveAdminRequest(applicantUid: String): Result<AdminActivationCodeEntry> =
        approveAdminRequestImpl(applicantUid)

    suspend fun issueManualAdminActivationCode(
        targetEmail: String,
        workspaceTitle: String
    ): Result<AdminActivationCodeEntry> =
        issueManualAdminActivationCodeImpl(targetEmail, workspaceTitle)

    suspend fun revokeOrDeleteAdminRequest(
        applicantUid: String,
        deleteEntirely: Boolean
    ): Result<Unit> =
        revokeOrDeleteAdminRequestImpl(applicantUid, deleteEntirely)

    suspend fun setSubAdminAccessStatus(
        adminUid: String,
        activationCode: String,
        targetStatus: AdminAccountStatus
    ): Result<Unit> =
        setSubAdminAccessStatusImpl(adminUid, activationCode, targetStatus)

    suspend fun rotateSubAdminActivationCode(
        adminUid: String,
        oldCode: String,
        targetEmail: String,
        workspaceTitle: String
    ): Result<AdminActivationCodeEntry> =
        rotateSubAdminActivationCodeImpl(adminUid, oldCode, targetEmail, workspaceTitle)

    suspend fun setErrorReportStatus(docId: String, status: ErrorReportStatus): Result<Unit> =
        setErrorReportStatusImpl(docId, status)

    suspend fun deleteErrorReport(docId: String): Result<Unit> =
        deleteErrorReportImpl(docId)

    suspend fun clearResolvedErrorReports(): Result<Int> =
        clearResolvedErrorReportsImpl()
}
