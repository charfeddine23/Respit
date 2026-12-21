package com.example.cloud

import androidx.annotation.Keep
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
