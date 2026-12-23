package com.example

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.data.AppThemeMode
import com.example.ui.AppAccessRole
import com.example.ui.PersonnelViewModel
import com.example.cloud.SilentErrorReporter
import com.example.ui.components.IntroAnimationOverlay
import com.example.ui.components.IntroAnimationState
import com.example.ui.theme.MyApplicationTheme
import com.example.util.WindowSecurityHelper
import com.example.widget.RespiteWidgetProvider

class MainActivity : FragmentActivity() {
    companion object {
        const val EXTRA_ROBOLECTRIC_TEST_ROLE = "extra_robolectric_test_role"
    }

    private val viewModel: PersonnelViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(PersonnelViewModel::class.java)) {
                    "Unknown ViewModel class: ${modelClass.name}"
                }
                return PersonnelViewModel(application) as T
            }
        }
    }
    private val openNotificationsSignal = mutableIntStateOf(0)
    private val openNotificationPersonnelId = mutableLongStateOf(-1L)
    private val openNotificationPermanence = mutableStateOf(false)

    private val pendingNotificationKey = mutableStateOf<String?>(null)

    private fun applyRobolectricTestRoleIfAny(targetIntent: Intent?) {
        if (BuildConfig.DEBUG && Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            val roleName = targetIntent?.getStringExtra(EXTRA_ROBOLECTRIC_TEST_ROLE)
            if (!roleName.isNullOrBlank()) {
                runCatching { AppAccessRole.valueOf(roleName) }.getOrNull()?.let { role ->
                    viewModel.setRobolectricTestRole(role)
                }
            }
        }
    }

    private fun handleNotificationIntent(targetIntent: Intent?) {
        if (targetIntent == null) return
        val notifKey = targetIntent.getStringExtra("notif_key")
        if (!notifKey.isNullOrBlank()) {
            pendingNotificationKey.value = notifKey
        }
        val wantsOpen = targetIntent.getBooleanExtra("open_notifications", false)
        val targetPersonnelId = targetIntent.getLongExtra("personnel_id", -1L)
        val wantsPermanence = targetIntent.getBooleanExtra("open_permanence", false)
        if (wantsOpen || targetPersonnelId > 0L || wantsPermanence) {
            openNotificationPersonnelId.longValue = targetPersonnelId
            openNotificationPermanence.value = wantsPermanence
            openNotificationsSignal.intValue++
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SilentErrorReporter.init(applicationContext)

        applyRobolectricTestRoleIfAny(intent)
        handleNotificationIntent(intent)

        // Unlock maximum supported display refresh rate (90Hz / 120Hz / 144Hz+) for silky fluidity
        try {
            val activeDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            }
            val currentMode = activeDisplay?.mode
            val supportedModes = activeDisplay?.supportedModes?.toList().orEmpty()
            val bestMode = supportedModes
                .filter {
                    currentMode == null ||
                        (it.physicalWidth == currentMode.physicalWidth &&
                            it.physicalHeight == currentMode.physicalHeight)
                }
                .maxByOrNull { it.refreshRate }
                ?: supportedModes.maxByOrNull { it.refreshRate }

            val params = window.attributes
            if (bestMode != null) {
                params.preferredDisplayModeId = bestMode.modeId
                params.preferredRefreshRate = bestMode.refreshRate
            } else {
                params.preferredRefreshRate = 120f
            }
            window.attributes = params
        } catch (_: Exception) {
            // Safe fallback on headless/Robolectric test environments
        }

        enableEdgeToEdge()
        if (viewModel.isFitToScreenEnabled.value) {
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.statusBars())
        }
        // Enforce Maximum Security (No Screenshot) from very first frame when enabled
        WindowSecurityHelper.applySecureFlag(this, viewModel.isNoScreenshotEnabled.value)
        setContent {
            val themeMode by viewModel.currentThemeMode.collectAsStateWithLifecycle()
            val selectedThemeEngineId by viewModel.selectedThemeEngineId.collectAsStateWithLifecycle()
            val isLivingLuxuryMode by viewModel.isLivingLuxuryMode.collectAsStateWithLifecycle()
            val isDynamicAnimationsEnabled by viewModel.isDynamicAnimationsEnabled.collectAsStateWithLifecycle()
            val liquidGlassOptics by viewModel.liquidGlassOptics.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val explicitPreset = remember(selectedThemeEngineId) {
                com.example.ui.theme.ThemeEngine.findById(selectedThemeEngineId)
            }
            val activeThemePreset = remember(themeMode, explicitPreset, systemDark) {
                when {
                    explicitPreset != null -> explicitPreset
                    themeMode == AppThemeMode.DARK ->
                        com.example.ui.theme.ThemeEngine.findById(com.example.ui.theme.ThemeEngine.DEFAULT_DARK_THEME_ID)
                    themeMode == AppThemeMode.AUTO && systemDark ->
                        com.example.ui.theme.ThemeEngine.findById(com.example.ui.theme.ThemeEngine.DEFAULT_DARK_THEME_ID)
                    else -> null
                }
            }
            val isDarkTheme = when {
                explicitPreset != null -> explicitPreset.isDark
                themeMode == AppThemeMode.AUTO -> systemDark
                else -> themeMode == AppThemeMode.DARK
            }

            LaunchedEffect(isDarkTheme) {
                viewModel.isDarkMode.value = isDarkTheme
            }

            val currentLang by viewModel.currentLanguage.collectAsStateWithLifecycle()
            val navSignal by openNotificationsSignal
            val notifPersonnelId by openNotificationPersonnelId
            val notifPermanence by openNotificationPermanence
            MyApplicationTheme(
                darkTheme = isDarkTheme,
                themePreset = activeThemePreset,
                livingLuxuryMode = isLivingLuxuryMode,
                animationsEnabled = isDynamicAnimationsEnabled,
                liquidGlassOptics = liquidGlassOptics
            ) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
                ) {
                    var showIntro by remember {
                        mutableStateOf(IntroAnimationState.shouldShow(isDynamicAnimationsEnabled))
                    }
                    Box(modifier = Modifier.fillMaxSize()) {
                        LeaveTrackerMainApp(
                            viewModel = viewModel,
                            openNotificationsSignal = navSignal,
                            openNotificationPersonnelId = notifPersonnelId,
                            openNotificationPermanence = notifPermanence,
                            onConsumeNotificationDeepLink = {
                                pendingNotificationKey.value?.let { key ->
                                    viewModel.markNotificationKeyViewed(key)
                                    pendingNotificationKey.value = null
                                }
                                openNotificationPersonnelId.longValue = -1L
                                openNotificationPermanence.value = false
                            }
                        )
                        if (showIntro) {
                            IntroAnimationOverlay(
                                currentLang = currentLang,
                                isDarkMode = isDarkTheme,
                                onFinished = { showIntro = false }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyRobolectricTestRoleIfAny(intent)
        handleNotificationIntent(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && viewModel.isFitToScreenEnabled.value) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.statusBars())
        }
    }

    override fun onStop() {
        super.onStop()
        RespiteWidgetProvider.requestRefresh(applicationContext)
    }
}
