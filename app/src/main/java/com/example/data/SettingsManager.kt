package com.example.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.auth.SavedCredentialVault

enum class AppThemeMode(val code: String, val titleAr: String) {
    LIGHT("light", "الوضع النهاري (افتراضي)"),
    DARK("dark", "الوضع الليلي"),
    AUTO("auto", "تلقائي (حسب النظام)");

    companion object {
        fun fromCode(code: String): AppThemeMode {
            return entries.find { it.code == code } ?: LIGHT
        }
    }
}

enum class SettingsProfile {
    ADMIN,
    USER
}

enum class PersonnelViewMode(val code: String) {
    GRID("grid"),
    DETAILED_CARDS("detailed"),
    GLASS_EXECUTIVE("glass_executive"),
    COMPACT_LIST("compact"),
    TIMELINE_ROSTER("timeline");

    companion object {
        fun fromCode(code: String?): PersonnelViewMode {
            return entries.find { it.code == code } ?: GRID
        }
    }
}

data class LiquidGlassOpticsConfig(
    val isFullAppGlassEnabled: Boolean = false,
    val cornerRadiusDp: Float = 36f,
    val blurIntensity: Float = 8f,
    val refraction: Float = 1.0f,
    val specularRim: Float = 0.67f,
    val tintScrim: Float = 0f,
    val accentGlow: Float = 0f,
    val edgeFalloff: Float = 0.40f,
    val lensZoom: Float = 0.90f,
    val refractionCurve: Float = 4.0f,
    val dispersion: Float = 0.09f
) {
    fun clamped(): LiquidGlassOpticsConfig = LiquidGlassOpticsConfig(
        isFullAppGlassEnabled = isFullAppGlassEnabled,
        cornerRadiusDp = cornerRadiusDp.coerceIn(12f, 36f),
        blurIntensity = blurIntensity.coerceIn(0f, 40f),
        refraction = refraction.coerceIn(0f, 1f),
        specularRim = specularRim.coerceIn(0f, 1f),
        tintScrim = tintScrim.coerceIn(0f, 0.75f),
        accentGlow = accentGlow.coerceIn(0f, 1f),
        edgeFalloff = edgeFalloff.coerceIn(0.10f, 0.60f),
        lensZoom = lensZoom.coerceIn(0.90f, 1.15f),
        refractionCurve = refractionCurve.coerceIn(1.0f, 4.0f),
        dispersion = dispersion.coerceIn(0.0f, 0.30f)
    )

    companion object {
        val Default = LiquidGlassOpticsConfig()
    }
}

class SettingsManager(context: Context) {
    private val adminPrefs: SharedPreferences =
        context.getSharedPreferences("app_settings_prefs", Context.MODE_PRIVATE)
    private val userPrefs: SharedPreferences =
        context.getSharedPreferences("user_app_settings_prefs", Context.MODE_PRIVATE)
    private val credentialVault = SavedCredentialVault(context.applicationContext)

    @Volatile
    var activeProfile: SettingsProfile = SettingsProfile.ADMIN

