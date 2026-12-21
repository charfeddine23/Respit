package com.example.cloud

import androidx.annotation.Keep
import com.example.data.LeaveRecord
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

enum class CloudSyncPhase {
    LOCAL_ONLY_GUEST,
    IDLE,
    SYNCING,
    SYNCED,
    OFFLINE_PENDING,
    ERROR
}

data class CloudSyncStatusSnapshot(
    val phase: CloudSyncPhase = CloudSyncPhase.LOCAL_ONLY_GUEST,
    val lastSyncTimeMillis: Long = 0L,
    val syncedPersonnelCount: Int = 0,
    val syncedLeavesCount: Int = 0,
    val syncedPermanenceCount: Int = 0,
    val signedInEmail: String? = null,
    val isReadOnly: Boolean = false,
    val errorMessage: String? = null
)

data class SyncedAppSettings(
    val dutyThresholdDays: Int,
    val themeMode: String,
    val selectedThemeEngineId: String,
    val lastCustomThemeEngineId: String,
    val language: String,
    val isDynamicAnimationsEnabled: Boolean,
    val isLivingLuxuryMode: Boolean,
    val isBiometricEnabled: Boolean,
    val isNoScreenshotEnabled: Boolean,
    val isFitToScreenEnabled: Boolean,
    val isDriveSyncEnabled: Boolean,
    val lastDriveBackupTime: Long,
    val selectedAnalyticsYear: Int,
    val pinnedNotificationIds: List<String>,
    val dismissedNotificationIds: List<String>,
    val recentSearches: List<String>,
    val permanenceCustomOrderIds: List<Long>,
    val userNotificationHour: Int = 20,
    val userNotificationMinute: Int = 0,
    val personnelViewMode: String = com.example.data.PersonnelViewMode.GRID.code,
    val liquidGlassOpticsJson: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Keep
@IgnoreExtraProperties
data class UserAccessLogEntry(
    val docId: String = "",
    val personnelId: Long = 0L,
    val personnelName: String = "",
    val personnelNameLatin: String = "",
    val rank: String = "",
    val eventType: String = "APP_LOGIN",
    val email: String = "",
    val deviceInfo: String = "",
    val timestampMillis: Long = 0L
)

enum class WorkspaceMemberStatus(val code: String) {
    PENDING("PENDING"),
    APPROVED("APPROVED"),
    REVOKED("REVOKED");

    companion object {
        fun fromCode(raw: String?): WorkspaceMemberStatus =
            entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

enum class ActivationKeyJoinError {
    INVALID_FORMAT,
    NOT_FOUND,
    PAUSED,
    EXPIRED,
    MAX_MEMBERS_REACHED,
    REVOKED,
    NETWORK_ERROR,
    UNKNOWN
}

data class WorkspaceActivationConfig(
    val keyCode: String = "",
    val adminUid: String = "",
    val adminEmail: String = "",
    val workspaceTitle: String = "",
    val paused: Boolean = false,
    val requireApproval: Boolean = false,
    val expiresAtMillis: Long = 0L,
    val maxMembers: Int = 0,
    val activeMembersCount: Int = 0,
    val keyEpoch: Int = 1,
    val minValidEpoch: Int = 1
) {
    fun isExpired(nowMillis: Long = System.currentTimeMillis()): Boolean =
        expiresAtMillis > 0L && expiresAtMillis <= nowMillis
}

data class WorkspaceMember(
    val memberUid: String = "",
    val email: String = "",
    val displayName: String = "",
    val deviceInfo: String = "",
    val status: WorkspaceMemberStatus = WorkspaceMemberStatus.PENDING,
    val boundPersonnelId: Long = 0L,
    val joinedKeyCode: String = "",
    val joinedKeyEpoch: Int = 1,
    val joinedAtMillis: Long = 0L,
    val lastActiveAtMillis: Long = 0L
)

data class UserWorkspaceBinding(
    val userId: String = "",
    val adminUid: String = "",
    val keyCode: String = "",
    val joinedKeyEpoch: Int = 1,
    val updatedAtMillis: Long = 0L
)

data class ClaimedPersonnelEntry(
    val personnelId: Long = 0L,
    val claimedByUid: String = "",
    val updatedAtMillis: Long = 0L
)

class PersonnelAlreadyClaimedException(val personnelId: Long) :
    IllegalStateException("Personnel #$personnelId is already bound to another account")

enum class ErrorReportSeverity(val code: String) {
    FATAL("FATAL"),
    ERROR("ERROR"),
    WARNING("WARNING");

    companion object {
        fun fromCode(raw: String?): ErrorReportSeverity =
            entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: ERROR
    }
}

enum class ErrorReportStatus(val code: String) {
    OPEN("OPEN"),
    RESOLVED("RESOLVED");

    companion object {
        fun fromCode(raw: String?): ErrorReportStatus =
            entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: OPEN
    }
}

data class ErrorReportEntry(
    val docId: String = "",
    val fingerprint: String = "",
    val severity: ErrorReportSeverity = ErrorReportSeverity.ERROR,
    val errorType: String = "",
    val message: String = "",
    val stackTrace: String = "",
    val screen: String = "",
    val operation: String = "",
    val appVersion: String = "",
    val deviceModel: String = "",
    val androidVersion: String = "",
    val userRole: String = "UNSELECTED",
    val reporterUid: String = "",
    val occurrenceCount: Int = 1,
    val status: ErrorReportStatus = ErrorReportStatus.OPEN,
    val timestampMillis: Long = 0L
)

sealed class ActivationJoinResult {
    data class Approved(
        val config: WorkspaceActivationConfig,
        val member: WorkspaceMember
    ) : ActivationJoinResult()

    data class PendingApproval(
        val config: WorkspaceActivationConfig,
        val member: WorkspaceMember
    ) : ActivationJoinResult()

    data class Failed(
        val error: ActivationKeyJoinError,
        val details: String? = null
    ) : ActivationJoinResult()
}

object WorkspaceActivationCodec {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val KEY_REGEX = Regex("^[A-Z0-9]{4}-[A-Z0-9]{4}$")
    private val URI_KEY_PARAM_REGEX = Regex("(?:[?&]key=)([A-Za-z0-9-]+)", RegexOption.IGNORE_CASE)
    private val random = java.security.SecureRandom()

    fun generateRandomKey(): String {
        val left = CharArray(4) { ALPHABET[random.nextInt(ALPHABET.length)] }.concatToString()
        val right = CharArray(4) { ALPHABET[random.nextInt(ALPHABET.length)] }.concatToString()
        return "$left-$right"
    }

    fun normalizeActivationKey(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        val uriCandidate = URI_KEY_PARAM_REGEX.find(trimmed)?.groupValues?.getOrNull(1) ?: trimmed
        val cleanAlphaNum = uriCandidate.uppercase(java.util.Locale.ROOT)
            .filter { it in 'A'..'Z' || it in '0'..'9' }
        if (cleanAlphaNum.length != 8) return null
        val formatted = "${cleanAlphaNum.substring(0, 4)}-${cleanAlphaNum.substring(4, 8)}"
        return formatted.takeIf { KEY_REGEX.matches(it) }
    }

    fun isValidKeyFormat(key: String): Boolean = KEY_REGEX.matches(key)

    fun toQrUri(keyCode: String): String {
        val normalized = normalizeActivationKey(keyCode) ?: keyCode.trim().uppercase(java.util.Locale.ROOT)
        return "respite://activate?key=$normalized"
    }
}

enum class AdminAccountStatus(val code: String) {
    PENDING("PENDING"),
    APPROVED("APPROVED"),
    ACTIVE("ACTIVE"),
    PAUSED("PAUSED"),
    REVOKED("REVOKED");

    companion object {
        fun fromCode(raw: String?): AdminAccountStatus =
            entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

enum class AdminActivationError {
    INVALID_FORMAT,
    NOT_FOUND,
    EMAIL_MISMATCH,
    PAUSED,
    REVOKED,
    ALREADY_CLAIMED,
    NETWORK_ERROR,
    UNKNOWN
}

data class AdminAccessRequest(
    val applicantUid: String = "",
    val email: String = "",
    val displayName: String = "",
    val workspaceTitle: String = "",
    val deviceInfo: String = "",
    val status: AdminAccountStatus = AdminAccountStatus.PENDING,
    val assignedCode: String = "",
    val requestedAtMillis: Long = 0L,
    val reviewedAtMillis: Long = 0L
)

data class AdminActivationCodeEntry(
    val code: String = "",
    val targetEmail: String = "",
    val assignedAdminUid: String = "",
    val workspaceTitle: String = "",
    val paused: Boolean = false,
    val revoked: Boolean = false,
    val claimedAtMillis: Long = 0L,
    val createdByEmail: String = ""
)

data class ApprovedAdminRecord(
    val adminUid: String = "",
    val email: String = "",
    val displayName: String = "",
    val workspaceTitle: String = "",
    val activationCode: String = "",
    val status: AdminAccountStatus = AdminAccountStatus.ACTIVE,
    val approvedAtMillis: Long = 0L,
    val lastActiveAtMillis: Long = 0L
)

sealed class AdminAccessResolution {
    data class AuthorizedSuperAdmin(val email: String) : AdminAccessResolution()
    data class AuthorizedSubAdmin(val record: ApprovedAdminRecord) : AdminAccessResolution()
    data class NeedsActivationOrRequest(
        val existingRequest: AdminAccessRequest? = null,
        val suggestedCode: String? = null
    ) : AdminAccessResolution()
    data class BlockedStatus(
        val status: AdminAccountStatus,
        val errorKey: String
    ) : AdminAccessResolution()
    data class Failed(
        val error: AdminActivationError,
        val details: String? = null
    ) : AdminAccessResolution()
}

sealed class AdminCodeRedeemResult {
    data class Activated(val record: ApprovedAdminRecord) : AdminCodeRedeemResult()
    data class Failed(
        val error: AdminActivationError,
        val details: String? = null
    ) : AdminCodeRedeemResult()
}

object AdminActivationCodec {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val CODE_REGEX = Regex("^[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}-[A-Z0-9]{4}$")
    private val URI_PARAM_REGEX = Regex("(?:[?&](?:code|key)=)([A-Za-z0-9-]+)", RegexOption.IGNORE_CASE)
    private val random = java.security.SecureRandom()

    fun generateRandomCode(): String {
        val groups = Array(4) {
            CharArray(4) { ALPHABET[random.nextInt(ALPHABET.length)] }.concatToString()
        }
        return groups.joinToString("-")
    }

    fun normalizeActivationCode(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        val candidate = URI_PARAM_REGEX.find(trimmed)?.groupValues?.getOrNull(1) ?: trimmed
        val cleanAlphaNum = candidate.uppercase(java.util.Locale.ROOT)
            .filter { it in 'A'..'Z' || it in '0'..'9' }
        if (cleanAlphaNum.length != 16) return null
        val formatted = buildString {
            append(cleanAlphaNum.substring(0, 4)).append('-')
            append(cleanAlphaNum.substring(4, 8)).append('-')
            append(cleanAlphaNum.substring(8, 12)).append('-')
            append(cleanAlphaNum.substring(12, 16))
        }
        return formatted.takeIf { CODE_REGEX.matches(it) }
    }

    fun isValidCodeFormat(code: String): Boolean = CODE_REGEX.matches(code)

    fun toQrUri(code: String): String {
        val normalized = normalizeActivationCode(code) ?: code.trim().uppercase(java.util.Locale.ROOT)
        return "respite://admin-activate?code=$normalized"
    }
}

object FirestoreSyncMapper {

    fun personnelDocId(personnel: Personnel): String = personnel.id.toString()

    fun leaveDocId(leave: LeaveRecord): String = leave.id.toString()

    fun permanenceDocId(assignment: PermanenceAssignment): String =
        "${assignment.yearMonth}_${assignment.dayOfMonth}"

    fun personnelSignature(p: Personnel): String = buildString {
        append(p.id).append('|')
        append(p.fullName).append('|')
        append(p.fullNameLatin).append('|')
        append(p.rank).append('|')
        append(p.registrationNumber).append('|')
        append(p.startDateMillis).append('|')
        append(p.returnDateMillis).append('|')
        append(p.isReturnedToDuty).append('|')
        append(p.leaveType).append('|')
        append(p.wilaya).append('|')
        append(p.notes).append('|')
        append(p.addedAtMillis).append('|')
        append(p.isPinned).append('|')
        append(p.pinnedAtMillis).append('|')
        append(p.isDeleted).append('|')
        append(p.deletedAtMillis)
    }

    fun leaveSignature(l: LeaveRecord): String = buildString {
        append(l.id).append('|')
        append(l.personnelId).append('|')
        append(l.personnelName).append('|')
        append(l.personnelNameLatin).append('|')
        append(l.rank).append('|')
        append(l.registrationNumber).append('|')
        append(l.leaveType).append('|')
        append(l.startDateMillis).append('|')
        append(l.returnDateMillis).append('|')
        append(l.durationDays).append('|')
        append(l.statusText).append('|')
        append(l.destinationWilaya).append('|')
        append(l.notes).append('|')
        append(l.createdAtMillis)
    }

    fun permanenceSignature(pa: PermanenceAssignment): String = buildString {
        append(pa.yearMonth).append('_').append(pa.dayOfMonth).append('|')
        append(pa.dateMillis).append('|')
        append(pa.dayOfWeek).append('|')
        append(pa.isWeekendDay).append('|')
        append(pa.weekendGroupId).append('|')
        append(pa.personnelId).append('|')
        append(pa.isLocked)
    }

    fun settingsSignature(s: SyncedAppSettings): String = buildString {
        append(s.dutyThresholdDays).append('|')
        append(s.themeMode).append('|')
        append(s.selectedThemeEngineId).append('|')
        append(s.lastCustomThemeEngineId).append('|')
        append(s.language).append('|')
        append(s.isDynamicAnimationsEnabled).append('|')
        append(s.isLivingLuxuryMode).append('|')
        append(s.isBiometricEnabled).append('|')
        append(s.isNoScreenshotEnabled).append('|')
        append(s.isFitToScreenEnabled).append('|')
        append(s.isDriveSyncEnabled).append('|')
        append(s.selectedAnalyticsYear).append('|')
        append(s.pinnedNotificationIds.joinToString(",")).append('|')
        append(s.dismissedNotificationIds.joinToString(",")).append('|')
        append(s.recentSearches.joinToString(",")).append('|')
        append(s.permanenceCustomOrderIds.joinToString(",")).append('|')
        append(s.userNotificationHour).append(':').append(s.userNotificationMinute).append('|')
        append(s.personnelViewMode).append('|')
        append(s.liquidGlassOpticsJson)
    }

    fun personnelToMap(
        p: Personnel,
        updatedAtMillis: Long,
        includeCreatedAt: Boolean,
        allowedMemberUids: List<String>? = null
    ): Map<String, Any> {
        val safeLatin = p.fullNameLatin.take(200)
        val safeArabic = p.fullName.take(200).ifBlank { if (safeLatin.isBlank()) "غير محدد" else "" }
        val safeRank = p.rank.ifBlank { "جندي - Djoundi / Soldat" }.take(120)
        val safeReg = p.registrationNumber.ifBlank { "DZ-${p.id}" }.take(80)

        val map = linkedMapOf<String, Any>(
            "roomId" to p.id.coerceAtLeast(1L),
            "fullName" to safeArabic,
            "fullNameLatin" to safeLatin,
            "rank" to safeRank,
            "registrationNumber" to safeReg,
            "startDateMillis" to p.startDateMillis.coerceAtLeast(0L),
            "returnDateMillis" to p.returnDateMillis.coerceAtLeast(0L),
            "isReturnedToDuty" to p.isReturnedToDuty,
            "leaveType" to p.leaveType.take(100),
            "wilaya" to p.wilaya.take(120),
            "notes" to p.notes.take(2000),
            "addedAtMillis" to p.addedAtMillis.coerceAtLeast(0L),
            "isPinned" to p.isPinned,
            "pinnedAtMillis" to p.pinnedAtMillis.coerceAtLeast(0L),
            "isDeleted" to p.isDeleted,
            "deletedAtMillis" to p.deletedAtMillis.coerceAtLeast(0L),
            "updatedAtMillis" to updatedAtMillis.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (allowedMemberUids != null) {
            map["allowedMemberUids"] = allowedMemberUids.distinct().take(100)
        }
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    fun personnelFromSnapshot(doc: DocumentSnapshot): Pair<Personnel, Long>? {
        val roomId = doc.getLong("roomId") ?: doc.id.toLongOrNull() ?: return null
        if (roomId <= 0L) return null
        val fullName = doc.getString("fullName") ?: ""
        val fullNameLatin = doc.getString("fullNameLatin") ?: ""
        if (fullName.isBlank() && fullNameLatin.isBlank()) return null

        val personnel = Personnel(
            id = roomId,
            fullName = fullName,
            fullNameLatin = fullNameLatin,
            rank = doc.getString("rank")?.ifBlank { "جندي - Djoundi / Soldat" } ?: "جندي - Djoundi / Soldat",
            registrationNumber = doc.getString("registrationNumber")?.ifBlank { "DZ-$roomId" } ?: "DZ-$roomId",
            startDateMillis = doc.getLong("startDateMillis") ?: 0L,
            returnDateMillis = doc.getLong("returnDateMillis") ?: 0L,
            isReturnedToDuty = doc.getBoolean("isReturnedToDuty") ?: false,
            leaveType = doc.getString("leaveType") ?: "عطلة سنوية",
            wilaya = doc.getString("wilaya") ?: "16 - الجزائر - Alger",
            notes = doc.getString("notes") ?: "",
            addedAtMillis = doc.getLong("addedAtMillis") ?: 0L,
            isPinned = doc.getBoolean("isPinned") ?: false,
            pinnedAtMillis = doc.getLong("pinnedAtMillis") ?: 0L,
            isDeleted = doc.getBoolean("isDeleted") ?: false,
            deletedAtMillis = doc.getLong("deletedAtMillis") ?: 0L
        )
        val updatedAtMillis = doc.getLong("updatedAtMillis") ?: 0L
        return personnel to updatedAtMillis
    }

    fun leaveToMap(
        leave: LeaveRecord,
        updatedAtMillis: Long,
        includeCreatedAt: Boolean,
        allowedMemberUids: List<String>? = null
    ): Map<String, Any> {
        val safeLatin = leave.personnelNameLatin.take(200)
        val safeName = leave.personnelName.ifBlank { safeLatin }.ifBlank { "غير محدد" }.take(200)
        val safeRank = leave.rank.ifBlank { "جندي - Djoundi / Soldat" }.take(120)
        val safeReg = leave.registrationNumber.ifBlank { "DZ-${leave.personnelId}" }.take(80)
        val safeType = leave.leaveType.ifBlank { "عطلة سنوية" }.take(100)

        val map = linkedMapOf<String, Any>(
            "roomId" to leave.id.coerceAtLeast(1L),
            "personnelId" to leave.personnelId.coerceAtLeast(0L),
            "personnelName" to safeName,
            "personnelNameLatin" to safeLatin,
            "rank" to safeRank,
            "registrationNumber" to safeReg,
            "leaveType" to safeType,
            "startDateMillis" to leave.startDateMillis.coerceAtLeast(0L),
            "returnDateMillis" to leave.returnDateMillis.coerceAtLeast(0L),
            "durationDays" to leave.durationDays.coerceAtLeast(0L),
            "statusText" to leave.statusText.take(120),
            "destinationWilaya" to leave.destinationWilaya.take(120),
            "notes" to leave.notes.take(2000),
            "createdAtMillis" to leave.createdAtMillis.coerceAtLeast(0L),
            "updatedAtMillis" to updatedAtMillis.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (allowedMemberUids != null) {
            map["allowedMemberUids"] = allowedMemberUids.distinct().take(100)
        }
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    fun leaveFromSnapshot(doc: DocumentSnapshot): Pair<LeaveRecord, Long>? {
        val roomId = doc.getLong("roomId") ?: doc.id.toLongOrNull() ?: return null
        if (roomId <= 0L) return null
        val leave = LeaveRecord(
            id = roomId,
            personnelId = doc.getLong("personnelId") ?: 0L,
            personnelName = doc.getString("personnelName") ?: "غير محدد",
            personnelNameLatin = doc.getString("personnelNameLatin") ?: "",
            rank = doc.getString("rank") ?: "جندي - Djoundi / Soldat",
            registrationNumber = doc.getString("registrationNumber") ?: "DZ-000000",
            leaveType = doc.getString("leaveType") ?: "عطلة سنوية",
            startDateMillis = doc.getLong("startDateMillis") ?: 0L,
            returnDateMillis = doc.getLong("returnDateMillis") ?: 0L,
            durationDays = doc.getLong("durationDays") ?: 1L,
            statusText = doc.getString("statusText") ?: "جارية",
            destinationWilaya = doc.getString("destinationWilaya") ?: "",
            notes = doc.getString("notes") ?: "",
            createdAtMillis = doc.getLong("createdAtMillis") ?: System.currentTimeMillis()
        )
        val updatedAtMillis = doc.getLong("updatedAtMillis") ?: 0L
        return leave to updatedAtMillis
    }

    fun permanenceToMap(
        pa: PermanenceAssignment,
        updatedAtMillis: Long,
        includeCreatedAt: Boolean,
        allowedMemberUids: List<String>? = null
    ): Map<String, Any> {
        val map = linkedMapOf<String, Any>(
            "roomId" to pa.id.coerceAtLeast(0L),
            "yearMonth" to pa.yearMonth,
            "dayOfMonth" to pa.dayOfMonth.coerceIn(1, 31),
            "dateMillis" to pa.dateMillis.coerceAtLeast(0L),
            "dayOfWeek" to pa.dayOfWeek.coerceIn(1, 7),
            "isWeekendDay" to pa.isWeekendDay,
            "weekendGroupId" to pa.weekendGroupId.take(80),
            "personnelId" to pa.personnelId.coerceAtLeast(0L),
            "isLocked" to pa.isLocked,
            "updatedAtMillis" to updatedAtMillis.coerceAtLeast(pa.updatedAtMillis).coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (allowedMemberUids != null) {
            map["allowedMemberUids"] = allowedMemberUids.distinct().take(100)
        }
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    fun permanenceFromSnapshot(doc: DocumentSnapshot): PermanenceAssignment? {
        val yearMonth = doc.getString("yearMonth") ?: return null
        val dayOfMonth = (doc.getLong("dayOfMonth") ?: return null).toInt()
        if (dayOfMonth !in 1..31) return null
        return PermanenceAssignment(
            id = doc.getLong("roomId") ?: 0L,
            yearMonth = yearMonth,
            dayOfMonth = dayOfMonth,
            dateMillis = doc.getLong("dateMillis") ?: 0L,
            dayOfWeek = (doc.getLong("dayOfWeek") ?: 1L).toInt().coerceIn(1, 7),
            isWeekendDay = doc.getBoolean("isWeekendDay") ?: false,
            weekendGroupId = doc.getString("weekendGroupId") ?: "",
            personnelId = doc.getLong("personnelId") ?: 0L,
            isLocked = doc.getBoolean("isLocked") ?: false,
            updatedAtMillis = doc.getLong("updatedAtMillis") ?: 0L
        )
    }

    fun settingsToMap(
        s: SyncedAppSettings,
        updatedAtMillis: Long,
        includeCreatedAt: Boolean,
        allowedMemberUids: List<String>? = null
    ): Map<String, Any> {
        val safeThemeMode = if (s.themeMode in setOf("light", "dark", "auto")) s.themeMode else "light"
        val safeLang = if (s.language in setOf("ar", "fr", "en", "tzm")) s.language else "ar"
        val safeViewMode = if (s.personnelViewMode in setOf("grid", "detailed", "glass_executive", "compact", "timeline")) {
            s.personnelViewMode
        } else {
            com.example.data.PersonnelViewMode.GRID.code
        }
        val map = linkedMapOf<String, Any>(
            "dutyThresholdDays" to s.dutyThresholdDays.coerceIn(1, 365),
            "themeMode" to safeThemeMode,
            "selectedThemeEngineId" to s.selectedThemeEngineId.take(80),
            "lastCustomThemeEngineId" to s.lastCustomThemeEngineId.take(80),
            "language" to safeLang,
            "isDynamicAnimationsEnabled" to s.isDynamicAnimationsEnabled,
            "isLivingLuxuryMode" to s.isLivingLuxuryMode,
            "isBiometricEnabled" to s.isBiometricEnabled,
            "isNoScreenshotEnabled" to s.isNoScreenshotEnabled,
            "isFitToScreenEnabled" to s.isFitToScreenEnabled,
            "isDriveSyncEnabled" to s.isDriveSyncEnabled,
            "lastDriveBackupTime" to s.lastDriveBackupTime.coerceAtLeast(0L),
            "selectedAnalyticsYear" to s.selectedAnalyticsYear.coerceIn(2000, 2100),
            "pinnedNotificationIds" to s.pinnedNotificationIds.distinct().take(200),
            "dismissedNotificationIds" to s.dismissedNotificationIds.distinct().take(500),
            "recentSearches" to s.recentSearches.distinct().take(10),
            "permanenceCustomOrderIds" to s.permanenceCustomOrderIds.distinct().filter { it > 0L }.take(500),
            "userNotificationHour" to s.userNotificationHour.coerceIn(0, 23),
            "userNotificationMinute" to s.userNotificationMinute.coerceIn(0, 59),
            "personnelViewMode" to safeViewMode,
            "liquidGlassOpticsJson" to s.liquidGlassOpticsJson.take(1024),
            "updatedAtMillis" to updatedAtMillis.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (allowedMemberUids != null) {
            map["allowedMemberUids"] = allowedMemberUids.distinct().take(100)
        }
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    fun settingsFromSnapshot(doc: DocumentSnapshot): SyncedAppSettings? {
        if (!doc.exists()) return null
        val pinned = (doc.get("pinnedNotificationIds") as? List<*>)
            ?.mapNotNull { it as? String }
            ?.filter { it.isNotBlank() }
            ?: emptyList()
        val dismissed = (doc.get("dismissedNotificationIds") as? List<*>)
            ?.mapNotNull { it as? String }
            ?.filter { it.isNotBlank() }
            ?: emptyList()
        val recent = (doc.get("recentSearches") as? List<*>)
            ?.mapNotNull { it as? String }
            ?.filter { it.isNotBlank() }
            ?.take(5)
            ?: emptyList()
        val permOrder = (doc.get("permanenceCustomOrderIds") as? List<*>)
            ?.mapNotNull { (it as? Number)?.toLong() }
            ?.filter { it > 0L }
            ?.distinct()
            ?: emptyList()

        return SyncedAppSettings(
            dutyThresholdDays = (doc.getLong("dutyThresholdDays") ?: 45L).toInt().coerceIn(1, 365),
            themeMode = doc.getString("themeMode") ?: "light",
            selectedThemeEngineId = doc.getString("selectedThemeEngineId") ?: "",
            lastCustomThemeEngineId = doc.getString("lastCustomThemeEngineId") ?: "",
            language = doc.getString("language") ?: "ar",
            isDynamicAnimationsEnabled = doc.getBoolean("isDynamicAnimationsEnabled") ?: true,
            isLivingLuxuryMode = doc.getBoolean("isLivingLuxuryMode") ?: false,
            isBiometricEnabled = doc.getBoolean("isBiometricEnabled") ?: false,
            isNoScreenshotEnabled = doc.getBoolean("isNoScreenshotEnabled") ?: false,
            isFitToScreenEnabled = doc.getBoolean("isFitToScreenEnabled") ?: false,
            isDriveSyncEnabled = doc.getBoolean("isDriveSyncEnabled") ?: false,
            lastDriveBackupTime = doc.getLong("lastDriveBackupTime") ?: 0L,
            selectedAnalyticsYear = (doc.getLong("selectedAnalyticsYear") ?: 2026L).toInt().coerceIn(2000, 2100),
            pinnedNotificationIds = pinned,
            dismissedNotificationIds = dismissed,
            recentSearches = recent,
            permanenceCustomOrderIds = permOrder,
            userNotificationHour = (doc.getLong("userNotificationHour") ?: 20L).toInt().coerceIn(0, 23),
            userNotificationMinute = (doc.getLong("userNotificationMinute") ?: 0L).toInt().coerceIn(0, 59),
            personnelViewMode = com.example.data.PersonnelViewMode.fromCode(doc.getString("personnelViewMode")).code,
            liquidGlassOpticsJson = doc.getString("liquidGlassOpticsJson") ?: "",
            updatedAtMillis = doc.getLong("updatedAtMillis") ?: 0L
        )
    }

    fun userAccessLogToMap(entry: UserAccessLogEntry): Map<String, Any> {
        val allowedEvent = if (entry.eventType in setOf("APP_LOGIN", "PERSONA_SELECTED", "PERSONA_SWITCHED")) {
            entry.eventType
        } else {
            "APP_LOGIN"
        }
        return linkedMapOf(
            "personnelId" to entry.personnelId.coerceAtLeast(0L),
            "personnelName" to entry.personnelName.take(200),
            "personnelNameLatin" to entry.personnelNameLatin.take(200),
            "rank" to entry.rank.take(120),
            "eventType" to allowedEvent,
            "email" to entry.email.take(200),
            "deviceInfo" to entry.deviceInfo.take(160),
            "timestampMillis" to entry.timestampMillis.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun userAccessLogFromSnapshot(doc: DocumentSnapshot): UserAccessLogEntry? {
        if (!doc.exists()) return null
        return UserAccessLogEntry(
            docId = doc.id,
            personnelId = (doc.getLong("personnelId") ?: 0L).coerceAtLeast(0L),
            personnelName = doc.getString("personnelName") ?: "",
            personnelNameLatin = doc.getString("personnelNameLatin") ?: "",
            rank = doc.getString("rank") ?: "",
            eventType = doc.getString("eventType") ?: "APP_LOGIN",
            email = doc.getString("email") ?: "",
            deviceInfo = doc.getString("deviceInfo") ?: "",
            timestampMillis = (doc.getLong("timestampMillis") ?: 0L).coerceAtLeast(0L)
        )
    }

    fun activationKeyToMap(
        config: WorkspaceActivationConfig,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val safeEpoch = config.keyEpoch.coerceAtLeast(1)
        val safeMinEpoch = config.minValidEpoch.coerceIn(1, safeEpoch)
        val map = linkedMapOf<String, Any>(
            "keyCode" to config.keyCode,
            "adminUid" to config.adminUid.take(128),
            "adminEmail" to config.adminEmail.take(200),
            "workspaceTitle" to config.workspaceTitle.take(120),
            "paused" to config.paused,
            "requireApproval" to config.requireApproval,
            "expiresAtMillis" to config.expiresAtMillis.coerceAtLeast(0L),
            "maxMembers" to config.maxMembers.coerceIn(0, 500),
            "activeMembersCount" to config.activeMembersCount.coerceIn(0, 500),
            "keyEpoch" to safeEpoch,
            "minValidEpoch" to safeMinEpoch,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    fun workspaceActivationFromSnapshot(doc: DocumentSnapshot): WorkspaceActivationConfig? {
        if (!doc.exists()) return null
        val keyCode = doc.getString("keyCode")?.takeIf { WorkspaceActivationCodec.isValidKeyFormat(it) } ?: return null
        val adminUid = doc.getString("adminUid")?.takeIf { it.isNotBlank() } ?: return null
        val keyEpoch = (doc.getLong("keyEpoch") ?: 1L).toInt().coerceAtLeast(1)
        val minValidEpoch = (doc.getLong("minValidEpoch") ?: 1L).toInt().coerceIn(1, keyEpoch)
        return WorkspaceActivationConfig(
            keyCode = keyCode,
            adminUid = adminUid,
            adminEmail = doc.getString("adminEmail") ?: "",
            workspaceTitle = doc.getString("workspaceTitle") ?: "",
            paused = doc.getBoolean("paused") ?: false,
            requireApproval = doc.getBoolean("requireApproval") ?: false,
            expiresAtMillis = (doc.getLong("expiresAtMillis") ?: 0L).coerceAtLeast(0L),
            maxMembers = (doc.getLong("maxMembers") ?: 0L).toInt().coerceIn(0, 500),
            activeMembersCount = (doc.getLong("activeMembersCount") ?: 0L).toInt().coerceIn(0, 500),
            keyEpoch = keyEpoch,
            minValidEpoch = minValidEpoch
        )
    }

    fun workspaceMemberToMap(
        member: WorkspaceMember,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val map = linkedMapOf<String, Any>(
            "memberUid" to member.memberUid.take(128),
            "email" to member.email.take(200),
            "displayName" to member.displayName.take(160),
            "deviceInfo" to member.deviceInfo.take(160),
            "status" to member.status.code,
            "boundPersonnelId" to member.boundPersonnelId.coerceAtLeast(0L),
            "joinedKeyCode" to member.joinedKeyCode,
            "joinedKeyEpoch" to member.joinedKeyEpoch.coerceAtLeast(1),
            "joinedAtMillis" to member.joinedAtMillis.coerceAtLeast(0L),
            "lastActiveAtMillis" to member.lastActiveAtMillis.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    fun workspaceMemberFromSnapshot(doc: DocumentSnapshot): WorkspaceMember? {
        if (!doc.exists()) return null
        val memberUid = doc.getString("memberUid")?.takeIf { it.isNotBlank() } ?: doc.id
        val joinedKeyCode = doc.getString("joinedKeyCode") ?: return null
        return WorkspaceMember(
            memberUid = memberUid,
            email = doc.getString("email") ?: "",
            displayName = doc.getString("displayName") ?: "",
            deviceInfo = doc.getString("deviceInfo") ?: "",
            status = WorkspaceMemberStatus.fromCode(doc.getString("status")),
            boundPersonnelId = (doc.getLong("boundPersonnelId") ?: 0L).coerceAtLeast(0L),
            joinedKeyCode = joinedKeyCode,
            joinedKeyEpoch = (doc.getLong("joinedKeyEpoch") ?: 1L).toInt().coerceAtLeast(1),
            joinedAtMillis = (doc.getLong("joinedAtMillis") ?: 0L).coerceAtLeast(0L),
            lastActiveAtMillis = (doc.getLong("lastActiveAtMillis") ?: 0L).coerceAtLeast(0L)
        )
    }

    fun userBindingToMap(
        binding: UserWorkspaceBinding,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val map = linkedMapOf<String, Any>(
            "userId" to binding.userId.take(128),
            "adminUid" to binding.adminUid.take(128),
            "keyCode" to binding.keyCode,
            "joinedKeyEpoch" to binding.joinedKeyEpoch.coerceAtLeast(1),
            "updatedAtMillis" to binding.updatedAtMillis.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    fun userBindingFromSnapshot(doc: DocumentSnapshot): UserWorkspaceBinding? {
        if (!doc.exists()) return null
        val userId = doc.getString("userId")?.takeIf { it.isNotBlank() } ?: return null
        val adminUid = doc.getString("adminUid")?.takeIf { it.isNotBlank() } ?: return null
        val keyCode = doc.getString("keyCode")?.takeIf { WorkspaceActivationCodec.isValidKeyFormat(it) } ?: return null
        return UserWorkspaceBinding(
            userId = userId,
            adminUid = adminUid,
            keyCode = keyCode,
            joinedKeyEpoch = (doc.getLong("joinedKeyEpoch") ?: 1L).toInt().coerceAtLeast(1),
            updatedAtMillis = (doc.getLong("updatedAtMillis") ?: 0L).coerceAtLeast(0L)
        )
    }

    fun adminAccessRequestToMap(
        request: AdminAccessRequest,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val map = linkedMapOf<String, Any>(
            "applicantUid" to request.applicantUid.take(128),
            "email" to request.email.take(200),
            "displayName" to request.displayName.take(160),
            "workspaceTitle" to request.workspaceTitle.take(120),
            "deviceInfo" to request.deviceInfo.take(160),
            "status" to request.status.code,
            "assignedCode" to request.assignedCode,
            "requestedAtMillis" to request.requestedAtMillis.coerceAtLeast(0L),
            "reviewedAtMillis" to request.reviewedAtMillis.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    fun adminAccessRequestFromSnapshot(doc: DocumentSnapshot): AdminAccessRequest? {
        if (!doc.exists()) return null
        val applicantUid = doc.getString("applicantUid")?.takeIf { it.isNotBlank() } ?: doc.id
        val email = doc.getString("email")?.takeIf { it.isNotBlank() } ?: return null
        return AdminAccessRequest(
            applicantUid = applicantUid,
            email = email,
            displayName = doc.getString("displayName") ?: "",
            workspaceTitle = doc.getString("workspaceTitle") ?: "",
            deviceInfo = doc.getString("deviceInfo") ?: "",
            status = AdminAccountStatus.fromCode(doc.getString("status")),
            assignedCode = doc.getString("assignedCode") ?: "",
            requestedAtMillis = (doc.getLong("requestedAtMillis") ?: 0L).coerceAtLeast(0L),
            reviewedAtMillis = (doc.getLong("reviewedAtMillis") ?: 0L).coerceAtLeast(0L)
        )
    }

    fun adminActivationCodeToMap(
        entry: AdminActivationCodeEntry,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val map = linkedMapOf<String, Any>(
            "code" to entry.code,
            "targetEmail" to entry.targetEmail.take(200),
            "assignedAdminUid" to entry.assignedAdminUid.take(128),
            "workspaceTitle" to entry.workspaceTitle.take(120),
            "paused" to entry.paused,
            "revoked" to entry.revoked,
            "claimedAtMillis" to entry.claimedAtMillis.coerceAtLeast(0L),
            "createdByEmail" to entry.createdByEmail.take(200),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    fun adminActivationCodeFromSnapshot(doc: DocumentSnapshot): AdminActivationCodeEntry? {
        if (!doc.exists()) return null
        val code = doc.getString("code")?.takeIf { AdminActivationCodec.isValidCodeFormat(it) } ?: return null
        val targetEmail = doc.getString("targetEmail")?.takeIf { it.isNotBlank() } ?: return null
        return AdminActivationCodeEntry(
            code = code,
            targetEmail = targetEmail,
            assignedAdminUid = doc.getString("assignedAdminUid") ?: "",
            workspaceTitle = doc.getString("workspaceTitle") ?: "",
            paused = doc.getBoolean("paused") ?: false,
            revoked = doc.getBoolean("revoked") ?: false,
            claimedAtMillis = (doc.getLong("claimedAtMillis") ?: 0L).coerceAtLeast(0L),
            createdByEmail = doc.getString("createdByEmail") ?: ""
        )
    }

    fun approvedAdminToMap(
        record: ApprovedAdminRecord,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val map = linkedMapOf<String, Any>(
            "adminUid" to record.adminUid.take(128),
            "email" to record.email.take(200),
            "displayName" to record.displayName.take(160),
            "workspaceTitle" to record.workspaceTitle.take(120),
            "activationCode" to record.activationCode,
            "status" to record.status.code,
            "approvedAtMillis" to record.approvedAtMillis.coerceAtLeast(0L),
            "lastActiveAtMillis" to record.lastActiveAtMillis.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    fun approvedAdminFromSnapshot(doc: DocumentSnapshot): ApprovedAdminRecord? {
        if (!doc.exists()) return null
        val adminUid = doc.getString("adminUid")?.takeIf { it.isNotBlank() } ?: doc.id
        val email = doc.getString("email")?.takeIf { it.isNotBlank() } ?: return null
        val activationCode = doc.getString("activationCode")?.takeIf { AdminActivationCodec.isValidCodeFormat(it) } ?: return null
        return ApprovedAdminRecord(
            adminUid = adminUid,
            email = email,
            displayName = doc.getString("displayName") ?: "",
            workspaceTitle = doc.getString("workspaceTitle") ?: "",
            activationCode = activationCode,
            status = AdminAccountStatus.fromCode(doc.getString("status")),
            approvedAtMillis = (doc.getLong("approvedAtMillis") ?: 0L).coerceAtLeast(0L),
            lastActiveAtMillis = (doc.getLong("lastActiveAtMillis") ?: 0L).coerceAtLeast(0L)
        )
    }

    fun claimedPersonnelToMap(
        entry: ClaimedPersonnelEntry,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val map = linkedMapOf<String, Any>(
            "personnelId" to entry.personnelId.coerceAtLeast(1L),
            "claimedByUid" to entry.claimedByUid.trim().take(128),
            "updatedAtMillis" to entry.updatedAtMillis.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    fun claimedPersonnelFromSnapshot(doc: DocumentSnapshot): ClaimedPersonnelEntry? {
        if (!doc.exists()) return null
        val pid = doc.getLong("personnelId") ?: doc.id.toLongOrNull() ?: return null
        val uid = doc.getString("claimedByUid")?.trim()?.takeIf { it.isNotBlank() } ?: return null
        if (pid <= 0L) return null
        return ClaimedPersonnelEntry(
            personnelId = pid,
            claimedByUid = uid,
            updatedAtMillis = (doc.getLong("updatedAtMillis") ?: 0L).coerceAtLeast(0L)
        )
    }

    fun errorReportToMap(
        entry: ErrorReportEntry,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val safeRole = when (entry.userRole.uppercase(java.util.Locale.ROOT)) {
            "ADMINISTRATOR", "USER", "UNSELECTED" -> entry.userRole.uppercase(java.util.Locale.ROOT)
            else -> "UNSELECTED"
        }
        val map = linkedMapOf<String, Any>(
            "fingerprint" to entry.fingerprint.lowercase(java.util.Locale.ROOT).take(32),
            "severity" to entry.severity.code,
            "errorType" to entry.errorType.ifBlank { "Exception" }.take(120),
            "message" to entry.message.take(500),
            "stackTrace" to entry.stackTrace.take(3500),
            "screen" to entry.screen.take(100),
            "operation" to entry.operation.take(80),
            "appVersion" to entry.appVersion.take(40),
            "deviceModel" to entry.deviceModel.take(120),
            "androidVersion" to entry.androidVersion.take(40),
            "userRole" to safeRole,
            "reporterUid" to entry.reporterUid.take(128),
            "occurrenceCount" to entry.occurrenceCount.coerceIn(1, 10000),
            "status" to entry.status.code,
            "timestampMillis" to entry.timestampMillis.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    fun errorReportFromSnapshot(doc: DocumentSnapshot): ErrorReportEntry? {
        if (!doc.exists()) return null
        val fp = doc.getString("fingerprint")?.trim()?.lowercase(java.util.Locale.ROOT) ?: return null
        val errorType = doc.getString("errorType")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val reporterUid = doc.getString("reporterUid")?.trim() ?: ""
        return ErrorReportEntry(
            docId = doc.id,
            fingerprint = fp,
            severity = ErrorReportSeverity.fromCode(doc.getString("severity")),
            errorType = errorType,
            message = doc.getString("message") ?: "",
            stackTrace = doc.getString("stackTrace") ?: "",
            screen = doc.getString("screen") ?: "",
            operation = doc.getString("operation") ?: "",
            appVersion = doc.getString("appVersion") ?: "",
            deviceModel = doc.getString("deviceModel") ?: "",
            androidVersion = doc.getString("androidVersion") ?: "",
            userRole = doc.getString("userRole") ?: "UNSELECTED",
            reporterUid = reporterUid,
            occurrenceCount = (doc.getLong("occurrenceCount") ?: 1L).toInt().coerceIn(1, 10000),
            status = ErrorReportStatus.fromCode(doc.getString("status")),
            timestampMillis = (doc.getLong("timestampMillis") ?: 0L).coerceAtLeast(0L)
        )
    }
}
