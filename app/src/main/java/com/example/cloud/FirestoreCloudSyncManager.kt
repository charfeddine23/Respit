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
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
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
    private val onUserNotificationScheduleSynced: (suspend (Int, Int) -> Unit)? = null,
    private val onWorkspaceMembershipInvalidated: (suspend (revoked: Boolean) -> Unit)? = null,
    private val onBoundPersonnelFromCloudSynced: (suspend (personnelId: Long, isLocked: Boolean) -> Unit)? = null,
    private val onAdminAuthorizationInvalidated: (suspend (AdminAccountStatus) -> Unit)? = null
) {
    private val syncPrefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("cloud_sync_meta_prefs", Context.MODE_PRIVATE)

    private val syncMutex = Mutex()
    private val remoteApplyDepth = AtomicInteger(0)

    private inline fun <T> runCatchingSuspend(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Result.failure(e)
    }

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

    private val _workspaceConfig = MutableStateFlow<WorkspaceActivationConfig?>(null)
    val workspaceConfig: StateFlow<WorkspaceActivationConfig?> = _workspaceConfig.asStateFlow()

    private val _workspaceMembers = MutableStateFlow<List<WorkspaceMember>>(emptyList())
    val workspaceMembers: StateFlow<List<WorkspaceMember>> = _workspaceMembers.asStateFlow()

    private val _isWorkspaceMembersLoading = MutableStateFlow(false)
    val isWorkspaceMembersLoading: StateFlow<Boolean> = _isWorkspaceMembersLoading.asStateFlow()

    private val _adminAccessRequests = MutableStateFlow<List<AdminAccessRequest>>(emptyList())
    val adminAccessRequests: StateFlow<List<AdminAccessRequest>> = _adminAccessRequests.asStateFlow()

    private val _adminActivationCodes = MutableStateFlow<List<AdminActivationCodeEntry>>(emptyList())
    val adminActivationCodes: StateFlow<List<AdminActivationCodeEntry>> = _adminActivationCodes.asStateFlow()

    private val _approvedAdmins = MutableStateFlow<List<ApprovedAdminRecord>>(emptyList())
    val approvedAdmins: StateFlow<List<ApprovedAdminRecord>> = _approvedAdmins.asStateFlow()

    private val _isSuperAdminConsoleLoading = MutableStateFlow(false)
    val isSuperAdminConsoleLoading: StateFlow<Boolean> = _isSuperAdminConsoleLoading.asStateFlow()

    private val _errorReports = MutableStateFlow<List<ErrorReportEntry>>(emptyList())
    val errorReports: StateFlow<List<ErrorReportEntry>> = _errorReports.asStateFlow()

    private val _claimedPersonnelOwners = MutableStateFlow<Map<Long, String>>(emptyMap())
    val claimedPersonnelOwners: StateFlow<Map<Long, String>> = _claimedPersonnelOwners.asStateFlow()

    private val _claimedByOtherPersonnelIds = MutableStateFlow<Set<Long>>(emptySet())
    val claimedByOtherPersonnelIds: StateFlow<Set<Long>> = _claimedByOtherPersonnelIds.asStateFlow()

    private val _lastFetchedRemotePersonnelCount = MutableStateFlow(0)
    val lastFetchedRemotePersonnelCount: StateFlow<Int> = _lastFetchedRemotePersonnelCount.asStateFlow()

    private val settingsDirtyTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 32)
    private val dataDirtyTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 32)
    private val flushDirtyTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 32)

    private var activeSessionJob: Job? = null
    private var activeUid: String? = null
    @Volatile private var activeHostUid: String? = null
    @Volatile private var activeAuthUid: String? = null
    @Volatile private var activeAllowedMemberUids: List<String> = emptyList()
    private var activeIsReadOnly: Boolean = false
    private var activeEmail: String? = null
    private var lastSessionStartMillis: Long = 0L
    @Volatile private var pendingLocalPersonaBindMillis: Long = 0L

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
        const val SUPER_ADMIN_EMAIL = "charfeddine23aa@gmail.com"
        private const val KEY_INITIAL_MERGE_UID = "pref_cloud_initial_merge_uid"
        private const val KEY_LAST_SYNC_TIME = "pref_cloud_last_sync_time"
        private const val KEY_DIRTY_LOCAL_EDITS = "pref_cloud_dirty_local_edits"
        private const val KEY_DIRTY_PERMANENCE_EDITS = "pref_cloud_dirty_permanence_edits"
        private const val KEY_LAST_APPLIED_SETTINGS_TS = "pref_cloud_last_applied_settings_ts"
        private const val KEY_PENDING_DELETED_LEAVE_IDS = "pref_cloud_pending_deleted_leave_ids"
        private const val KEY_PENDING_DELETED_PERSONNEL_IDS = "pref_cloud_pending_deleted_personnel_ids"
        private const val KEY_PENDING_DELETED_PERMANENCE_KEYS = "pref_cloud_pending_deleted_permanence_keys"

        fun isSuperAdminEmail(email: String?): Boolean =
            email?.trim()?.equals(SUPER_ADMIN_EMAIL, ignoreCase = true) == true
    }

    private var hasDirtyLocalEdits: Boolean
        get() = syncPrefs.getBoolean(KEY_DIRTY_LOCAL_EDITS, false)
        set(value) = syncPrefs.edit { putBoolean(KEY_DIRTY_LOCAL_EDITS, value) }

    private var hasDirtyPermanenceEdits: Boolean
        get() = syncPrefs.getBoolean(KEY_DIRTY_PERMANENCE_EDITS, false)
        set(value) = syncPrefs.edit { putBoolean(KEY_DIRTY_PERMANENCE_EDITS, value) }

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

    private fun getPendingDeletedPersonnelIds(): Set<Long> =
        syncPrefs.getStringSet(KEY_PENDING_DELETED_PERSONNEL_IDS, emptySet())
            ?.mapNotNull { it.toLongOrNull() }
            ?.filter { it > 0L }
            ?.toSet()
            ?: emptySet()

    private fun addPendingDeletedPersonnelIds(personnelIds: Collection<Long>) {
        val valid = personnelIds.filter { it > 0L }
        if (valid.isEmpty()) return
        val updated = (syncPrefs.getStringSet(KEY_PENDING_DELETED_PERSONNEL_IDS, emptySet()) ?: emptySet())
            .toMutableSet()
        valid.forEach { updated.add(it.toString()) }
        syncPrefs.edit { putStringSet(KEY_PENDING_DELETED_PERSONNEL_IDS, updated) }
    }

    private fun removePendingDeletedPersonnelIds(personnelIds: Collection<Long>) {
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

    private fun getPendingDeletedPermanenceKeys(): Set<String> =
        syncPrefs.getStringSet(KEY_PENDING_DELETED_PERMANENCE_KEYS, emptySet())
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: emptySet()

    private fun addPendingDeletedPermanenceKeys(keys: Collection<String>) {
        val valid = keys.filter { it.isNotBlank() }
        if (valid.isEmpty()) return
        val updated = (syncPrefs.getStringSet(KEY_PENDING_DELETED_PERMANENCE_KEYS, emptySet()) ?: emptySet())
            .toMutableSet()
        updated.addAll(valid)
        syncPrefs.edit { putStringSet(KEY_PENDING_DELETED_PERMANENCE_KEYS, updated) }
    }

    private fun removePendingDeletedPermanenceKeys(keys: Collection<String>) {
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

    private suspend fun reconcileWithCloud(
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

    private fun stripPinForCloud(p: Personnel): Personnel =
        if (!p.isPinned && p.pinnedAtMillis == 0L) p else p.copy(isPinned = false, pinnedAtMillis = 0L)

    suspend fun fetchCloudPersonnelForSelection(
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

    private suspend fun observeClaimedPersonnel(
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

    private suspend fun pushPersonnelDoc(db: FirebaseFirestore, uid: String, personnel: Personnel) {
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

    private suspend fun deletePersonnelDoc(db: FirebaseFirestore, uid: String, docId: String): Boolean {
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

    private suspend fun pushLeaveDoc(db: FirebaseFirestore, uid: String, leave: LeaveRecord) {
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

    private suspend fun deletePermanenceDoc(db: FirebaseFirestore, uid: String, docId: String): Boolean {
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

    private suspend fun pushSettingsDoc(db: FirebaseFirestore, uid: String, settings: SyncedAppSettings) {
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
                Log.w(TAG, "Pre-write fetch failed for $path", fetchErr)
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

    private suspend fun observeRemotePersonnel(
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

    private suspend fun observeRemoteLeaves(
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

    private suspend fun observeRemotePermanence(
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

    private suspend fun applyRemotePersonnelOnly(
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

    // -------------------------------------------------------------------------
    // Per-Admin Workspace Activation Keys & Member Lifecycle Management
    // -------------------------------------------------------------------------

    data class UserWorkspaceResolution(
        val binding: UserWorkspaceBinding,
        val config: WorkspaceActivationConfig?,
        val member: WorkspaceMember?
    )

    suspend fun ensureAdminWorkspaceReady(): Result<WorkspaceActivationConfig> {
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

    private suspend fun ensureAdminWorkspaceInitialized(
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

    private suspend fun observeAdminWorkspaceAndMembers(db: FirebaseFirestore, adminUid: String) {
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

    private suspend fun recomputeAndPropagateApprovedMembers(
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

    private suspend fun syncClaimedPersonnelWithMembers(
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

    private suspend fun syncAllowedMemberUidsAcrossAdminDocs(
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

    suspend fun updateWorkspaceActivationSettings(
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

    suspend fun rotateActivationKey(revokeExistingSessions: Boolean): Result<WorkspaceActivationConfig> {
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

    suspend fun approveWorkspaceMember(memberUid: String): Result<Unit> {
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

    suspend fun revokeWorkspaceMember(memberUid: String): Result<Unit> {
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

    suspend fun removeWorkspaceMember(memberUid: String): Result<Unit> {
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

    suspend fun assignMemberPersonnel(memberUid: String, personnelId: Long): Result<Unit> {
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

    private suspend fun observeUserMembershipAndWorkspace(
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

    suspend fun resolveExistingUserWorkspaceStatus(memberUid: String): UserWorkspaceResolution? {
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
            UserWorkspaceResolution(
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

    suspend fun joinWorkspaceByKey(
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

    suspend fun bindUserPersonaOnce(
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

    suspend fun leaveWorkspaceAsUser(memberUid: String): Result<Unit> {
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

    // -------------------------------------------------------------------------
    // Super Admin & Sub-Admin Activation System
    // -------------------------------------------------------------------------

    private suspend fun observeSubAdminAuthorization(db: FirebaseFirestore, adminUid: String) {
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

    private suspend fun observeSuperAdminConsole(db: FirebaseFirestore) {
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

    suspend fun resolveAdminAccessAfterGoogleSignIn(): AdminAccessResolution {
        val authUser = runCatching { Firebase.auth.currentUser }.getOrNull()
            ?: return AdminAccessResolution.Failed(AdminActivationError.UNKNOWN, "Not signed in")
        val authEmail = authUser.email?.trim().orEmpty()
        if (authEmail.isBlank() || !authUser.isEmailVerified) {
            return AdminAccessResolution.Failed(AdminActivationError.EMAIL_MISMATCH, "Verified email required")
        }
        if (isSuperAdminEmail(authEmail)) {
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

    suspend fun submitAdminAccessRequest(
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

    suspend fun redeemAdminActivationCode(rawCode: String): AdminCodeRedeemResult {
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

    private suspend fun generateUniqueAdminActivationCode(db: FirebaseFirestore): String {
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

    suspend fun approveAdminRequest(applicantUid: String): Result<AdminActivationCodeEntry> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        val superUser = runCatching { Firebase.auth.currentUser }.getOrNull()
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val superEmail = superUser.email?.trim().orEmpty()
        if (!isSuperAdminEmail(superEmail)) {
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

    suspend fun issueManualAdminActivationCode(
        targetEmail: String,
        workspaceTitle: String
    ): Result<AdminActivationCodeEntry> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        val superUser = runCatching { Firebase.auth.currentUser }.getOrNull()
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val superEmail = superUser.email?.trim().orEmpty()
        if (!isSuperAdminEmail(superEmail)) {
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

    suspend fun revokeOrDeleteAdminRequest(
        applicantUid: String,
        deleteEntirely: Boolean
    ): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        val superEmail = runCatching { Firebase.auth.currentUser?.email }.getOrNull()
        if (!isSuperAdminEmail(superEmail)) {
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

    suspend fun setSubAdminAccessStatus(
        adminUid: String,
        activationCode: String,
        targetStatus: AdminAccountStatus
    ): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        val superEmail = runCatching { Firebase.auth.currentUser?.email }.getOrNull()
        if (!isSuperAdminEmail(superEmail)) {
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

    suspend fun rotateSubAdminActivationCode(
        adminUid: String,
        oldCode: String,
        targetEmail: String,
        workspaceTitle: String
    ): Result<AdminActivationCodeEntry> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firestore unavailable"))
        val superEmail = runCatching { Firebase.auth.currentUser?.email }.getOrNull().orEmpty()
        if (!isSuperAdminEmail(superEmail)) {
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

    suspend fun setErrorReportStatus(docId: String, status: ErrorReportStatus): Result<Unit> {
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

    suspend fun deleteErrorReport(docId: String): Result<Unit> {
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

    suspend fun clearResolvedErrorReports(): Result<Int> {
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
}