    inner class ProfileSettingsStore internal constructor(
        private val storePrefs: SharedPreferences
    ) {
        private fun getString(key: String, default: String?): String? =
            try { storePrefs.getString(key, default) } catch (_: ClassCastException) { default }

        private fun getBoolean(key: String, default: Boolean): Boolean =
            try { storePrefs.getBoolean(key, default) } catch (_: ClassCastException) { default }

        private fun getInt(key: String, default: Int): Int =
            try { storePrefs.getInt(key, default) } catch (_: ClassCastException) { default }

        private fun getLong(key: String, default: Long): Long =
            try { storePrefs.getLong(key, default) } catch (_: ClassCastException) { default }

        private fun getStringSet(key: String, default: Set<String>): Set<String> =
            try { storePrefs.getStringSet(key, default) ?: default } catch (_: ClassCastException) { default }

        var themeMode: AppThemeMode
            get() {
                val code = getString(KEY_THEME_MODE, null)
                return if (code != null) {
                    AppThemeMode.fromCode(code)
                } else {
                    if (storePrefs.contains(KEY_DARK_MODE)) {
                        if (getBoolean(KEY_DARK_MODE, false)) AppThemeMode.DARK else AppThemeMode.LIGHT
                    } else {
                        AppThemeMode.LIGHT
                    }
                }
            }
            set(value) {
                storePrefs.edit {
                    putString(KEY_THEME_MODE, value.code)
                        .putBoolean(KEY_DARK_MODE, value == AppThemeMode.DARK)
                }
            }

        var isDarkMode: Boolean
            get() = themeMode == AppThemeMode.DARK
            set(value) {
                themeMode = if (value) AppThemeMode.DARK else AppThemeMode.LIGHT
            }

        var dutyThresholdDays: Int
            get() = getInt(KEY_DUTY_THRESHOLD, DEFAULT_DUTY_THRESHOLD)
            set(value) = storePrefs.edit { putInt(KEY_DUTY_THRESHOLD, value) }

        var selectedThemeEngineId: String
            get() = getString(KEY_THEME_ENGINE_ID, "") ?: ""
            set(value) = storePrefs.edit { putString(KEY_THEME_ENGINE_ID, value) }

        var lastCustomThemeEngineId: String
            get() = getString(KEY_LAST_THEME_ENGINE_ID, "") ?: ""
            set(value) = storePrefs.edit { putString(KEY_LAST_THEME_ENGINE_ID, value) }

        var isBiometricEnabled: Boolean
            get() = getBoolean(KEY_BIOMETRIC_ENABLED, false)
            set(value) = storePrefs.edit { putBoolean(KEY_BIOMETRIC_ENABLED, value) }

        var language: String
            get() = getString(KEY_LANGUAGE, "ar") ?: "ar"
            set(value) = storePrefs.edit { putString(KEY_LANGUAGE, value) }

        var pinnedNotificationIds: Set<String>
            get() = getStringSet(KEY_PINNED_NOTIFICATIONS, emptySet()).toSet()
            set(value) = storePrefs.edit { putStringSet(KEY_PINNED_NOTIFICATIONS, value) }

        var dismissedNotificationIds: Set<String>
            get() = getStringSet(KEY_DISMISSED_NOTIFICATIONS, emptySet()).toSet()
            set(value) = storePrefs.edit { putStringSet(KEY_DISMISSED_NOTIFICATIONS, value) }

        var isDynamicAnimationsEnabled: Boolean
            get() = getBoolean(KEY_DYNAMIC_ANIMATIONS, true)
            set(value) = storePrefs.edit { putBoolean(KEY_DYNAMIC_ANIMATIONS, value) }

        var isLivingLuxuryMode: Boolean
            get() = getBoolean(KEY_LIVING_LUXURY_MODE, false)
            set(value) = storePrefs.edit { putBoolean(KEY_LIVING_LUXURY_MODE, value) }

        var isNoScreenshotEnabled: Boolean
            get() = getBoolean(KEY_NO_SCREENSHOT_ENABLED, false)
            set(value) = storePrefs.edit { putBoolean(KEY_NO_SCREENSHOT_ENABLED, value) }

        var isFitToScreenEnabled: Boolean
            get() = getBoolean(KEY_FIT_TO_SCREEN, false)
            set(value) = storePrefs.edit { putBoolean(KEY_FIT_TO_SCREEN, value) }

        var personnelViewMode: PersonnelViewMode
            get() = PersonnelViewMode.fromCode(getString(KEY_PERSONNEL_VIEW_MODE, PersonnelViewMode.GRID.code))
            set(value) = storePrefs.edit { putString(KEY_PERSONNEL_VIEW_MODE, value.code) }

        var recentSearches: List<String>
            get() {
                val raw = getString(KEY_RECENT_SEARCHES, null) ?: return emptyList()
                return try {
                    val array = org.json.JSONArray(raw)
                    val list = mutableListOf<String>()
                    for (i in 0 until array.length()) {
                        val item = array.optString(i, "")
                        if (item.isNotBlank()) list.add(item)
                    }
                    list.take(5)
                } catch (_: Exception) {
                    emptyList()
                }
            }
            set(value) {
                val array = org.json.JSONArray()
                value.take(5).forEach { array.put(it) }
                storePrefs.edit { putString(KEY_RECENT_SEARCHES, array.toString()) }
            }

        var selectedAnalyticsYear: Int
            get() = getInt(
                KEY_SELECTED_ANALYTICS_YEAR,
                java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
            )
            set(value) = storePrefs.edit { putInt(KEY_SELECTED_ANALYTICS_YEAR, value) }

        var settingsUpdatedAtMillis: Long
            get() = getLong(KEY_SETTINGS_UPDATED_AT_MILLIS, 0L)
            set(value) = storePrefs.edit { putLong(KEY_SETTINGS_UPDATED_AT_MILLIS, value) }

        var pinnedPersonnelMap: Map<Long, Long>
            get() {
                val raw = getString(KEY_PINNED_PERSONNEL_MAP, null) ?: return emptyMap()
                return try {
                    val obj = org.json.JSONObject(raw)
                    val map = LinkedHashMap<Long, Long>()
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val keyStr = keys.next()
                        val id = keyStr.toLongOrNull() ?: continue
                        map[id] = obj.optLong(keyStr, 0L)
                    }
                    map
                } catch (_: Exception) {
                    emptyMap()
                }
            }
            set(value) {
                val obj = org.json.JSONObject()
                value.forEach { (id, ts) ->
                    if (id > 0L) obj.put(id.toString(), ts)
                }
                storePrefs.edit { putString(KEY_PINNED_PERSONNEL_MAP, obj.toString()) }
            }

        fun setPersonnelPin(personnelId: Long, isPinned: Boolean, pinnedAtMillis: Long) {
            if (personnelId <= 0L) return
            val updated = pinnedPersonnelMap.toMutableMap()
            updated[personnelId] = if (isPinned) pinnedAtMillis.coerceAtLeast(1L) else 0L
            pinnedPersonnelMap = updated
        }

        var selectedUserPersonnelId: Long
            get() = getLong(KEY_SELECTED_USER_PERSONNEL_ID, 0L)
            set(value) = storePrefs.edit { putLong(KEY_SELECTED_USER_PERSONNEL_ID, value.coerceAtLeast(0L)) }

        var userNotificationHour: Int
            get() = getInt(KEY_USER_NOTIF_HOUR, DEFAULT_USER_NOTIF_HOUR).coerceIn(0, 23)
            set(value) = storePrefs.edit { putInt(KEY_USER_NOTIF_HOUR, value.coerceIn(0, 23)) }

        var userNotificationMinute: Int
            get() = getInt(KEY_USER_NOTIF_MINUTE, DEFAULT_USER_NOTIF_MINUTE).coerceIn(0, 59)
            set(value) = storePrefs.edit { putInt(KEY_USER_NOTIF_MINUTE, value.coerceIn(0, 59)) }

        private fun readBoundedKeyList(prefKey: String): List<String> {
            val raw = getString(prefKey, null) ?: return emptyList()
            return try {
                val arr = org.json.JSONArray(raw)
                val out = ArrayList<String>(arr.length())
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "")
                    if (v.isNotBlank()) out.add(v)
                }
                out
            } catch (_: Exception) {
                emptyList()
            }
        }

        private fun writeBoundedKeyList(prefKey: String, keys: List<String>) {
            val trimmed = keys.filter { it.isNotBlank() }.distinct()
            val bounded = if (trimmed.size > MAX_TRACKED_NOTIF_KEYS) {
                trimmed.takeLast(MAX_TRACKED_NOTIF_KEYS)
            } else {
                trimmed
            }
            val arr = org.json.JSONArray()
            bounded.forEach { arr.put(it) }
            storePrefs.edit { putString(prefKey, arr.toString()) }
        }

        var dispatchedNotificationKeys: Set<String>
            get() = readBoundedKeyList(KEY_DISPATCHED_NOTIF_KEYS).toSet()
            set(value) = writeBoundedKeyList(KEY_DISPATCHED_NOTIF_KEYS, value.toList())

        var viewedNotificationKeys: Set<String>
            get() = readBoundedKeyList(KEY_VIEWED_NOTIF_KEYS).toSet()
            set(value) = writeBoundedKeyList(KEY_VIEWED_NOTIF_KEYS, value.toList())

        fun markNotificationsDispatched(keys: Collection<String>) {
            val clean = keys.map { it.trim() }.filter { it.isNotBlank() }
            if (clean.isEmpty()) return
            val merged = (readBoundedKeyList(KEY_DISPATCHED_NOTIF_KEYS) + clean).distinct()
            writeBoundedKeyList(KEY_DISPATCHED_NOTIF_KEYS, merged)
        }

        fun markNotificationViewed(key: String) {
            val clean = key.trim()
            if (clean.isBlank()) return
            val mergedViewed = (readBoundedKeyList(KEY_VIEWED_NOTIF_KEYS) + clean).distinct()
            writeBoundedKeyList(KEY_VIEWED_NOTIF_KEYS, mergedViewed)
            val mergedDispatched = (readBoundedKeyList(KEY_DISPATCHED_NOTIF_KEYS) + clean).distinct()
            writeBoundedKeyList(KEY_DISPATCHED_NOTIF_KEYS, mergedDispatched)
        }

        fun markNotificationsViewed(keys: Collection<String>) {
            val clean = keys.map { it.trim() }.filter { it.isNotBlank() }
            if (clean.isEmpty()) return
            val mergedViewed = (readBoundedKeyList(KEY_VIEWED_NOTIF_KEYS) + clean).distinct()
            writeBoundedKeyList(KEY_VIEWED_NOTIF_KEYS, mergedViewed)
            val mergedDispatched = (readBoundedKeyList(KEY_DISPATCHED_NOTIF_KEYS) + clean).distinct()
            writeBoundedKeyList(KEY_DISPATCHED_NOTIF_KEYS, mergedDispatched)
        }

        var liquidGlassOpticsConfig: LiquidGlassOpticsConfig
            get() = decodeLiquidGlassOpticsJson(getString(KEY_LIQUID_GLASS_OPTICS, null))
            set(value) {
                storePrefs.edit { putString(KEY_LIQUID_GLASS_OPTICS, encodeLiquidGlassOpticsJson(value)) }
            }

        fun resetLiquidGlassOpticsConfig() {
            liquidGlassOpticsConfig = LiquidGlassOpticsConfig.Default
        }

        fun clearAll() {
            storePrefs.edit { clear() }
        }
    }

    val adminSettings: ProfileSettingsStore = ProfileSettingsStore(adminPrefs)
    val userSettings: ProfileSettingsStore = ProfileSettingsStore(userPrefs)

    fun storeFor(profile: SettingsProfile): ProfileSettingsStore =
        if (profile == SettingsProfile.USER) userSettings else adminSettings

    private val activeStore: ProfileSettingsStore
        get() = storeFor(activeProfile)

    companion object {
        private const val KEY_THEME_MODE = "pref_theme_mode"
        private const val KEY_DARK_MODE = "pref_dark_mode"
        private const val KEY_DUTY_THRESHOLD = "pref_duty_threshold_days"
        private const val KEY_BIOMETRIC_ENABLED = "pref_biometric_enabled"
        private const val KEY_LANGUAGE = "pref_language"
        private const val KEY_PINNED_NOTIFICATIONS = "pref_pinned_notifications"
        private const val KEY_DISMISSED_NOTIFICATIONS = "pref_dismissed_notifications"
        private const val KEY_DRIVE_SYNC_ENABLED = "pref_drive_sync_enabled"
        private const val KEY_LAST_DRIVE_BACKUP = "pref_last_drive_backup_time"
        private const val KEY_DYNAMIC_ANIMATIONS = "pref_dynamic_animations_enabled"
        private const val KEY_LIVING_LUXURY_MODE = "pref_living_luxury_mode"
        private const val KEY_NO_SCREENSHOT_ENABLED = "pref_no_screenshot_enabled"
        private const val KEY_THEME_ENGINE_ID = "pref_theme_engine_id"
        private const val KEY_LAST_THEME_ENGINE_ID = "pref_last_theme_engine_id"
        private const val KEY_FIT_TO_SCREEN = "pref_fit_to_screen_enabled"
        private const val KEY_RECENT_SEARCHES = "pref_recent_searches"
        private const val KEY_SELECTED_ANALYTICS_YEAR = "pref_selected_analytics_year"
        private const val KEY_SETTINGS_UPDATED_AT_MILLIS = "pref_settings_updated_at_millis"
        private const val KEY_PERMANENCE_ORDER_IDS = "pref_permanence_custom_order_ids"
        private const val KEY_ADMIN_PASSWORD_VERIFIED = "pref_admin_password_verified"
        private const val KEY_SAVED_ACCESS_ROLE = "pref_saved_access_role"
        private const val KEY_USER_LOGIN_SAVED = "pref_user_login_saved"
        private const val KEY_ADMIN_LOGIN_SAVED = "pref_admin_login_saved"
        private const val KEY_USER_CREDENTIALS_SAVED = "pref_user_credentials_saved"
        private const val KEY_ADMIN_CREDENTIALS_SAVED = "pref_admin_credentials_saved"
        private const val KEY_PINNED_PERSONNEL_MAP = "pref_pinned_personnel_map"
        private const val KEY_SELECTED_USER_PERSONNEL_ID = "pref_selected_user_personnel_id"
        private const val KEY_USER_NOTIF_HOUR = "pref_user_notif_hour"
        private const val KEY_USER_NOTIF_MINUTE = "pref_user_notif_minute"
        private const val KEY_DISPATCHED_NOTIF_KEYS = "pref_dispatched_notif_keys"
        private const val KEY_VIEWED_NOTIF_KEYS = "pref_viewed_notif_keys"
        private const val KEY_LIQUID_GLASS_OPTICS = "pref_liquid_glass_optics"
        private const val KEY_PERSONNEL_VIEW_MODE = "pref_personnel_view_mode"
        private const val KEY_USER_WORKSPACE_ADMIN_UID = "pref_user_workspace_admin_uid"
        private const val KEY_USER_ACTIVATION_KEY_CODE = "pref_user_activation_key_code"
        private const val KEY_USER_JOINED_KEY_EPOCH = "pref_user_joined_key_epoch"
        private const val KEY_USER_PERSONA_LOCKED = "pref_user_persona_locked"
        private const val KEY_SAVED_ADMIN_ACTIVATION_CODE = "pref_saved_admin_activation_code"
        private const val KEY_ADMIN_IS_SUPER = "pref_admin_is_super"
        private const val KEY_ADMIN_LINKED_PERSONNEL_MAP = "pref_admin_linked_personnel_map"
        private const val KEY_FCM_DEVICE_TOKEN = "pref_fcm_device_token"
        private const val KEY_FCM_TOKEN_SYNCED_AT = "pref_fcm_token_synced_at"
        private const val MAX_TRACKED_NOTIF_KEYS = 400
        const val DEFAULT_DUTY_THRESHOLD = 45
        const val DEFAULT_USER_NOTIF_HOUR = 20
        const val DEFAULT_USER_NOTIF_MINUTE = 0

        fun encodeLiquidGlassOpticsJson(config: LiquidGlassOpticsConfig): String {
            val c = config.clamped()
            return org.json.JSONObject().apply {
                put("isFullAppGlassEnabled", c.isFullAppGlassEnabled)
                put("cornerRadiusDp", c.cornerRadiusDp.toDouble())
                put("blurIntensity", c.blurIntensity.toDouble())
                put("refraction", c.refraction.toDouble())
                put("specularRim", c.specularRim.toDouble())
                put("tintScrim", c.tintScrim.toDouble())
                put("accentGlow", c.accentGlow.toDouble())
                put("edgeFalloff", c.edgeFalloff.toDouble())
                put("lensZoom", c.lensZoom.toDouble())
                put("refractionCurve", c.refractionCurve.toDouble())
                put("dispersion", c.dispersion.toDouble())
            }.toString()
        }

        fun decodeLiquidGlassOpticsJson(raw: String?): LiquidGlassOpticsConfig {
            if (raw.isNullOrBlank()) return LiquidGlassOpticsConfig.Default
            return try {
                val obj = org.json.JSONObject(raw)
                LiquidGlassOpticsConfig(
                    isFullAppGlassEnabled = obj.optBoolean("isFullAppGlassEnabled", false),
                    cornerRadiusDp = obj.optDouble("cornerRadiusDp", 36.0).toFloat(),
                    blurIntensity = obj.optDouble("blurIntensity", 8.0).toFloat(),
                    refraction = obj.optDouble("refraction", 1.0).toFloat(),
                    specularRim = obj.optDouble("specularRim", 0.67).toFloat(),
                    tintScrim = obj.optDouble("tintScrim", 0.0).toFloat(),
                    accentGlow = obj.optDouble("accentGlow", 0.0).toFloat(),
                    edgeFalloff = obj.optDouble("edgeFalloff", 0.40).toFloat(),
                    lensZoom = obj.optDouble("lensZoom", 0.90).toFloat(),
                    refractionCurve = obj.optDouble("refractionCurve", 4.0).toFloat(),
                    dispersion = obj.optDouble("dispersion", 0.09).toFloat()
                ).clamped()
            } catch (_: Exception) {
                LiquidGlassOpticsConfig.Default
            }
        }
    }

    private fun safeGetAdminString(key: String, default: String?): String? =
        try { adminPrefs.getString(key, default) } catch (_: ClassCastException) { default }

    private fun safeGetAdminBoolean(key: String, default: Boolean): Boolean =
        try { adminPrefs.getBoolean(key, default) } catch (_: ClassCastException) { default }

    private fun safeGetAdminLong(key: String, default: Long): Long =
        try { adminPrefs.getLong(key, default) } catch (_: ClassCastException) { default }

    var themeMode: AppThemeMode
        get() = activeStore.themeMode
        set(value) { activeStore.themeMode = value }

    var isDarkMode: Boolean
        get() = activeStore.isDarkMode
        set(value) { activeStore.isDarkMode = value }

    var dutyThresholdDays: Int
        get() = activeStore.dutyThresholdDays
        set(value) { activeStore.dutyThresholdDays = value }

    var selectedThemeEngineId: String
        get() = activeStore.selectedThemeEngineId
        set(value) { activeStore.selectedThemeEngineId = value }

    var lastCustomThemeEngineId: String
        get() = activeStore.lastCustomThemeEngineId
        set(value) { activeStore.lastCustomThemeEngineId = value }

    var isBiometricEnabled: Boolean
        get() = activeStore.isBiometricEnabled
        set(value) { activeStore.isBiometricEnabled = value }

    var language: String
        get() = activeStore.language
        set(value) { activeStore.language = value }

    var pinnedNotificationIds: Set<String>
        get() = activeStore.pinnedNotificationIds
        set(value) { activeStore.pinnedNotificationIds = value }

    var dismissedNotificationIds: Set<String>
        get() = activeStore.dismissedNotificationIds
        set(value) { activeStore.dismissedNotificationIds = value }

    var isGoogleDriveSyncEnabled: Boolean
        get() = safeGetAdminBoolean(KEY_DRIVE_SYNC_ENABLED, false)
        set(value) = adminPrefs.edit { putBoolean(KEY_DRIVE_SYNC_ENABLED, value) }

    var lastGoogleDriveBackupTime: Long
        get() = safeGetAdminLong(KEY_LAST_DRIVE_BACKUP, 0L)
        set(value) = adminPrefs.edit { putLong(KEY_LAST_DRIVE_BACKUP, value) }

    var isDynamicAnimationsEnabled: Boolean
        get() = activeStore.isDynamicAnimationsEnabled
        set(value) { activeStore.isDynamicAnimationsEnabled = value }

    var isLivingLuxuryMode: Boolean
        get() = activeStore.isLivingLuxuryMode
        set(value) { activeStore.isLivingLuxuryMode = value }

    var isNoScreenshotEnabled: Boolean
        get() = activeStore.isNoScreenshotEnabled
        set(value) { activeStore.isNoScreenshotEnabled = value }

    var isFitToScreenEnabled: Boolean
        get() = activeStore.isFitToScreenEnabled
        set(value) { activeStore.isFitToScreenEnabled = value }

    var recentSearches: List<String>
        get() = activeStore.recentSearches
        set(value) { activeStore.recentSearches = value }

    var selectedAnalyticsYear: Int
        get() = activeStore.selectedAnalyticsYear
        set(value) { activeStore.selectedAnalyticsYear = value }

    fun addRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return
        val current = recentSearches.toMutableList()
        current.remove(trimmed)
        current.add(0, trimmed)
        recentSearches = current.take(5)
    }

    fun removeRecentSearch(query: String) {
        val current = recentSearches.toMutableList()
        current.remove(query)
        recentSearches = current
    }

    fun clearRecentSearches() {
        recentSearches = emptyList()
    }

    var permanenceCustomOrderIds: List<Long>
        get() {
            val raw = safeGetAdminString(KEY_PERMANENCE_ORDER_IDS, null) ?: return emptyList()
            return try {
                val array = org.json.JSONArray(raw)
                val list = mutableListOf<Long>()
                for (i in 0 until array.length()) {
                    val id = array.optLong(i, 0L)
                    if (id > 0L && id !in list) list.add(id)
                }
                list
            } catch (_: Exception) {
                emptyList()
            }
        }
        set(value) {
            val array = org.json.JSONArray()
            value.distinct().filter { it > 0L }.forEach { array.put(it) }
            adminPrefs.edit { putString(KEY_PERMANENCE_ORDER_IDS, array.toString()) }
        }

    var isAdminPasswordVerified: Boolean
        get() = safeGetAdminBoolean(KEY_ADMIN_PASSWORD_VERIFIED, false)
        set(value) = adminPrefs.edit { putBoolean(KEY_ADMIN_PASSWORD_VERIFIED, value) }

    var savedAccessRole: String
        get() = safeGetAdminString(KEY_SAVED_ACCESS_ROLE, "") ?: ""
        set(value) = adminPrefs.edit { putString(KEY_SAVED_ACCESS_ROLE, value) }

    var isUserLoginSaved: Boolean
        get() = safeGetAdminBoolean(KEY_USER_LOGIN_SAVED, false)
        set(value) = adminPrefs.edit { putBoolean(KEY_USER_LOGIN_SAVED, value) }

    var isAdminLoginSaved: Boolean
        get() = safeGetAdminBoolean(KEY_ADMIN_LOGIN_SAVED, false)
        set(value) = adminPrefs.edit { putBoolean(KEY_ADMIN_LOGIN_SAVED, value) }

    var isUserCredentialsSaved: Boolean
        get() = safeGetAdminBoolean(KEY_USER_CREDENTIALS_SAVED, false)
        set(value) = adminPrefs.edit { putBoolean(KEY_USER_CREDENTIALS_SAVED, value) }

    var isAdminCredentialsSaved: Boolean
        get() = safeGetAdminBoolean(KEY_ADMIN_CREDENTIALS_SAVED, false)
        set(value) = adminPrefs.edit { putBoolean(KEY_ADMIN_CREDENTIALS_SAVED, value) }

    fun saveUserLoginCredentials(email: String, password: String) {
        isUserCredentialsSaved = true
        credentialVault.saveCredentials(SavedCredentialVault.ROLE_USER, email, password)
    }

    fun loadUserLoginCredentials(): Pair<String, String>? {
        if (!isUserCredentialsSaved) return null
        return credentialVault.loadCredentials(SavedCredentialVault.ROLE_USER)
    }

    fun clearUserLoginCredentials() {
        isUserCredentialsSaved = false
        credentialVault.clearCredentials(SavedCredentialVault.ROLE_USER)
    }

    fun saveAdminLoginCredentials(email: String, password: String) {
        isAdminCredentialsSaved = true
        credentialVault.saveCredentials(SavedCredentialVault.ROLE_ADMIN, email, password)
    }

    fun loadAdminLoginCredentials(): Pair<String, String>? {
        if (!isAdminCredentialsSaved) return null
        return credentialVault.loadCredentials(SavedCredentialVault.ROLE_ADMIN)
    }

    fun clearAdminLoginCredentials() {
        isAdminCredentialsSaved = false
        credentialVault.clearCredentials(SavedCredentialVault.ROLE_ADMIN)
    }

    var settingsUpdatedAtMillis: Long
        get() = activeStore.settingsUpdatedAtMillis
        set(value) { activeStore.settingsUpdatedAtMillis = value }

    var pinnedPersonnelMap: Map<Long, Long>
        get() = activeStore.pinnedPersonnelMap
        set(value) { activeStore.pinnedPersonnelMap = value }

    fun setPersonnelPin(personnelId: Long, isPinned: Boolean, pinnedAtMillis: Long) {
        activeStore.setPersonnelPin(personnelId, isPinned, pinnedAtMillis)
    }

    var selectedUserPersonnelId: Long
        get() = userSettings.selectedUserPersonnelId
        set(value) { userSettings.selectedUserPersonnelId = value }

    var userNotificationHour: Int
        get() = activeStore.userNotificationHour
        set(value) { activeStore.userNotificationHour = value }

    var userNotificationMinute: Int
        get() = activeStore.userNotificationMinute
        set(value) { activeStore.userNotificationMinute = value }

    var liquidGlassOpticsConfig: LiquidGlassOpticsConfig
        get() = activeStore.liquidGlassOpticsConfig
        set(value) { activeStore.liquidGlassOpticsConfig = value }

    var personnelViewMode: PersonnelViewMode
        get() = activeStore.personnelViewMode
        set(value) { activeStore.personnelViewMode = value }

    var userWorkspaceAdminUid: String
        get() = safeGetAdminString(KEY_USER_WORKSPACE_ADMIN_UID, "") ?: ""
        set(value) = adminPrefs.edit { putString(KEY_USER_WORKSPACE_ADMIN_UID, value.trim()) }

    var userActivationKeyCode: String
        get() = safeGetAdminString(KEY_USER_ACTIVATION_KEY_CODE, "") ?: ""
        set(value) = adminPrefs.edit { putString(KEY_USER_ACTIVATION_KEY_CODE, value.trim()) }

    var userJoinedKeyEpoch: Int
        get() = try {
            adminPrefs.getInt(KEY_USER_JOINED_KEY_EPOCH, 0)
        } catch (_: ClassCastException) {
            0
        }
        set(value) = adminPrefs.edit { putInt(KEY_USER_JOINED_KEY_EPOCH, value.coerceAtLeast(0)) }

    var isUserPersonaLocked: Boolean
        get() = safeGetAdminBoolean(KEY_USER_PERSONA_LOCKED, false)
        set(value) = adminPrefs.edit { putBoolean(KEY_USER_PERSONA_LOCKED, value) }

    fun clearUserWorkspaceBinding() {
        adminPrefs.edit(commit = true) {
            remove(KEY_USER_WORKSPACE_ADMIN_UID)
                .remove(KEY_USER_ACTIVATION_KEY_CODE)
                .remove(KEY_USER_JOINED_KEY_EPOCH)
                .remove(KEY_USER_PERSONA_LOCKED)
        }
    }

    var savedAdminActivationCode: String
        get() = safeGetAdminString(KEY_SAVED_ADMIN_ACTIVATION_CODE, "") ?: ""
        set(value) = adminPrefs.edit { putString(KEY_SAVED_ADMIN_ACTIVATION_CODE, value.trim()) }

    var isSavedSuperAdmin: Boolean
        get() = safeGetAdminBoolean(KEY_ADMIN_IS_SUPER, false)
        set(value) = adminPrefs.edit { putBoolean(KEY_ADMIN_IS_SUPER, value) }

    fun clearAdminActivationState() {
        adminPrefs.edit(commit = true) {
            remove(KEY_SAVED_ADMIN_ACTIVATION_CODE)
                .remove(KEY_ADMIN_IS_SUPER)
                .putBoolean(KEY_ADMIN_PASSWORD_VERIFIED, false)
                .putBoolean(KEY_ADMIN_LOGIN_SAVED, false)
        }
    }

    private fun readAdminLinkedPersonnelMap(): MutableMap<String, Long> {
        val raw = safeGetAdminString(KEY_ADMIN_LINKED_PERSONNEL_MAP, null) ?: return LinkedHashMap()
        return try {
            val obj = org.json.JSONObject(raw)
            val result = LinkedHashMap<String, Long>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next().trim().lowercase(java.util.Locale.ROOT)
                if (k.isNotBlank()) {
                    val v = obj.optLong(k, 0L).coerceAtLeast(0L)
                    result[k] = v
                }
            }
            result
        } catch (_: Exception) {
            LinkedHashMap()
        }
    }

    fun getAdminLinkedPersonnelId(email: String?): Long {
        val normalized = email?.trim()?.lowercase(java.util.Locale.ROOT).orEmpty()
        if (normalized.isBlank()) {
            return adminSettings.selectedUserPersonnelId.coerceAtLeast(0L)
        }
        val map = readAdminLinkedPersonnelMap()
        if (map.containsKey(normalized)) {
            return (map[normalized] ?: 0L).coerceAtLeast(0L)
        }
        return if (map.isEmpty()) {
            adminSettings.selectedUserPersonnelId.coerceAtLeast(0L)
        } else {
            0L
        }
    }

    fun setAdminLinkedPersonnelId(email: String?, personnelId: Long) {
        val safeId = personnelId.coerceAtLeast(0L)
        val normalized = email?.trim()?.lowercase(java.util.Locale.ROOT).orEmpty()
        adminSettings.selectedUserPersonnelId = safeId
        if (normalized.isNotBlank()) {
            val map = readAdminLinkedPersonnelMap()
            map[normalized] = safeId
            val obj = org.json.JSONObject()
            map.forEach { (k, v) ->
                if (k.isNotBlank()) obj.put(k, v.coerceAtLeast(0L))
            }
            adminPrefs.edit { putString(KEY_ADMIN_LINKED_PERSONNEL_MAP, obj.toString()) }
        }
    }

    var fcmDeviceToken: String
        get() = safeGetAdminString(KEY_FCM_DEVICE_TOKEN, "") ?: ""
        set(value) = adminPrefs.edit { putString(KEY_FCM_DEVICE_TOKEN, value.trim()) }

    var fcmTokenSyncedAtMillis: Long
        get() = adminPrefs.getLong(KEY_FCM_TOKEN_SYNCED_AT, 0L)
        set(value) = adminPrefs.edit { putLong(KEY_FCM_TOKEN_SYNCED_AT, value.coerceAtLeast(0L)) }
}

