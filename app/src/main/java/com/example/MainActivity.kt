package com.example

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.auth.UserAuthHelper
import com.example.data.AppThemeMode
import com.example.data.LeaveRecord
import com.example.data.LeaveStatus
import com.example.data.Personnel
import com.example.data.PersonnelViewMode
import com.example.data.formatRank
import com.example.ui.AppAccessRole
import com.example.ui.PersonnelViewModel
import com.example.ui.SortOption
import com.example.ui.components.AppBottomNavigationPanel
import com.example.ui.components.AppNavPage
import com.example.ui.components.AppNavigationRail
import com.example.ui.components.AppWindowWidthClass
import com.example.ui.components.BiometricLockScreen
import com.example.ui.components.DashboardDialogsHost
import com.example.ui.components.DashboardPillSearchBar
import com.example.ui.components.DirectoryCalendarHeaderButton
import com.example.ui.components.LiquidGlassFloatingCapsule
import com.example.ui.components.MainTopBar
import com.example.ui.components.PersonnelCard
import com.example.ui.components.PersonnelCategoryQuickRow
import com.example.ui.components.PersonnelCompactRowCard
import com.example.ui.components.PersonnelGridCard
import com.example.ui.components.PersonnelLuxuryGlassCard
import com.example.ui.components.PersonnelTimelineReadinessCard
import com.example.ui.components.PersonnelViewModeHeaderButton
import com.example.ui.components.PersonnelCardSkeletonList
import com.example.ui.components.shouldShowCloudShimmer
import com.example.cloud.AdminAccountStatus
import com.example.cloud.SilentErrorReporter
import com.example.ui.components.SideNavigationDrawerContent
import com.example.ui.components.stripLeadingEmojiPrefix
import com.example.ui.components.windowWidthClassFor
import com.example.ui.navigation.AuthPortalFlow
import com.example.ui.screens.AnalyticsDashboardScreen
import com.example.ui.screens.DashboardDetailPlaceholderCard
import com.example.ui.screens.DashboardListPane
import com.example.ui.screens.NotificationScreen
import com.example.ui.screens.PermanenceScreen
import com.example.ui.screens.PersonnelDetailScreen
import com.example.ui.screens.RoomDatabaseScreen
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AuroraCyanTop
import com.example.ui.theme.AuroraPurpleBottom
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DynamicAuroraBackground
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlassDialogShell
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppStrings
import com.example.util.AppUpdateState
import com.example.util.ExcelXlsxExporter
import com.example.util.WindowSecurityHelper
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
            val activeThemePreset = remember(selectedThemeEngineId) {
                com.example.ui.theme.ThemeEngine.findById(selectedThemeEngineId)
            }
            val isDarkTheme = activeThemePreset?.isDark ?: (themeMode == AppThemeMode.DARK)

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
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LeaveTrackerMainApp(
    viewModel: PersonnelViewModel,
    openNotificationsSignal: Int = 0,
    openNotificationPersonnelId: Long = -1L,
    openNotificationPermanence: Boolean = false,
    onConsumeNotificationDeepLink: () -> Unit = {}
) {
    val context = LocalContext.current
    val authScope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val currentAccessRole by viewModel.currentAccessRole.collectAsStateWithLifecycle()
    val signedInUserEmail by viewModel.signedInUserEmail.collectAsStateWithLifecycle()
    val isReadOnlyUser = currentAccessRole == AppAccessRole.USER

    var firebaseUserEmail by remember { mutableStateOf(UserAuthHelper.currentSignedInEmail()) }
    var firebaseUserPhotoUrl by remember { mutableStateOf(UserAuthHelper.currentSignedInPhotoUrl()) }

    val isLocked by viewModel.isLocked.collectAsStateWithLifecycle()
    val currentThemeMode by viewModel.currentThemeMode.collectAsStateWithLifecycle()
    val selectedThemeEngineId by viewModel.selectedThemeEngineId.collectAsStateWithLifecycle()
    val activeThemePreset = com.example.ui.theme.LocalThemePreset.current
    val isBiometricEnabled by viewModel.isBiometricEnabled.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val dutyThreshold by viewModel.dutyThresholdDays.collectAsStateWithLifecycle()
    val lastUndo by viewModel.lastUndoAction.collectAsStateWithLifecycle()
    val currentLang by viewModel.currentLanguage.collectAsStateWithLifecycle()
    val isNoScreenshotEnabled by viewModel.isNoScreenshotEnabled.collectAsStateWithLifecycle()
    val effectiveNoScreenshot = isNoScreenshotEnabled
    val isFitToScreenEnabled by viewModel.isFitToScreenEnabled.collectAsStateWithLifecycle()
    val isDynamicAnimationsEnabled by viewModel.isDynamicAnimationsEnabled.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        val firebaseAuth = UserAuthHelper.authInstanceOrNull()
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val email = auth.currentUser?.email
            firebaseUserEmail = email
            firebaseUserPhotoUrl = auth.currentUser?.photoUrl?.toString()?.trim()?.takeIf { it.isNotBlank() }
                ?: UserAuthHelper.currentSignedInPhotoUrl()
            viewModel.updateSignedInUserEmail(email)
        }
        firebaseAuth?.addAuthStateListener(listener)
        onDispose {
            firebaseAuth?.removeAuthStateListener(listener)
        }
    }

    LaunchedEffect(effectiveNoScreenshot) {
        WindowSecurityHelper.applySecureFlag(context as? android.app.Activity, effectiveNoScreenshot)
    }

    LaunchedEffect(isFitToScreenEnabled) {
        val window = (context as? android.app.Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isFitToScreenEnabled) {
                controller.hide(WindowInsetsCompat.Type.statusBars())
            } else {
                controller.show(WindowInsetsCompat.Type.statusBars())
            }
        }
    }

    if (currentAccessRole == AppAccessRole.UNSELECTED) {
        val authStatusBarView = LocalView.current
        val effectiveAuthDark = activeThemePreset?.isDark ?: isDarkMode
        LaunchedEffect(effectiveAuthDark) {
            val window = (context as? android.app.Activity)?.window ?: return@LaunchedEffect
            WindowCompat.getInsetsController(window, authStatusBarView).isAppearanceLightStatusBars = !effectiveAuthDark
        }
        AuthPortalFlow(
            viewModel = viewModel,
            currentAccessRole = currentAccessRole,
            currentLang = currentLang,
            isDarkMode = isDarkMode,
            isDynamicAnimationsEnabled = isDynamicAnimationsEnabled,
            onFirebaseUserEmailChanged = { email ->
                firebaseUserEmail = email
                firebaseUserPhotoUrl = UserAuthHelper.currentSignedInPhotoUrl()
                viewModel.updateSignedInUserEmail(email)
            }
        )
        return
    }

    var pendingOpenAccountHub by rememberSaveable { mutableStateOf(false) }
    var resetSettingsHomeSignal by rememberSaveable { mutableIntStateOf(0) }

    val handleSwitchRole: () -> Unit = {
        pendingOpenAccountHub = false
        firebaseUserEmail = null
        firebaseUserPhotoUrl = null
        UserAuthHelper.signOut(
            credentialManager = credentialManager,
            scope = authScope,
            onSignOutComplete = {
                firebaseUserEmail = null
                firebaseUserPhotoUrl = null
            }
        )
        viewModel.logoutAccessRole()
    }

    val selectedUserPersonnelIdState by viewModel.selectedUserPersonnelId.collectAsStateWithLifecycle()
    val personnelList by viewModel.filteredPersonnel.collectAsStateWithLifecycle()
    val allPersonnelList by viewModel.allPersonnel.collectAsStateWithLifecycle()
    val allLeavesList by viewModel.allLeaves.collectAsStateWithLifecycle()
    val allPermanenceAssignments by viewModel.allPermanenceAssignments.collectAsStateWithLifecycle()
    val dutyReferenceMap by viewModel.dutyReferenceMap.collectAsStateWithLifecycle()
    val lastShortLeaveMap by viewModel.lastShortLeaveMap.collectAsStateWithLifecycle()
    val upcomingScheduledLeavesMap by viewModel.upcomingScheduledLeavesMap.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val uniqueRanks by viewModel.uniqueRanks.collectAsStateWithLifecycle()

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val selectedRank by viewModel.selectedRank.collectAsStateWithLifecycle()
    val selectedStatus by viewModel.selectedStatus.collectAsStateWithLifecycle()
    val currentSort by viewModel.sortOption.collectAsStateWithLifecycle()

    val notificationsList by viewModel.notifications.collectAsStateWithLifecycle()
    val notificationsCount = notificationsList.size
    val todayMillis by viewModel.todayMillis.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val selectedUserPersonnel by viewModel.selectedUserPersonnel.collectAsStateWithLifecycle()
    val adminOwnPersonnel by viewModel.adminOwnPersonnel.collectAsStateWithLifecycle()
    val cloudSelectionPersonnel by viewModel.cloudSelectionPersonnel.collectAsStateWithLifecycle()
    val isCloudSelectionLoading by viewModel.isCloudSelectionLoading.collectAsStateWithLifecycle()
    val cloudSelectionError by viewModel.cloudSelectionError.collectAsStateWithLifecycle()
    val isDriveSyncEnabled by viewModel.isDriveSyncEnabled.collectAsStateWithLifecycle()
    val lastDriveBackupTime by viewModel.lastDriveBackupTime.collectAsStateWithLifecycle()
    val appUpdateState by viewModel.appUpdateState.collectAsStateWithLifecycle()
    val showUpdateDialog by viewModel.showUpdateDialog.collectAsStateWithLifecycle()
    val userNotificationHour by viewModel.userNotificationHour.collectAsStateWithLifecycle()
    val userNotificationMinute by viewModel.userNotificationMinute.collectAsStateWithLifecycle()
    val liquidGlassOptics by viewModel.liquidGlassOptics.collectAsStateWithLifecycle()
    val personnelViewMode by viewModel.personnelViewMode.collectAsStateWithLifecycle()
    val userAccessLogs by viewModel.userAccessLogs.collectAsStateWithLifecycle()
    val isUserAccessLogsLoading by viewModel.isUserAccessLogsLoading.collectAsStateWithLifecycle()
    val workspaceConfig by viewModel.workspaceConfig.collectAsStateWithLifecycle()
    val workspaceMembers by viewModel.workspaceMembers.collectAsStateWithLifecycle()
    val isWorkspaceActionLoading by viewModel.isWorkspaceActionLoading.collectAsStateWithLifecycle()
    val workspaceActionMessage by viewModel.workspaceActionMessage.collectAsStateWithLifecycle()
    val userActivationKeyCode by viewModel.userActivationKeyCode.collectAsStateWithLifecycle()
    val isUserPersonaLockedState by viewModel.isUserPersonaLocked.collectAsStateWithLifecycle()
    val isSuperAdmin by viewModel.isSuperAdmin.collectAsStateWithLifecycle()
    val adminAccessRequests by viewModel.adminAccessRequests.collectAsStateWithLifecycle()
    val adminActivationCodes by viewModel.adminActivationCodes.collectAsStateWithLifecycle()
    val approvedAdmins by viewModel.approvedAdmins.collectAsStateWithLifecycle()
    val errorReports by viewModel.errorReports.collectAsStateWithLifecycle()
    val isSuperAdminConsoleLoading by viewModel.isSuperAdminConsoleLoading.collectAsStateWithLifecycle()
    val isSuperAdminActionLoading by viewModel.isSuperAdminActionLoading.collectAsStateWithLifecycle()
    val superAdminActionMessage by viewModel.superAdminActionMessage.collectAsStateWithLifecycle()
    val pendingAdminRequestsCount = remember(adminAccessRequests) {
        adminAccessRequests.count { it.status == AdminAccountStatus.PENDING }
    }

    LaunchedEffect(workspaceActionMessage) {
        val message = workspaceActionMessage
        if (!message.isNullOrBlank()) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.clearWorkspaceActionMessage()
        }
    }

    LaunchedEffect(superAdminActionMessage) {
        val message = superAdminActionMessage
        if (!message.isNullOrBlank()) {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.clearSuperAdminActionMessage()
        }
    }

    val scope = rememberCoroutineScope()

    val driveBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val jsonPayload = viewModel.generateJsonContent()
                val writeResult = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(jsonPayload.toByteArray(Charsets.UTF_8))
                        } ?: error("Cannot open output stream")
                    }
                }
                writeResult.onSuccess {
                    viewModel.updateLastDriveBackup()
                    Toast.makeText(context, AppStrings.get("drive_backup_success", currentLang), Toast.LENGTH_LONG).show()
                }.onFailure { e ->
                    Toast.makeText(context, "${AppStrings.get("drive_backup_failed", currentLang)}: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val driveRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val readResult = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            stream.bufferedReader(Charsets.UTF_8).readText()
                        } ?: error("Cannot open input stream")
                    }
                }
                readResult.onSuccess { json ->
                    viewModel.importPersonnelFromJson(json, replaceAll = false) { ok, msg ->
                        if (ok) {
                            viewModel.updateLastDriveBackup()
                            Toast.makeText(context, AppStrings.get("drive_restore_success", currentLang), Toast.LENGTH_LONG).show()
                        } else {
                            Toast.makeText(context, "${AppStrings.get("drive_restore_failed", currentLang)}: $msg", Toast.LENGTH_LONG).show()
                        }
                    }
                }.onFailure { e ->
                    Toast.makeText(context, "${AppStrings.get("drive_restore_failed", currentLang)}: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val excelExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        ExcelXlsxExporter.writeWorkbookToUri(
                            context = context,
                            uri = uri,
                            personnelList = allPersonnelList,
                            leaveRecords = allLeavesList,
                            lang = currentLang
                        )
                    }
                }
                if (result.isSuccess) {
                    Toast.makeText(
                        context,
                        AppStrings.get("excel_export_success", currentLang),
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    Toast.makeText(
                        context,
                        "${AppStrings.get("excel_export_failed", currentLang)}: ${result.exceptionOrNull()?.localizedMessage.orEmpty()}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    var showAddEditDialog by remember { mutableStateOf(false) }
    var showAddLeaveDialog by remember { mutableStateOf(false) }
    var showScheduledLeavesDialog by remember { mutableStateOf(false) }
    var addLeaveInitialFutureMode by remember { mutableStateOf(false) }
    var quickLeavePersonnelId by remember { mutableStateOf<Long?>(null) }
    var personnelToEdit by remember { mutableStateOf<Personnel?>(null) }
    var personnelToDelete by remember { mutableStateOf<Personnel?>(null) }
    var personnelForHistory by remember { mutableStateOf<Personnel?>(null) }
    var personnelToExtend by remember { mutableStateOf<Personnel?>(null) }
    var historyRecordToExtend by remember { mutableStateOf<Pair<Personnel, LeaveRecord>?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showDeveloperDialog by remember { mutableStateOf(false) }
    var showFilterSortDialog by remember { mutableStateOf(false) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var showTrashBinDialog by remember { mutableStateOf(false) }
    var showUserPersonaPickerDialog by remember { mutableStateOf(false) }
    var showDirectoryCalendarDialog by remember { mutableStateOf(false) }
    var lastSwipeDeletedPerson by remember { mutableStateOf<Personnel?>(null) }
    var swipeUndoTicket by remember { mutableIntStateOf(0) }
    var selectedNavPage by remember { mutableStateOf(AppNavPage.DASHBOARD) }
    LaunchedEffect(selectedNavPage) {
        SilentErrorReporter.updateActiveContext(screen = selectedNavPage.name)
    }
    var previousNavPage by remember { mutableStateOf(AppNavPage.DASHBOARD) }
    var openWorkspaceSignal by rememberSaveable { mutableIntStateOf(0) }
    var openSuperAdminSignal by rememberSaveable { mutableIntStateOf(0) }
    var isRecordsSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var selectedDetailPersonnelId by rememberSaveable { mutableStateOf<Long?>(null) }
    val selectedDetailPerson = remember(selectedDetailPersonnelId, allPersonnelList) {
        selectedDetailPersonnelId?.let { targetId ->
            allPersonnelList.firstOrNull { it.id == targetId }
        }
    }
    LaunchedEffect(selectedDetailPersonnelId, allPersonnelList) {
        if (selectedDetailPersonnelId != null && allPersonnelList.none { it.id == selectedDetailPersonnelId }) {
            selectedDetailPersonnelId = null
        }
    }
    LaunchedEffect(isReadOnlyUser, allPersonnelList, selectedUserPersonnelIdState, isUserPersonaLockedState) {
        if (isReadOnlyUser) {
            if (selectedNavPage == AppNavPage.DATABASE) {
                selectedNavPage = AppNavPage.DASHBOARD
            }
            if (!isUserPersonaLockedState && (selectedUserPersonnelIdState <= 0L || !viewModel.ensureValidSelectedUserPersonnel(allPersonnelList))) {
                viewModel.refreshCloudPersonnelForSelection()
                showUserPersonaPickerDialog = true
            }
        }
    }
    val isLivingLuxuryMode by viewModel.isLivingLuxuryMode.collectAsStateWithLifecycle()
    val trashedPersonnel by viewModel.trashedPersonnel.collectAsStateWithLifecycle()
    val trashedCount by viewModel.trashedCount.collectAsStateWithLifecycle()

    LaunchedEffect(swipeUndoTicket) {
        if (lastSwipeDeletedPerson != null) {
            kotlinx.coroutines.delay(4500L)
            lastSwipeDeletedPerson = null
        }
    }

    val openNotificationsPage: () -> Unit = {
        if (selectedNavPage != AppNavPage.NOTIFICATIONS) {
            previousNavPage = selectedNavPage
            selectedNavPage = AppNavPage.NOTIFICATIONS
        } else {
            selectedNavPage = previousNavPage
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.checkUpcomingNotifications()
        }
    }

    var lastConsumedNotifSignal by remember { mutableIntStateOf(0) }
    LaunchedEffect(
        openNotificationsSignal,
        openNotificationPersonnelId,
        openNotificationPermanence,
        allPersonnelList,
        currentAccessRole,
        isLocked
    ) {
        if (currentAccessRole != AppAccessRole.UNSELECTED &&
            !isLocked &&
            openNotificationsSignal > lastConsumedNotifSignal
        ) {
            when {
                openNotificationPermanence -> {
                    selectedDetailPersonnelId = null
                    selectedNavPage = AppNavPage.PERMANENCE
                    lastConsumedNotifSignal = openNotificationsSignal
                    onConsumeNotificationDeepLink()
                }
                openNotificationPersonnelId > 0L -> {
                    val found = allPersonnelList.any { it.id == openNotificationPersonnelId }
                    if (found) {
                        selectedNavPage = AppNavPage.DASHBOARD
                        selectedDetailPersonnelId = openNotificationPersonnelId
                        lastConsumedNotifSignal = openNotificationsSignal
                        onConsumeNotificationDeepLink()
                    } else if (allPersonnelList.isNotEmpty()) {
                        if (selectedNavPage != AppNavPage.NOTIFICATIONS) {
                            previousNavPage = selectedNavPage
                        }
                        selectedNavPage = AppNavPage.NOTIFICATIONS
                        lastConsumedNotifSignal = openNotificationsSignal
                        onConsumeNotificationDeepLink()
                    }
                }
                else -> {
                    if (selectedNavPage != AppNavPage.NOTIFICATIONS) {
                        previousNavPage = selectedNavPage
                    }
                    selectedNavPage = AppNavPage.NOTIFICATIONS
                    lastConsumedNotifSignal = openNotificationsSignal
                    onConsumeNotificationDeepLink()
                }
            }
        }
    }

    var resumeRefreshCount by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, isLocked) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    viewModel.refreshDateSensitiveState()
                    viewModel.triggerCloudSyncOnAppEntry()
                    if (!isLocked) {
                        viewModel.checkForAppUpdate(manual = false)
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    resumeRefreshCount++
                    viewModel.refreshDateSensitiveState()
                    viewModel.refreshInstallPermissionState()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    var hasPromptedNotificationPermission by rememberSaveable { mutableStateOf(false) }
    var hasCheckedAutoUpdateThisSession by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(
        isLocked,
        currentAccessRole,
        selectedUserPersonnelIdState,
        cloudSyncState.lastSyncTimeMillis
    ) {
        if (!isLocked) {
            viewModel.recordUserAccessSessionIfNeeded()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    viewModel.checkUpcomingNotifications()
                } else if (!hasPromptedNotificationPermission) {
                    hasPromptedNotificationPermission = true
                    notificationLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }
            } else {
                viewModel.checkUpcomingNotifications()
            }
            if (!hasCheckedAutoUpdateThisSession) {
                hasCheckedAutoUpdateThisSession = true
                viewModel.checkForAppUpdate(manual = false)
            }
        }
    }

    if (isLocked) {
        val lockStatusBarView = LocalView.current
        val effectiveLockDark = activeThemePreset?.isDark ?: isDarkMode
        LaunchedEffect(effectiveLockDark) {
            val window = (context as? android.app.Activity)?.window ?: return@LaunchedEffect
            WindowCompat.getInsetsController(window, lockStatusBarView).isAppearanceLightStatusBars = !effectiveLockDark
        }
        BiometricLockScreen(
            onUnlockSuccess = {
                viewModel.unlockWithBiometric()
                Toast.makeText(context, AppStrings.get("unlock_success", currentLang), Toast.LENGTH_SHORT).show()
            },
            isDarkMode = isDarkMode,
            currentLang = currentLang,
            animationsEnabled = isDynamicAnimationsEnabled
        )
        return
    }

    BackHandler(enabled = selectedDetailPerson != null || selectedNavPage != AppNavPage.DASHBOARD) {
        if (selectedDetailPerson != null) {
            selectedDetailPersonnelId = null
        } else {
            selectedNavPage = if (selectedNavPage == AppNavPage.NOTIFICATIONS) previousNavPage else AppNavPage.DASHBOARD
        }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
    ) {
        val backdropLayer = rememberGraphicsLayer()
        var backdropOffsetInRoot by remember { mutableStateOf(Offset.Zero) }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val widthClass = windowWidthClassFor(maxWidth)
            val useNavRail = widthClass != AppWindowWidthClass.COMPACT
            val isTablet = widthClass != AppWindowWidthClass.COMPACT
            val isExpandedListDetail = widthClass == AppWindowWidthClass.EXPANDED && selectedNavPage == AppNavPage.DASHBOARD
            val showFullScreenDetail = selectedDetailPerson != null && !isExpandedListDetail
            val showUnifiedHeroScreen = !showFullScreenDetail &&
                selectedNavPage != AppNavPage.NOTIFICATIONS

            val effectiveContainerDark = activeThemePreset?.isDark ?: isDarkMode
            val statusBarView = LocalView.current
            LaunchedEffect(effectiveContainerDark) {
                val window = (context as? android.app.Activity)?.window ?: return@LaunchedEffect
                WindowCompat.getInsetsController(window, statusBarView).isAppearanceLightStatusBars =
                    !effectiveContainerDark
            }

            val heroSubtitle = AppStrings.get("personnel_header_greeting", currentLang)
            val heroTitle = AppStrings.get("app_title", currentLang)

            val railBackdropBrush = remember(effectiveContainerDark, activeThemePreset) {
                val topColor = activeThemePreset?.backgroundTop
                    ?: if (effectiveContainerDark) Color(0xFF0B1220) else AuroraCyanTop
                val bottomColor = activeThemePreset?.backgroundBottom
                    ?: if (effectiveContainerDark) Color(0xFF111B2E) else AuroraPurpleBottom
                Brush.verticalGradient(listOf(topColor, bottomColor))
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(railBackdropBrush)
            ) {
                if (useNavRail) {
                    AppNavigationRail(
                        selectedPage = selectedNavPage,
                        onSelectPage = { page ->
                            if (!isReadOnlyUser || page != AppNavPage.DATABASE) {
                                if (page != AppNavPage.DASHBOARD) {
                                    selectedDetailPersonnelId = null
                                }
                                if (page == AppNavPage.NOTIFICATIONS && selectedNavPage != AppNavPage.NOTIFICATIONS) {
                                    previousNavPage = selectedNavPage
                                }
                                if (page == AppNavPage.SETTINGS) {
                                    pendingOpenAccountHub = false
                                    resetSettingsHomeSignal++
                                }
                                selectedNavPage = page
                            }
                        },
                        isDarkMode = isDarkMode,
                        animationsEnabled = isDynamicAnimationsEnabled,
                        currentLang = currentLang,
                        notificationsCount = notificationsCount,
                        isReadOnly = isReadOnlyUser
                    )
                }

                Scaffold(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("main_scaffold"),
                    containerColor = Color.Transparent,
                    topBar = {
                        if (showUnifiedHeroScreen) {
                            MainTopBar(
                                currentLang = currentLang,
                                isDarkMode = isDarkMode,
                                isDynamicAnimationsEnabled = isDynamicAnimationsEnabled,
                                isLivingLuxuryMode = isLivingLuxuryMode,
                                isFitToScreenEnabled = isFitToScreenEnabled,
                                isExpandedListDetail = isExpandedListDetail,
                                selectedNavPage = selectedNavPage,
                                notificationsCount = notificationsCount,
                                appUpdateState = appUpdateState,
                                backdropLayer = backdropLayer,
                                backdropOffsetInRoot = backdropOffsetInRoot,
                                onOpenNotifications = { openNotificationsPage() },
                                onCycleTheme = { viewModel.cycleTopBarThemeMode() },
                                onOpenUpdateDialog = { viewModel.openUpdateDialog() },
                                recordsHeroSubtitle = heroSubtitle,
                                recordsHeroTitle = heroTitle,
                                isRecordsSearchActive = isRecordsSearchExpanded || searchQuery.isNotBlank(),
                                onToggleRecordsSearch = {
                                    if (isRecordsSearchExpanded || searchQuery.isNotBlank()) {
                                        isRecordsSearchExpanded = false
                                        if (searchQuery.isNotBlank()) {
                                            viewModel.searchQuery.value = ""
                                        }
                                    } else {
                                        isRecordsSearchExpanded = true
                                    }
                                }
                            )
                        }
                    },
                    floatingActionButton = {
                        if (!showFullScreenDetail && selectedNavPage == AppNavPage.RECORDS && !isReadOnlyUser) {
                            val fabPreset = LocalThemePreset.current
                            val effectiveFabDark = fabPreset?.isDark ?: isDarkMode
                            val fabActiveAccent = fabPreset?.primary ?: if (effectiveFabDark) CyanGlow else EmeraldSuccess
                            val fabHaptic = LocalHapticFeedback.current
                            val fabIsLiving = isLivingLuxuryMode && isDynamicAnimationsEnabled

                            LiquidGlassFloatingCapsule(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .clickable(role = androidx.compose.ui.semantics.Role.Button) {
                                        fabHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        quickLeavePersonnelId = null
                                        addLeaveInitialFutureMode = false
                                        showAddLeaveDialog = true
                                    }
                                    .testTag("add_personnel_fab"),
                                isDarkMode = effectiveFabDark,
                                activeAccent = fabActiveAccent,
                                isLiving = fabIsLiving,
                                backdropLayer = backdropLayer,
                                backdropOffsetInRoot = backdropOffsetInRoot,
                                cornerRadiusOverride = 28.dp
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(fabActiveAccent.copy(alpha = if (effectiveFabDark) 0.16f else 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = AppStrings.get("add_leave_dialog_title", currentLang),
                                        tint = fabActiveAccent,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        }
                    },
                    floatingActionButtonPosition = FabPosition.End,
                    bottomBar = {
                        if (!showFullScreenDetail && !useNavRail) {
                            AppBottomNavigationPanel(
                                selectedPage = selectedNavPage,
                                onSelectPage = { page ->
                                    if (!isReadOnlyUser || page != AppNavPage.DATABASE) {
                                        if (page == AppNavPage.SETTINGS) {
                                            pendingOpenAccountHub = false
                                            resetSettingsHomeSignal++
                                        }
                                        selectedNavPage = page
                                    }
                                },
                                isDarkMode = isDarkMode,
                                animationsEnabled = isDynamicAnimationsEnabled,
                                currentLang = currentLang,
                                isReadOnly = isReadOnlyUser,
                                backdropLayer = backdropLayer,
                                backdropOffsetInRoot = backdropOffsetInRoot
                            )
                        }
                    }
                ) { innerPadding ->
                    val topBarClearance = innerPadding.calculateTopPadding()
                    val bottomDockClearance = innerPadding.calculateBottomPadding()
                    val bottomListSpacer = if (useNavRail) 28.dp else maxOf(bottomDockClearance + 24.dp, 112.dp)

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { backdropOffsetInRoot = it.positionInRoot() }
                            .drawWithContent {
                                backdropLayer.record {
                                    this@drawWithContent.drawContent()
                                }
                                drawLayer(backdropLayer)
                            }
                    ) {
                        val contentMaxWidth = if (widthClass == AppWindowWidthClass.EXPANDED) 1260.dp else if (isTablet) 980.dp else 680.dp
                        val horizontalPadding = if (isTablet) 24.dp else 18.dp
                        val sheetContentPadding = PaddingValues(
                            start = horizontalPadding,
                            end = horizontalPadding,
                            top = topBarClearance + 10.dp,
                            bottom = 14.dp
                        )

                        val saveableStateHolder = rememberSaveableStateHolder()
                        val dashboardListState = rememberLazyListState()
                        val recordsListState = rememberLazyListState()

                        if (!isExpandedListDetail && selectedDetailPerson != null) {
                            DynamicAuroraBackground(
                                isDark = isDarkMode,
                                animationsEnabled = isDynamicAnimationsEnabled
                            )
                            val detailLeavesCount = remember(
                                selectedDetailPerson.id,
                                selectedDetailPerson.registrationNumber,
                                allLeavesList
                            ) {
                                Personnel.findLeavesForPersonnel(selectedDetailPerson, allLeavesList).size
                            }
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                PersonnelDetailScreen(
                                    personnel = selectedDetailPerson,
                                    dutyThresholdDays = dutyThreshold,
                                    effectiveDaysSinceDuty = dutyReferenceMap[selectedDetailPerson.id]?.daysSinceReference
                                        ?: selectedDetailPerson.daysSinceDutyReturn,
                                    lastShortLeaveInfo = lastShortLeaveMap[selectedDetailPerson.id],
                                    leaveRecordsCount = detailLeavesCount,
                                    isDarkMode = isDarkMode,
                                    animationsEnabled = isDynamicAnimationsEnabled,
                                    currentLang = currentLang,
                                    isReadOnly = isReadOnlyUser,
                                    onBack = { selectedDetailPersonnelId = null },
                                    onConfirmDuty = {
                                        viewModel.confirmReturnToDuty(selectedDetailPerson.id)
                                        Toast.makeText(
                                            context,
                                            "${AppStrings.get("confirm_duty_btn", currentLang)}: ${formatRank(selectedDetailPerson.rank, currentLang)} / ${selectedDetailPerson.getLocalizedName(currentLang)}",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    onEdit = {
                                        personnelToEdit = selectedDetailPerson
                                        showAddEditDialog = true
                                    },
                                    onDelete = {
                                        personnelToDelete = selectedDetailPerson
                                    },
                                    onViewHistory = {
                                        personnelForHistory = selectedDetailPerson
                                    },
                                    onExtendLeave = {
                                        personnelToExtend = selectedDetailPerson
                                    },
                                    onQuickAddLeave = {
                                        if (!isReadOnlyUser) {
                                            quickLeavePersonnelId = selectedDetailPerson.id
                                            addLeaveInitialFutureMode = false
                                            showAddLeaveDialog = true
                                        }
                                    },
                                    upcomingScheduledLeaves = upcomingScheduledLeavesMap[selectedDetailPerson.id].orEmpty(),
                                    onScheduleFutureLeave = {
                                        if (!isReadOnlyUser) {
                                            quickLeavePersonnelId = selectedDetailPerson.id
                                            addLeaveInitialFutureMode = true
                                            showAddLeaveDialog = true
                                        }
                                    },
                                    onConfirmScheduledLeave = { leave ->
                                        if (!isReadOnlyUser) {
                                            viewModel.confirmScheduledLeaveAndStartOfficialCount(leave)
                                            Toast.makeText(
                                                context,
                                                AppStrings.get("scheduled_leave_confirmed_toast", currentLang),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    },
                                    topClearance = if (isFitToScreenEnabled) 24.dp else 0.dp
                                )
                            }
                        } else if (selectedNavPage == AppNavPage.NOTIFICATIONS) {
                            DynamicAuroraBackground(
                                isDark = isDarkMode,
                                animationsEnabled = isDynamicAnimationsEnabled
                            )
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                NotificationScreen(
                                    viewModel = viewModel,
                                    onBack = { selectedNavPage = previousNavPage },
                                    onSelectPersonnel = { personnelId ->
                                        selectedDetailPersonnelId = personnelId
                                    },
                                    isReadOnly = isReadOnlyUser,
                                    topBarClearance = topBarClearance,
                                    bottomDockClearance = bottomDockClearance
                                )
                            }
                        } else {
                            DynamicAuroraBackground(
                                isDark = isDarkMode,
                                animationsEnabled = isDynamicAnimationsEnabled
                            )
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Crossfade(
                                    targetState = selectedNavPage,
                                    animationSpec = tween(
                                        durationMillis = if (isDynamicAnimationsEnabled) 115 else 0,
                                        easing = FastOutSlowInEasing
                                    ),
                                    label = "mainNavCrossfade"
                                ) { currentPage ->
                                    saveableStateHolder.SaveableStateProvider(key = currentPage) {
                                        when (currentPage) {
                                            AppNavPage.PERMANENCE -> {
                                                PermanenceScreen(
                                                    viewModel = viewModel,
                                                    onBack = { selectedNavPage = AppNavPage.DASHBOARD },
                                                    isReadOnly = isReadOnlyUser,
                                                    topBarClearance = topBarClearance,
                                                    bottomDockClearance = bottomDockClearance
                                                )
                                            }
                                            AppNavPage.DATABASE -> {
                                                if (isReadOnlyUser) {
                                                    LaunchedEffect(Unit) {
                                                        selectedNavPage = AppNavPage.DASHBOARD
                                                    }
                                                } else {
                                                    RoomDatabaseScreen(
                                                        viewModel = viewModel,
                                                        onBack = { selectedNavPage = AppNavPage.DASHBOARD },
                                                        isReadOnly = false,
                                                        topBarClearance = topBarClearance,
                                                        bottomDockClearance = bottomDockClearance
                                                    )
                                                }
                                            }
                                            AppNavPage.ANALYTICS -> {
                                                AnalyticsDashboardScreen(
                                                    viewModel = viewModel,
                                                    onBack = { selectedNavPage = AppNavPage.DASHBOARD },
                                                    onSelectPersonnel = { personnelId ->
                                                        selectedDetailPersonnelId = personnelId
                                                    },
                                                    topBarClearance = topBarClearance,
                                                    bottomDockClearance = bottomDockClearance
                                                )
                                            }
                                                    AppNavPage.NOTIFICATIONS -> {
                                                        // Rendered above outside the Hero + rounded-top sheet branch
                                                    }
                                                    AppNavPage.SETTINGS -> {
                                                        val activeAccountPersonnel = if (isReadOnlyUser) selectedUserPersonnel else adminOwnPersonnel
                                                        val accountDisplayName = if (isReadOnlyUser) {
                                                            selectedUserPersonnel?.getLocalizedName(currentLang)
                                                                ?: AppStrings.get("role_user_badge", currentLang)
                                                        } else {
                                                            UserAuthHelper.currentSignedInDisplayName()
                                                                ?: AppStrings.get("greeting_admin_label", currentLang)
                                                        }
                                                        val accountLeavesCount = remember(
                                                            activeAccountPersonnel?.id,
                                                            activeAccountPersonnel?.registrationNumber,
                                                            allLeavesList
                                                        ) {
                                                            activeAccountPersonnel?.let { Personnel.findLeavesForPersonnel(it, allLeavesList).size } ?: 0
                                                        }
                                                        val accountDaysSinceDuty = activeAccountPersonnel?.let { person ->
                                                            dutyReferenceMap[person.id]?.daysSinceReference ?: person.daysSinceDutyReturn
                                                        } ?: 0L
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxSize()
                                                                .widthIn(max = contentMaxWidth)
                                                        ) {
                                                            SideNavigationDrawerContent(
                                                                currentLang = currentLang,
                                                                isDarkMode = isDarkMode,
                                                                lastUndo = lastUndo,
                                                                stats = stats,
                                                                onSelectLanguage = { lang -> viewModel.setLanguage(lang) },
                                                                onUndo = {
                                                                    if (!isReadOnlyUser) {
                                                                        viewModel.undo()
                                                                        Toast.makeText(context, AppStrings.get("undo_success", currentLang), Toast.LENGTH_SHORT).show()
                                                                    }
                                                                },
                                                                onCheckNotifications = { openNotificationsPage() },
                                                                onExportPdf = {
                                                                    if (!isReadOnlyUser) {
                                                                        viewModel.exportPdf(context)
                                                                    }
                                                                },
                                                                onExportExcel = {
                                                                    if (!isReadOnlyUser) {
                                                                        excelExportLauncher.launch(ExcelXlsxExporter.defaultFileName())
                                                                    }
                                                                },
                                                                onOpenBackup = { if (!isReadOnlyUser) showExportDialog = true },
                                                                onOpenRoomDatabase = {
                                                                    if (!isReadOnlyUser) {
                                                                        selectedNavPage = AppNavPage.DATABASE
                                                                    }
                                                                },
                                                                onToggleTheme = { viewModel.toggleTheme() },
                                                                onOpenDeveloper = { showDeveloperDialog = true },
                                                                onResetSampleData = { if (!isReadOnlyUser) showResetConfirmDialog = true },
                                                                currentThemeMode = currentThemeMode,
                                                                onSelectThemeMode = { viewModel.setThemeMode(it) },
                                                                selectedThemeEngineId = selectedThemeEngineId,
                                                                onSelectThemeEngine = { viewModel.setThemeEngine(it) },
                                                                dutyThreshold = dutyThreshold,
                                                                onSaveThreshold = {
                                                                    if (!isReadOnlyUser) {
                                                                        viewModel.setDutyThreshold(it)
                                                                    }
                                                                },
                                                                isBiometricEnabled = isBiometricEnabled,
                                                                onToggleBiometric = { enabled -> viewModel.setBiometricLock(enabled) },
                                                                isNoScreenshotEnabled = isNoScreenshotEnabled,
                                                                onToggleNoScreenshot = { enabled ->
                                                                    viewModel.setNoScreenshotEnabled(enabled)
                                                                },
                                                                onLockNow = { viewModel.lockApp() },
                                                                isDynamicAnimationsEnabled = isDynamicAnimationsEnabled,
                                                                onToggleDynamicAnimations = { viewModel.setDynamicAnimationsEnabled(it) },
                                                                isLivingLuxuryMode = isLivingLuxuryMode,
                                                                onToggleLivingLuxuryMode = { viewModel.setLivingLuxuryMode(it) },
                                                                isFitToScreenEnabled = isFitToScreenEnabled,
                                                                onToggleFitToScreen = { viewModel.setFitToScreenEnabled(it) },
                                                                trashedCount = trashedCount,
                                                                onOpenTrashBin = { if (!isReadOnlyUser) showTrashBinDialog = true },
                                                                isDriveSyncEnabled = isDriveSyncEnabled,
                                                                onToggleDriveSync = { if (!isReadOnlyUser) viewModel.setDriveSyncEnabled(it) },
                                                                lastDriveBackupTime = lastDriveBackupTime,
                                                                onBackupToDrive = {
                                                                    if (!isReadOnlyUser) {
                                                                        driveBackupLauncher.launch("respite_pulse_backup_${System.currentTimeMillis()}.json")
                                                                    }
                                                                },
                                                                onRestoreFromDrive = {
                                                                    if (!isReadOnlyUser) {
                                                                        driveRestoreLauncher.launch(arrayOf("application/json", "text/*"))
                                                                    }
                                                                },
                                                                drawerIsOpen = (selectedNavPage == AppNavPage.SETTINGS),
                                                                onCheckUpdate = { viewModel.checkForAppUpdate(manual = true) },
                                                                availableUpdateVersion = (appUpdateState as? AppUpdateState.UpdateAvailable)?.versionName,
                                                                isFullScreenPage = true,
                                                                isReadOnly = isReadOnlyUser,
                                                                signedInUserEmail = firebaseUserEmail ?: signedInUserEmail,
                                                                selectedUserPersonnel = activeAccountPersonnel,
                                                                onChangeUserPersona = if (!isReadOnlyUser || !isUserPersonaLockedState) {
                                                                    {
                                                                        if (isReadOnlyUser) {
                                                                            viewModel.refreshCloudPersonnelForSelection()
                                                                        }
                                                                        showUserPersonaPickerDialog = true
                                                                    }
                                                                } else {
                                                                    null
                                                                },
                                                                onSwitchRole = handleSwitchRole,
                                                                cloudSyncState = cloudSyncState,
                                                                onTriggerCloudSync = { viewModel.triggerManualCloudSync() },
                                                                userNotificationHour = userNotificationHour,
                                                                userNotificationMinute = userNotificationMinute,
                                                                onSaveUserNotificationSchedule = { hour, minute ->
                                                                    if (!isReadOnlyUser) {
                                                                        viewModel.setUserNotificationSchedule(hour, minute)
                                                                    }
                                                                },
                                                                userAccessLogs = userAccessLogs,
                                                                isUserAccessLogsLoading = isUserAccessLogsLoading,
                                                                onRefreshUserAccessLogs = { viewModel.refreshUserAccessLogs() },
                                                                onClearUserAccessLogs = { viewModel.clearUserAccessLogs() },
                                                                liquidGlassOptics = liquidGlassOptics,
                                                                onUpdateLiquidGlassOptics = { transform ->
                                                                    viewModel.updateLiquidGlassOptics(transform)
                                                                },
                                                                onResetLiquidGlassOptics = {
                                                                    viewModel.resetLiquidGlassOptics()
                                                                },
                                                                openWorkspaceSignal = openWorkspaceSignal,
                                                                workspaceConfig = workspaceConfig,
                                                                workspaceMembers = workspaceMembers,
                                                                workspacePersonnelList = allPersonnelList,
                                                                isWorkspaceActionLoading = isWorkspaceActionLoading,
                                                                userWorkspaceKeyCode = userActivationKeyCode,
                                                                isUserPersonaLocked = isUserPersonaLockedState,
                                                                onEnsureWorkspaceInitialized = { viewModel.ensureWorkspaceInitializedNow() },
                                                                onToggleWorkspacePaused = { viewModel.toggleWorkspaceKeyPaused() },
                                                                onToggleWorkspaceRequireApproval = { viewModel.toggleWorkspaceRequireApproval() },
                                                                onSetWorkspaceExpiryHours = { hours -> viewModel.setWorkspaceKeyExpiryHours(hours) },
                                                                onSetWorkspaceMaxMembers = { cap -> viewModel.setWorkspaceMaxMembers(cap) },
                                                                onRotateWorkspaceKey = { revokeAll -> viewModel.rotateWorkspaceActivationKey(revokeAll) },
                                                                onApproveWorkspaceMember = { uid -> viewModel.approveWorkspaceMember(uid) },
                                                                onRevokeWorkspaceMember = { uid -> viewModel.revokeWorkspaceMember(uid) },
                                                                onRemoveWorkspaceMember = { uid -> viewModel.removeWorkspaceMember(uid) },
                                                                onAssignWorkspaceMemberPersonnel = { uid, pid -> viewModel.assignWorkspaceMemberPersonnel(uid, pid) },
                                                                onLeaveWorkspace = if (isReadOnlyUser) {
                                                                    { viewModel.leaveCurrentWorkspaceAsUser() }
                                                                } else null,
                                                                isSuperAdmin = isSuperAdmin,
                                                                pendingAdminRequestsCount = pendingAdminRequestsCount,
                                                                openSuperAdminSignal = openSuperAdminSignal,
                                                                adminAccessRequests = adminAccessRequests,
                                                                adminActivationCodes = adminActivationCodes,
                                                                approvedAdmins = approvedAdmins,
                                                                isSuperAdminConsoleLoading = isSuperAdminConsoleLoading,
                                                                isSuperAdminActionLoading = isSuperAdminActionLoading,
                                                                onApproveAdminRequest = { uid, onIssued ->
                                                                    viewModel.approveAdminAccessRequest(uid, onIssued)
                                                                },
                                                                onRejectOrDeleteAdminRequest = { uid, deleteEntirely ->
                                                                    viewModel.deleteOrRejectAdminRequest(uid, deleteEntirely)
                                                                },
                                                                onIssueManualAdminCode = { email, title, onIssued ->
                                                                    viewModel.issueManualAdminCode(email, title, onIssued)
                                                                },
                                                                onSetSubAdminStatus = { uid, code, status ->
                                                                    viewModel.setSubAdminStatus(uid, code, status)
                                                                },
                                                                onRotateSubAdminCode = { uid, oldCode, email, title, onRotated ->
                                                                    viewModel.rotateSubAdminCode(uid, oldCode, email, title, onRotated)
                                                                },
                                                                errorReports = errorReports,
                                                                onSetErrorGroupStatus = { docIds, status ->
                                                                    viewModel.setErrorReportGroupStatus(docIds, status)
                                                                },
                                                                onDeleteErrorGroup = { docIds ->
                                                                    viewModel.deleteErrorReportGroup(docIds)
                                                                },
                                                                onClearResolvedErrors = {
                                                                    viewModel.clearResolvedErrorReports()
                                                                },
                                                                openAccountHubDirect = pendingOpenAccountHub,
                                                                onConsumeOpenAccountHub = { pendingOpenAccountHub = false },
                                                                resetHomeSignal = resetSettingsHomeSignal,
                                                                signedInUserPhotoUrl = firebaseUserPhotoUrl,
                                                                signedInDisplayName = accountDisplayName,
                                                                accountEffectiveDaysSinceDuty = accountDaysSinceDuty,
                                                                accountLeaveRecordsCount = accountLeavesCount,
                                                                topBarClearance = topBarClearance,
                                                                bottomDockClearance = bottomDockClearance
                                                            )
                                                        }
                                                    }
                                                    AppNavPage.DASHBOARD -> {
                                                        val dashboardGreetingName = if (isReadOnlyUser) {
                                                            selectedUserPersonnel?.getLocalizedName(currentLang).orEmpty()
                                                        } else {
                                                            UserAuthHelper.currentSignedInDisplayName()
                                                                ?: AppStrings.get("greeting_admin_label", currentLang)
                                                        }
                                                        val activeSignedInEmail = (firebaseUserEmail ?: signedInUserEmail).orEmpty().trim()
                                                        val signedInDisplayNameRaw = UserAuthHelper.currentSignedInDisplayName().orEmpty().trim()
                                                        val homeUserPersonnel = remember(
                                                            isReadOnlyUser,
                                                            selectedUserPersonnel,
                                                            adminOwnPersonnel,
                                                            workspaceMembers,
                                                            activeSignedInEmail,
                                                            signedInDisplayNameRaw,
                                                            allPersonnelList,
                                                            currentLang
                                                        ) {
                                                            if (isReadOnlyUser) {
                                                                selectedUserPersonnel
                                                            } else {
                                                                adminOwnPersonnel
                                                                    ?: workspaceMembers.firstOrNull { member ->
                                                                        activeSignedInEmail.isNotBlank() &&
                                                                            member.email.equals(activeSignedInEmail, ignoreCase = true) &&
                                                                            member.boundPersonnelId > 0L
                                                                    }?.let { matchedMember ->
                                                                        allPersonnelList.firstOrNull { it.id == matchedMember.boundPersonnelId && !it.isDeleted }
                                                                    }
                                                                    ?: if (signedInDisplayNameRaw.isNotBlank()) {
                                                                        allPersonnelList.firstOrNull { p ->
                                                                            !p.isDeleted && (
                                                                                p.fullName.equals(signedInDisplayNameRaw, ignoreCase = true) ||
                                                                                    p.fullNameLatin.equals(signedInDisplayNameRaw, ignoreCase = true) ||
                                                                                    p.getLocalizedName(currentLang).equals(signedInDisplayNameRaw, ignoreCase = true)
                                                                                )
                                                                        }
                                                                    } else {
                                                                        null
                                                                    }
                                                            }
                                                        }
                                                        val canChangeHomeLinkedPersonnel = !isReadOnlyUser || !isUserPersonaLockedState
                                                        val onOpenHomePersonaPicker: () -> Unit = {
                                                            if (isReadOnlyUser) {
                                                                viewModel.refreshCloudPersonnelForSelection()
                                                            }
                                                            showUserPersonaPickerDialog = true
                                                        }
                                                        if (isExpandedListDetail) {
                                                            Row(
                                                                modifier = Modifier
                                                                    .fillMaxSize()
                                                                    .widthIn(max = contentMaxWidth),
                                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                            ) {
                                                                DashboardListPane(
                                                                    modifier = Modifier.weight(0.54f),
                                                                    context = context,
                                                                    viewModel = viewModel,
                                                                    listState = dashboardListState,
                                                                    contentPadding = sheetContentPadding,
                                                                    bottomSpacerHeight = bottomListSpacer,
                                                                    personnelList = personnelList,
                                                                    allPersonnelList = allPersonnelList,
                                                                    allLeavesList = allLeavesList,
                                                                    allPermanenceAssignments = allPermanenceAssignments,
                                                                    dutyReferenceMap = dutyReferenceMap,
                                                                    lastShortLeaveMap = lastShortLeaveMap,
                                                                    upcomingScheduledLeavesMap = upcomingScheduledLeavesMap,
                                                                    stats = stats,
                                                                    notificationsCount = notificationsCount,
                                                                    searchQuery = searchQuery,
                                                                    recentSearches = recentSearches,
                                                                    selectedRank = selectedRank,
                                                                    selectedStatus = selectedStatus,
                                                                    currentSort = currentSort,
                                                                    dutyThreshold = dutyThreshold,
                                                                    todayMillis = todayMillis,
                                                                    resumeRefreshCount = resumeRefreshCount,
                                                                    cloudSyncState = cloudSyncState,
                                                                    currentLang = currentLang,
                                                                    isDarkMode = isDarkMode,
                                                                    isDynamicAnimationsEnabled = isDynamicAnimationsEnabled,
                                                                    isReadOnlyUser = isReadOnlyUser,
                                                                    greetingUserName = dashboardGreetingName,
                                                                    accountPhotoUrl = firebaseUserPhotoUrl,
                                                                    resolvedUserPersonnel = homeUserPersonnel,
                                                                    canChangeLinkedPersonnel = canChangeHomeLinkedPersonnel,
                                                                    onSelectLinkedPersonnel = onOpenHomePersonaPicker,
                                                                    onOpenAccountProfile = {
                                                                        pendingOpenAccountHub = true
                                                                        selectedNavPage = AppNavPage.SETTINGS
                                                                    },
                                                                    onNavigatePage = { selectedNavPage = it },
                                                                    onOpenNotifications = {
                                                                        if (selectedNavPage != AppNavPage.NOTIFICATIONS) {
                                                                            previousNavPage = selectedNavPage
                                                                        }
                                                                        selectedNavPage = AppNavPage.NOTIFICATIONS
                                                                    },
                                                                    onOpenAddPersonnel = {
                                                                        personnelToEdit = null
                                                                        showAddEditDialog = true
                                                                    },
                                                                    onOpenAddLeave = {
                                                                        quickLeavePersonnelId = null
                                                                        addLeaveInitialFutureMode = false
                                                                        showAddLeaveDialog = true
                                                                    },
                                                                    onOpenScheduledLeaves = {
                                                                        showScheduledLeavesDialog = true
                                                                    },
                                                                    onOpenDirectoryCalendar = {
                                                                        showDirectoryCalendarDialog = true
                                                                    },
                                                                    onOpenFilterDialog = { showFilterSortDialog = true },
                                                                    onSelectPersonDetail = { selectedDetailPersonnelId = it },
                                                                    onSwipeDeleted = { deleted ->
                                                                        lastSwipeDeletedPerson = deleted
                                                                        swipeUndoTicket++
                                                                    }
                                                                )

                                                                Box(
                                                                    modifier = Modifier
                                                                        .weight(0.46f)
                                                                        .fillMaxHeight()
                                                                        .padding(
                                                                            top = topBarClearance + 12.dp,
                                                                            bottom = 16.dp,
                                                                            end = horizontalPadding
                                                                        )
                                                                        .testTag("dashboard_detail_pane")
                                                                ) {
                                                                    val panePerson = selectedDetailPerson
                                                                    if (panePerson != null) {
                                                                        val detailLeavesCount = remember(
                                                                            panePerson.id,
                                                                            panePerson.registrationNumber,
                                                                            allLeavesList
                                                                        ) {
                                                                            Personnel.findLeavesForPersonnel(panePerson, allLeavesList).size
                                                                        }
                                                                        PersonnelDetailScreen(
                                                                            personnel = panePerson,
                                                                            dutyThresholdDays = dutyThreshold,
                                                                            effectiveDaysSinceDuty = dutyReferenceMap[panePerson.id]?.daysSinceReference
                                                                                ?: panePerson.daysSinceDutyReturn,
                                                                            lastShortLeaveInfo = lastShortLeaveMap[panePerson.id],
                                                                            leaveRecordsCount = detailLeavesCount,
                                                                            isDarkMode = isDarkMode,
                                                                            animationsEnabled = isDynamicAnimationsEnabled,
                                                                            currentLang = currentLang,
                                                                            isReadOnly = isReadOnlyUser,
                                                                            onBack = { selectedDetailPersonnelId = null },
                                                                            onConfirmDuty = {
                                                                                viewModel.confirmReturnToDuty(panePerson.id)
                                                                                Toast.makeText(
                                                                                    context,
                                                                                    "${AppStrings.get("confirm_duty_btn", currentLang)}: ${formatRank(panePerson.rank, currentLang)} / ${panePerson.getLocalizedName(currentLang)}",
                                                                                    Toast.LENGTH_SHORT
                                                                                ).show()
                                                                            },
                                                                            onEdit = {
                                                                                personnelToEdit = panePerson
                                                                                showAddEditDialog = true
                                                                            },
                                                                            onDelete = {
                                                                                personnelToDelete = panePerson
                                                                            },
                                                                            onViewHistory = {
                                                                                personnelForHistory = panePerson
                                                                            },
                                                                            onExtendLeave = {
                                                                                personnelToExtend = panePerson
                                                                            },
                                                                            onQuickAddLeave = {
                                                                                if (!isReadOnlyUser) {
                                                                                    quickLeavePersonnelId = panePerson.id
                                                                                    addLeaveInitialFutureMode = false
                                                                                    showAddLeaveDialog = true
                                                                                }
                                                                            },
                                                                            upcomingScheduledLeaves = upcomingScheduledLeavesMap[panePerson.id].orEmpty(),
                                                                            onScheduleFutureLeave = {
                                                                                if (!isReadOnlyUser) {
                                                                                    quickLeavePersonnelId = panePerson.id
                                                                                    addLeaveInitialFutureMode = true
                                                                                    showAddLeaveDialog = true
                                                                                }
                                                                            },
                                                                            onConfirmScheduledLeave = { leave ->
                                                                                if (!isReadOnlyUser) {
                                                                                    viewModel.confirmScheduledLeaveAndStartOfficialCount(leave)
                                                                                    Toast.makeText(
                                                                                        context,
                                                                                        AppStrings.get("scheduled_leave_confirmed_toast", currentLang),
                                                                                        Toast.LENGTH_SHORT
                                                                                    ).show()
                                                                                }
                                                                            },
                                                                            topClearance = 0.dp,
                                                                            bottomClearance = 16.dp,
                                                                            respectStatusBarInset = false,
                                                                            isSplitPane = true
                                                                        )
                                                                    } else {
                                                                        DashboardDetailPlaceholderCard(
                                                                            isDarkMode = isDarkMode,
                                                                            currentLang = currentLang
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        } else {
                                                            DashboardListPane(
                                                                modifier = Modifier.widthIn(max = contentMaxWidth),
                                                                context = context,
                                                                viewModel = viewModel,
                                                                listState = dashboardListState,
                                                                contentPadding = sheetContentPadding,
                                                                bottomSpacerHeight = bottomListSpacer,
                                                                personnelList = personnelList,
                                                                allPersonnelList = allPersonnelList,
                                                                allLeavesList = allLeavesList,
                                                                allPermanenceAssignments = allPermanenceAssignments,
                                                                dutyReferenceMap = dutyReferenceMap,
                                                                lastShortLeaveMap = lastShortLeaveMap,
                                                                upcomingScheduledLeavesMap = upcomingScheduledLeavesMap,
                                                                stats = stats,
                                                                notificationsCount = notificationsCount,
                                                                searchQuery = searchQuery,
                                                                recentSearches = recentSearches,
                                                                selectedRank = selectedRank,
                                                                selectedStatus = selectedStatus,
                                                                currentSort = currentSort,
                                                                dutyThreshold = dutyThreshold,
                                                                todayMillis = todayMillis,
                                                                resumeRefreshCount = resumeRefreshCount,
                                                                cloudSyncState = cloudSyncState,
                                                                currentLang = currentLang,
                                                                isDarkMode = isDarkMode,
                                                                isDynamicAnimationsEnabled = isDynamicAnimationsEnabled,
                                                                isReadOnlyUser = isReadOnlyUser,
                                                                greetingUserName = dashboardGreetingName,
                                                                accountPhotoUrl = firebaseUserPhotoUrl,
                                                                resolvedUserPersonnel = homeUserPersonnel,
                                                                canChangeLinkedPersonnel = canChangeHomeLinkedPersonnel,
                                                                onSelectLinkedPersonnel = onOpenHomePersonaPicker,
                                                                onOpenAccountProfile = {
                                                                    pendingOpenAccountHub = true
                                                                    selectedNavPage = AppNavPage.SETTINGS
                                                                },
                                                                onNavigatePage = { selectedNavPage = it },
                                                                onOpenNotifications = {
                                                                    if (selectedNavPage != AppNavPage.NOTIFICATIONS) {
                                                                        previousNavPage = selectedNavPage
                                                                    }
                                                                    selectedNavPage = AppNavPage.NOTIFICATIONS
                                                                },
                                                                onOpenAddPersonnel = {
                                                                    personnelToEdit = null
                                                                    showAddEditDialog = true
                                                                },
                                                                onOpenAddLeave = {
                                                                    quickLeavePersonnelId = null
                                                                    addLeaveInitialFutureMode = false
                                                                    showAddLeaveDialog = true
                                                                },
                                                                onOpenScheduledLeaves = {
                                                                    showScheduledLeavesDialog = true
                                                                },
                                                                onOpenDirectoryCalendar = {
                                                                    showDirectoryCalendarDialog = true
                                                                },
                                                                onOpenFilterDialog = { showFilterSortDialog = true },
                                                                onSelectPersonDetail = { selectedDetailPersonnelId = it },
                                                                onSwipeDeleted = { deleted ->
                                                                    lastSwipeDeletedPerson = deleted
                                                                    swipeUndoTicket++
                                                                }
                                                            )
                                                        }
                                                    }
                                                    AppNavPage.RECORDS -> {
                                                        val activeFilterCount = (if (selectedStatus != "ALL") 1 else 0) +
                                                            (if (selectedRank != "ALL") 1 else 0) +
                                                            (if (currentSort != SortOption.RETURN_SOON) 1 else 0)
                                                        val chunkedPersonnel = remember(personnelList) { personnelList.chunked(2) }
                                                        var isRecordsMoreExpanded by rememberSaveable { mutableStateOf(false) }
                                                        val effectiveRecordsDark = effectiveContainerDark

                                                        Box(
                                                            modifier = Modifier.fillMaxSize(),
                                                            contentAlignment = Alignment.TopCenter
                                                        ) {
                                                            LazyColumn(
                                                                state = recordsListState,
                                                                modifier = Modifier
                                                                    .fillMaxSize()
                                                                    .widthIn(max = contentMaxWidth)
                                                                    .testTag("records_lazy_column"),
                                                                contentPadding = PaddingValues(
                                                                    start = horizontalPadding,
                                                                    end = horizontalPadding,
                                                                    top = topBarClearance + 10.dp,
                                                                    bottom = 14.dp
                                                                ),
                                                                verticalArrangement = Arrangement.spacedBy(14.dp)
                                                            ) {
                                                                item {
                                                                    PersonnelCategoryQuickRow(
                                                                        selectedStatus = selectedStatus,
                                                                        isMoreExpanded = isRecordsMoreExpanded,
                                                                        isDarkMode = isDarkMode,
                                                                        currentLang = currentLang,
                                                                        onSelectStatus = { statusKey ->
                                                                            viewModel.selectedStatus.value = statusKey
                                                                            if (statusKey == "ALL" || statusKey == "ON_DUTY" || statusKey == "AT_HOME") {
                                                                                isRecordsMoreExpanded = false
                                                                            }
                                                                        },
                                                                        onToggleMore = {
                                                                            isRecordsMoreExpanded = !isRecordsMoreExpanded
                                                                        }
                                                                    )
                                                                }

                                                                if (isRecordsMoreExpanded ||
                                                                    (selectedStatus != "ALL" && selectedStatus != "ON_DUTY" && selectedStatus != "AT_HOME")
                                                                ) {
                                                                    item {
                                                                        val secondaryFilters = remember(stats, currentLang) {
                                                                            listOf(
                                                                                Triple("SCHEDULED_FUTURE", stripLeadingEmojiPrefix(AppStrings.get("filter_scheduled_future", currentLang)) to Icons.Default.Schedule, stats.scheduledUpcoming to PurpleAccent),
                                                                                Triple("ELIGIBLE", stripLeadingEmojiPrefix(AppStrings.get("status_eligible", currentLang)) to Icons.Default.Star, stats.eligible to AmberWarning),
                                                                                Triple("RETURNING_TODAY", stripLeadingEmojiPrefix(AppStrings.get("status_returning_today", currentLang)) to Icons.Default.NotificationsActive, stats.returningToday to AmberWarning),
                                                                                Triple("OVERDUE", stripLeadingEmojiPrefix(AppStrings.get("status_overdue", currentLang)) to Icons.Default.Warning, stats.overdue to RedDanger)
                                                                            )
                                                                        }
                                                                        Row(
                                                                            modifier = Modifier
                                                                                .fillMaxWidth()
                                                                                .horizontalScroll(rememberScrollState()),
                                                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                                            verticalAlignment = Alignment.CenterVertically
                                                                        ) {
                                                                            secondaryFilters.forEach { (statusKey, labelAndIcon, countAndAccent) ->
                                                                                val (labelText, iconVec) = labelAndIcon
                                                                                val (countVal, chipAccent) = countAndAccent
                                                                                val isChipSelected = selectedStatus == statusKey
                                                                                Surface(
                                                                                    onClick = { viewModel.selectedStatus.value = statusKey },
                                                                                    shape = CircleShape,
                                                                                    color = if (isChipSelected) {
                                                                                        chipAccent.copy(alpha = if (effectiveRecordsDark) 0.24f else 0.14f)
                                                                                    } else if (effectiveRecordsDark) {
                                                                                        Color(0xFF172135)
                                                                                    } else {
                                                                                        Color.White
                                                                                    },
                                                                                    border = BorderStroke(
                                                                                        width = if (isChipSelected) 1.4.dp else 1.dp,
                                                                                        color = if (isChipSelected) chipAccent else if (effectiveRecordsDark) Color(0xFF24324B) else Color(0xFFE7ECF5)
                                                                                    ),
                                                                                    modifier = Modifier
                                                                                        .defaultMinSize(minHeight = 42.dp)
                                                                                        .testTag("records_quick_filter_$statusKey")
                                                                                ) {
                                                                                    Row(
                                                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                                                    ) {
                                                                                        Icon(
                                                                                            imageVector = iconVec,
                                                                                            contentDescription = null,
                                                                                            tint = chipAccent,
                                                                                            modifier = Modifier.size(15.dp)
                                                                                        )
                                                                                        Text(
                                                                                            text = "$labelText ($countVal)",
                                                                                            fontSize = 11.5.sp,
                                                                                            fontWeight = if (isChipSelected) FontWeight.Bold else FontWeight.Medium,
                                                                                            color = if (effectiveRecordsDark) Color.White else Color(0xFF1F2937),
                                                                                            maxLines = 1
                                                                                        )
                                                                                    }
                                                                                }
                                                                            }

                                                                            Surface(
                                                                                onClick = { showFilterSortDialog = true },
                                                                                shape = CircleShape,
                                                                                color = if (effectiveRecordsDark) Color(0xFF172135) else Color.White,
                                                                                border = BorderStroke(
                                                                                    width = 1.dp,
                                                                                    color = if (activeFilterCount > 0) Color(0xFF7467C9) else if (effectiveRecordsDark) Color(0xFF24324B) else Color(0xFFE7ECF5)
                                                                                ),
                                                                                modifier = Modifier
                                                                                    .defaultMinSize(minHeight = 42.dp)
                                                                                    .testTag("filter_sort_dialog_button_records_more")
                                                                            ) {
                                                                                Row(
                                                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                                                ) {
                                                                                    Icon(
                                                                                        imageVector = Icons.Default.FilterList,
                                                                                        contentDescription = null,
                                                                                        tint = Color(0xFF7467C9),
                                                                                        modifier = Modifier.size(15.dp)
                                                                                    )
                                                                                    Text(
                                                                                        text = if (activeFilterCount > 0) {
                                                                                            "${AppStrings.get("filter_sort_btn", currentLang)} ($activeFilterCount)"
                                                                                        } else {
                                                                                            AppStrings.get("filter_sort_btn", currentLang)
                                                                                        },
                                                                                        fontSize = 11.5.sp,
                                                                                        fontWeight = FontWeight.SemiBold,
                                                                                        color = if (effectiveRecordsDark) Color.White else Color(0xFF1F2937),
                                                                                        maxLines = 1
                                                                                    )
                                                                                }
                                                                            }

                                                                            if (!isReadOnlyUser) {
                                                                                Surface(
                                                                                    onClick = { showTrashBinDialog = true },
                                                                                    shape = CircleShape,
                                                                                    color = if (effectiveRecordsDark) Color(0xFF172135) else Color.White,
                                                                                    border = BorderStroke(
                                                                                        width = 1.dp,
                                                                                        color = CoralRedAccent.copy(alpha = if (trashedCount > 0) 0.7f else 0.35f)
                                                                                    ),
                                                                                    modifier = Modifier
                                                                                        .defaultMinSize(minHeight = 42.dp)
                                                                                        .testTag("records_trash_bin_button")
                                                                                ) {
                                                                                    Row(
                                                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                                                    ) {
                                                                                        Icon(
                                                                                            imageVector = Icons.Default.DeleteSweep,
                                                                                            contentDescription = AppStrings.get("trash_bin_title", currentLang),
                                                                                            tint = CoralRedAccent,
                                                                                            modifier = Modifier.size(15.dp)
                                                                                        )
                                                                                        Text(
                                                                                            text = if (trashedCount > 0) {
                                                                                                "${AppStrings.get("trash_bin_title", currentLang)} ($trashedCount)"
                                                                                            } else {
                                                                                                AppStrings.get("trash_bin_title", currentLang)
                                                                                            },
                                                                                            fontSize = 11.5.sp,
                                                                                            fontWeight = FontWeight.SemiBold,
                                                                                            color = CoralRedAccent,
                                                                                            maxLines = 1
                                                                                        )
                                                                                    }
                                                                                }
                                                                            }
                                                                        }
                                                                    }
                                                                }

                                                                item {
                                                                    if (isRecordsSearchExpanded || searchQuery.isNotBlank()) {
                                                                        DashboardPillSearchBar(
                                                                            searchQuery = searchQuery,
                                                                            onSearchQueryChange = {
                                                                                viewModel.searchQuery.value = it
                                                                                if (it.trim().length >= 3) {
                                                                                    viewModel.addRecentSearch(it)
                                                                                }
                                                                            },
                                                                            onSubmitSearch = {
                                                                                if (searchQuery.isNotBlank()) {
                                                                                    viewModel.addRecentSearch(searchQuery)
                                                                                }
                                                                            },
                                                                            onOpenFilter = { showFilterSortDialog = true },
                                                                            recentSearches = recentSearches,
                                                                            onSelectRecentSearch = { queryItem ->
                                                                                viewModel.searchQuery.value = queryItem
                                                                                viewModel.addRecentSearch(queryItem)
                                                                            },
                                                                            onRemoveRecentSearch = { queryItem ->
                                                                                viewModel.removeRecentSearch(queryItem)
                                                                            },
                                                                            onClearRecentSearches = {
                                                                                viewModel.clearRecentSearches()
                                                                            },
                                                                            activeFilterCount = activeFilterCount,
                                                                            isDarkMode = isDarkMode,
                                                                            currentLang = currentLang,
                                                                            searchFieldTestTag = "search_field_records",
                                                                            filterButtonTestTag = "filter_sort_dialog_button_records"
                                                                        )
                                                                    } else {
                                                                        val sectionTextPrimary = activeThemePreset?.textPrimary
                                                                            ?: if (effectiveRecordsDark) Color.White else Color(0xFF111827)
                                                                        val lavenderAccent = if (effectiveRecordsDark) Color(0xFFA5B4FC) else Color(0xFF6F63C8)
                                                                        Row(
                                                                            modifier = Modifier
                                                                                .fillMaxWidth()
                                                                                .padding(horizontal = 2.dp),
                                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                                            verticalAlignment = Alignment.CenterVertically
                                                                        ) {
                                                                            Row(
                                                                                verticalAlignment = Alignment.CenterVertically,
                                                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                                                modifier = Modifier.weight(1f)
                                                                            ) {
                                                                                Text(
                                                                                    text = AppStrings.get("personnel_list_title", currentLang),
                                                                                    fontSize = 18.sp,
                                                                                    fontWeight = FontWeight.ExtraBold,
                                                                                    color = sectionTextPrimary,
                                                                                    maxLines = 1,
                                                                                    overflow = TextOverflow.Ellipsis,
                                                                                    modifier = Modifier.weight(1f, fill = false)
                                                                                )
                                                                                Box(
                                                                                    modifier = Modifier
                                                                                        .background(
                                                                                            color = lavenderAccent.copy(alpha = if (effectiveRecordsDark) 0.18f else 0.12f),
                                                                                            shape = CircleShape
                                                                                        )
                                                                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                                                                ) {
                                                                                    Text(
                                                                                        text = "${personnelList.size}",
                                                                                        fontSize = 11.sp,
                                                                                        fontWeight = FontWeight.Bold,
                                                                                        color = lavenderAccent
                                                                                    )
                                                                                }
                                                                            }

                                                                            Row(
                                                                                verticalAlignment = Alignment.CenterVertically,
                                                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                                            ) {
                                                                                Box(
                                                                                    modifier = Modifier
                                                                                        .defaultMinSize(minHeight = 48.dp)
                                                                                        .clip(RoundedCornerShape(12.dp))
                                                                                        .clickable {
                                                                                            if (selectedStatus != "ALL" ||
                                                                                                selectedRank != "ALL" ||
                                                                                                searchQuery.isNotBlank() ||
                                                                                                currentSort != SortOption.RETURN_SOON
                                                                                            ) {
                                                                                                viewModel.searchQuery.value = ""
                                                                                                viewModel.selectedStatus.value = "ALL"
                                                                                                viewModel.selectedRank.value = "ALL"
                                                                                                viewModel.sortOption.value = SortOption.RETURN_SOON
                                                                                                isRecordsMoreExpanded = false
                                                                                            } else {
                                                                                                showFilterSortDialog = true
                                                                                            }
                                                                                        }
                                                                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                                                                        .testTag("records_see_all_button"),
                                                                                    contentAlignment = Alignment.Center
                                                                                ) {
                                                                                    Text(
                                                                                        text = AppStrings.get("see_all_btn", currentLang),
                                                                                        fontSize = 13.sp,
                                                                                        fontWeight = FontWeight.SemiBold,
                                                                                        color = lavenderAccent,
                                                                                        maxLines = 1
                                                                                    )
                                                                                }

                                                                                PersonnelViewModeHeaderButton(
                                                                                    currentMode = personnelViewMode,
                                                                                    isDarkMode = isDarkMode,
                                                                                    currentLang = currentLang,
                                                                                    onClick = {
                                                                                        val modes = PersonnelViewMode.entries
                                                                                        val nextMode = modes[(modes.indexOf(personnelViewMode) + 1) % modes.size]
                                                                                        viewModel.setPersonnelViewMode(nextMode)
                                                                                    }
                                                                                )

                                                                                DirectoryCalendarHeaderButton(
                                                                                    isDarkMode = isDarkMode,
                                                                                    currentLang = currentLang,
                                                                                    onClick = { showDirectoryCalendarDialog = true }
                                                                                )
                                                                            }
                                                                        }
                                                                    }
                                                                }

                                                                if (personnelList.isEmpty()) {
                                                                    item {
                                                                        if (shouldShowCloudShimmer(
                                                                                isDataEmpty = allPersonnelList.isEmpty(),
                                                                                cloudSyncState = cloudSyncState
                                                                            )
                                                                        ) {
                                                                            PersonnelCardSkeletonList(
                                                                                count = 5,
                                                                                isDark = effectiveRecordsDark,
                                                                                cloudSyncState = cloudSyncState,
                                                                                currentLang = currentLang,
                                                                                animationsEnabled = isDynamicAnimationsEnabled,
                                                                                onRetry = { viewModel.triggerManualCloudSync() },
                                                                                testTag = "records_shimmer_skeleton"
                                                                            )
                                                                        } else {
                                                                            val emptyAccent = if (effectiveRecordsDark) Color(0xFFA5B4FC) else Color(0xFF7467C9)
                                                                            Surface(
                                                                            shape = RoundedCornerShape(20.dp),
                                                                            color = if (effectiveRecordsDark) Color(0xFF151E30) else Color.White,
                                                                            border = BorderStroke(
                                                                                1.dp,
                                                                                if (effectiveRecordsDark) Color(0xFF24324B) else Color(0xFFECEEF6)
                                                                            ),
                                                                            modifier = Modifier.fillMaxWidth()
                                                                        ) {
                                                                            Column(
                                                                                modifier = Modifier.padding(32.dp),
                                                                                horizontalAlignment = Alignment.CenterHorizontally
                                                                            ) {
                                                                                Box(
                                                                                    modifier = Modifier
                                                                                        .size(64.dp)
                                                                                        .background(
                                                                                            color = emptyAccent.copy(alpha = if (effectiveRecordsDark) 0.20f else 0.12f),
                                                                                            shape = CircleShape
                                                                                        ),
                                                                                    contentAlignment = Alignment.Center
                                                                                ) {
                                                                                    Icon(
                                                                                        imageVector = Icons.Default.FilterList,
                                                                                        contentDescription = null,
                                                                                        tint = emptyAccent,
                                                                                        modifier = Modifier.size(30.dp)
                                                                                    )
                                                                                }
                                                                                Spacer(modifier = Modifier.height(14.dp))
                                                                                Text(
                                                                                    text = AppStrings.get("no_results", currentLang),
                                                                                    style = MaterialTheme.typography.titleMedium,
                                                                                    fontWeight = FontWeight.ExtraBold,
                                                                                    color = MaterialTheme.colorScheme.onSurface
                                                                                )
                                                                                Spacer(modifier = Modifier.height(4.dp))
                                                                                Text(
                                                                                    text = AppStrings.get("no_results_desc", currentLang),
                                                                                    style = MaterialTheme.typography.bodySmall,
                                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                                    textAlign = TextAlign.Center
                                                                                )
                                                                                if (activeFilterCount > 0 || searchQuery.isNotBlank()) {
                                                                                    Spacer(modifier = Modifier.height(14.dp))
                                                                                    Surface(
                                                                                        onClick = {
                                                                                            viewModel.searchQuery.value = ""
                                                                                            viewModel.selectedStatus.value = "ALL"
                                                                                            viewModel.selectedRank.value = "ALL"
                                                                                            viewModel.sortOption.value = SortOption.RETURN_SOON
                                                                                        },
                                                                                        shape = CircleShape,
                                                                                        color = emptyAccent,
                                                                                        modifier = Modifier
                                                                                            .defaultMinSize(minHeight = 48.dp)
                                                                                            .testTag("records_empty_reset_btn")
                                                                                    ) {
                                                                                        Row(
                                                                                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                                                                            verticalAlignment = Alignment.CenterVertically,
                                                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                                                        ) {
                                                                                            Icon(
                                                                                                imageVector = Icons.Default.Refresh,
                                                                                                contentDescription = null,
                                                                                                tint = Color.White,
                                                                                                modifier = Modifier.size(16.dp)
                                                                                            )
                                                                                            Text(
                                                                                                text = AppStrings.get("reset_filters", currentLang),
                                                                                                fontSize = 12.5.sp,
                                                                                                fontWeight = FontWeight.Bold,
                                                                                                color = Color.White
                                                                                            )
                                                                                        }
                                                                                    }
                                                                                }
                                                                            }
                                                                        }
                                                                        }
                                                                    }
                                                                } else if (personnelViewMode == PersonnelViewMode.GRID) {
                                                                    items(
                                                                        items = chunkedPersonnel,
                                                                        key = { pair -> "grid-${pair.joinToString("-") { it.id.toString() }}" },
                                                                        contentType = { "personnel_grid_row" }
                                                                    ) { rowItems ->
                                                                        Row(
                                                                            modifier = Modifier
                                                                                .fillMaxWidth()
                                                                                .height(IntrinsicSize.Max)
                                                                                .animateItem(
                                                                                    placementSpec = if (isDynamicAnimationsEnabled) {
                                                                                        spring(
                                                                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                                                                            stiffness = 380f,
                                                                                            visibilityThreshold = IntOffset.VisibilityThreshold
                                                                                        )
                                                                                    } else null
                                                                                ),
                                                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                                        ) {
                                                                            for (person in rowItems) {
                                                                                androidx.compose.runtime.key(person.id) {
                                                                                    PersonnelGridCard(
                                                                                        personnel = person,
                                                                                        dutyThresholdDays = dutyThreshold,
                                                                                        onOpenDetails = {
                                                                                            selectedDetailPersonnelId = person.id
                                                                                        },
                                                                                        onPrimaryAction = {
                                                                                            if (!isReadOnlyUser && person.status == LeaveStatus.ON_DUTY) {
                                                                                                quickLeavePersonnelId = person.id
                                                                                                addLeaveInitialFutureMode = false
                                                                                                showAddLeaveDialog = true
                                                                                            } else {
                                                                                                selectedDetailPersonnelId = person.id
                                                                                            }
                                                                                        },
                                                                                        modifier = Modifier
                                                                                            .weight(1f)
                                                                                            .fillMaxHeight(),
                                                                                        isDarkMode = isDarkMode,
                                                                                        animationsEnabled = isDynamicAnimationsEnabled,
                                                                                        currentLang = currentLang,
                                                                                        effectiveDaysSinceDuty = dutyReferenceMap[person.id]?.daysSinceReference
                                                                                            ?: person.daysSinceDutyReturn,
                                                                                        onTogglePin = {
                                                                                            val willPin = !person.isPinned
                                                                                            viewModel.togglePinPersonnel(person)
                                                                                            if (willPin && recordsListState.firstVisibleItemIndex > 2) {
                                                                                                scope.launch { recordsListState.animateScrollToItem(2) }
                                                                                            }
                                                                                        },
                                                                                        onSwipeDelete = {
                                                                                            viewModel.deletePersonnel(person)
                                                                                            lastSwipeDeletedPerson = person
                                                                                            swipeUndoTicket++
                                                                                        },
                                                                                        isReadOnly = isReadOnlyUser
                                                                                    )
                                                                                }
                                                                            }
                                                                            if (rowItems.size == 1) {
                                                                                Spacer(modifier = Modifier.weight(1f))
                                                                            }
                                                                        }
                                                                    }
                                                                } else {
                                                                    items(
                                                                        items = personnelList,
                                                                        key = { person -> "${personnelViewMode.code}-${person.id}" },
                                                                        contentType = { personnelViewMode.code }
                                                                    ) { person ->
                                                                        val effectiveDays = dutyReferenceMap[person.id]?.daysSinceReference
                                                                            ?: person.daysSinceDutyReturn
                                                                        val shortLeaveInfo = lastShortLeaveMap[person.id]
                                                                        val itemModifier = Modifier.animateItem(
                                                                            placementSpec = if (isDynamicAnimationsEnabled) {
                                                                                spring(
                                                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                                                    stiffness = 380f,
                                                                                    visibilityThreshold = IntOffset.VisibilityThreshold
                                                                                )
                                                                            } else null
                                                                        )
                                                                        val openDetail: () -> Unit = {
                                                                            selectedDetailPersonnelId = person.id
                                                                        }
                                                                        val primaryAction: () -> Unit = {
                                                                            if (!isReadOnlyUser && person.status == LeaveStatus.ON_DUTY) {
                                                                                quickLeavePersonnelId = person.id
                                                                                addLeaveInitialFutureMode = false
                                                                                showAddLeaveDialog = true
                                                                            } else {
                                                                                selectedDetailPersonnelId = person.id
                                                                            }
                                                                        }
                                                                        val togglePin: () -> Unit = {
                                                                            val willPin = !person.isPinned
                                                                            viewModel.togglePinPersonnel(person)
                                                                            if (willPin && recordsListState.firstVisibleItemIndex > 2) {
                                                                                scope.launch { recordsListState.animateScrollToItem(2) }
                                                                            }
                                                                        }
                                                                        val swipeDelete: () -> Unit = {
                                                                            viewModel.deletePersonnel(person)
                                                                            lastSwipeDeletedPerson = person
                                                                            swipeUndoTicket++
                                                                        }

                                                                        when (personnelViewMode) {
                                                                            PersonnelViewMode.DETAILED_CARDS -> PersonnelCard(
                                                                                personnel = person,
                                                                                dutyThresholdDays = dutyThreshold,
                                                                                onOpenDetails = openDetail,
                                                                                modifier = itemModifier,
                                                                                isDarkMode = isDarkMode,
                                                                                animationsEnabled = isDynamicAnimationsEnabled,
                                                                                currentLang = currentLang,
                                                                                effectiveDaysSinceDuty = effectiveDays,
                                                                                lastShortLeaveInfo = shortLeaveInfo,
                                                                                upcomingScheduledLeaves = upcomingScheduledLeavesMap[person.id].orEmpty(),
                                                                                onTogglePin = togglePin,
                                                                                onSwipeDelete = swipeDelete,
                                                                                isReadOnly = isReadOnlyUser
                                                                            )
                                                                            PersonnelViewMode.GLASS_EXECUTIVE -> PersonnelLuxuryGlassCard(
                                                                                personnel = person,
                                                                                dutyThresholdDays = dutyThreshold,
                                                                                onOpenDetails = openDetail,
                                                                                onPrimaryAction = primaryAction,
                                                                                modifier = itemModifier,
                                                                                isDarkMode = isDarkMode,
                                                                                animationsEnabled = isDynamicAnimationsEnabled,
                                                                                currentLang = currentLang,
                                                                                effectiveDaysSinceDuty = effectiveDays,
                                                                                lastShortLeaveInfo = shortLeaveInfo,
                                                                                onTogglePin = togglePin,
                                                                                onSwipeDelete = swipeDelete,
                                                                                isReadOnly = isReadOnlyUser
                                                                            )
                                                                            PersonnelViewMode.COMPACT_LIST -> PersonnelCompactRowCard(
                                                                                personnel = person,
                                                                                dutyThresholdDays = dutyThreshold,
                                                                                onOpenDetails = openDetail,
                                                                                onPrimaryAction = primaryAction,
                                                                                modifier = itemModifier,
                                                                                isDarkMode = isDarkMode,
                                                                                animationsEnabled = isDynamicAnimationsEnabled,
                                                                                currentLang = currentLang,
                                                                                effectiveDaysSinceDuty = effectiveDays,
                                                                                onTogglePin = togglePin,
                                                                                onSwipeDelete = swipeDelete,
                                                                                isReadOnly = isReadOnlyUser
                                                                            )
                                                                            PersonnelViewMode.TIMELINE_ROSTER -> PersonnelTimelineReadinessCard(
                                                                                personnel = person,
                                                                                dutyThresholdDays = dutyThreshold,
                                                                                onOpenDetails = openDetail,
                                                                                onPrimaryAction = primaryAction,
                                                                                modifier = itemModifier,
                                                                                isDarkMode = isDarkMode,
                                                                                animationsEnabled = isDynamicAnimationsEnabled,
                                                                                currentLang = currentLang,
                                                                                effectiveDaysSinceDuty = effectiveDays,
                                                                                lastShortLeaveInfo = shortLeaveInfo,
                                                                                onTogglePin = togglePin,
                                                                                onSwipeDelete = swipeDelete,
                                                                                isReadOnly = isReadOnlyUser
                                                                            )
                                                                            PersonnelViewMode.GRID -> Unit
                                                                        }
                                                                    }
                                                                }

                                                                item {
                                                                    Spacer(modifier = Modifier.height(bottomListSpacer))
                                                                }
                                                            }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                        }

                        val isAddFabVisible = !showFullScreenDetail && selectedNavPage == AppNavPage.RECORDS && !isReadOnlyUser
                        val undoBannerBottomOffset = bottomDockClearance + if (isAddFabVisible) 80.dp else 14.dp
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !isReadOnlyUser && lastSwipeDeletedPerson != null,
                            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f),
                            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.92f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 14.dp,
                                    bottom = undoBannerBottomOffset
                                )
                        ) {
                            lastSwipeDeletedPerson?.let { deletedPerson ->
                                Box(
                                    modifier = Modifier
                                        .widthIn(max = 520.dp)
                                        .fillMaxWidth()
                                        .liquidGlassDialogShell(
                                            shape = RoundedCornerShape(20.dp),
                                            cornerRadius = 20.dp,
                                            elevation = 14.dp,
                                            isDark = isDarkMode,
                                            primaryAccent = CoralRedAccent,
                                            secondaryAccent = EmeraldSuccess
                                        )
                                        .testTag("swipe_delete_undo_banner")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .liquidGlassPanel(
                                                        shape = CircleShape,
                                                        cornerRadius = 17.dp,
                                                        isDark = isDarkMode,
                                                        accent = CoralRedAccent,
                                                        isSelected = true
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteSweep,
                                                    contentDescription = null,
                                                    tint = CoralRedAccent,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Text(
                                                text = "${deletedPerson.getLocalizedName(currentLang)} — ${AppStrings.get("trash_moved_toast", currentLang)}",
                                                color = if (isDarkMode) Color.White else Color(0xFF0F172A),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .liquidGlassPanel(
                                                        shape = CircleShape,
                                                        cornerRadius = 24.dp,
                                                        isDark = isDarkMode,
                                                        accent = EmeraldSuccess,
                                                        isSelected = true
                                                    )
                                                    .clickable {
                                                        viewModel.restorePersonnelFromTrash(deletedPerson)
                                                        lastSwipeDeletedPerson = null
                                                        Toast.makeText(context, AppStrings.get("trash_restored_toast", currentLang), Toast.LENGTH_SHORT).show()
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                                    .testTag("swipe_delete_undo_button"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.Undo,
                                                        contentDescription = null,
                                                        tint = EmeraldSuccess,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = AppStrings.get("undo_short", currentLang),
                                                        color = EmeraldSuccess,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 11.5.sp
                                                    )
                                                }
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .liquidGlassPanel(
                                                        shape = CircleShape,
                                                        cornerRadius = 24.dp,
                                                        isDark = isDarkMode,
                                                        accent = VibrantCyan,
                                                        isSelected = false
                                                    )
                                                    .clickable {
                                                        lastSwipeDeletedPerson = null
                                                        showTrashBinDialog = true
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                                    .testTag("swipe_delete_open_trash_button"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = AppStrings.get("trash_bin_title", currentLang),
                                                    color = if (isDarkMode) CyanGlow else RoyalBlueAccent,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    DashboardDialogsHost(
        context = context,
        viewModel = viewModel,
        isReadOnlyUser = isReadOnlyUser,
        isDarkMode = isDarkMode,
        isDynamicAnimationsEnabled = isDynamicAnimationsEnabled,
        isNoScreenshotEnabled = isNoScreenshotEnabled,
        effectiveNoScreenshot = effectiveNoScreenshot,
        currentLang = currentLang,
        allPersonnelList = allPersonnelList,
        allLeavesList = allLeavesList,
        trashedPersonnel = trashedPersonnel,
        uniqueRanks = uniqueRanks,
        stats = stats,
        currentSort = currentSort,
        selectedStatus = selectedStatus,
        selectedRank = selectedRank,
        appUpdateState = appUpdateState,
        showUpdateDialog = showUpdateDialog,
        cloudSelectionPersonnel = cloudSelectionPersonnel,
        isCloudSelectionLoading = isCloudSelectionLoading,
        cloudSelectionError = cloudSelectionError,
        selectedUserPersonnelIdState = selectedUserPersonnelIdState,
        showAddEditDialog = showAddEditDialog,
        personnelToEdit = personnelToEdit,
        onDismissAddEditDialog = {
            showAddEditDialog = false
            personnelToEdit = null
        },
        showAddLeaveDialog = showAddLeaveDialog,
        quickLeavePersonnelId = quickLeavePersonnelId,
        onDismissAddLeaveDialog = {
            showAddLeaveDialog = false
            addLeaveInitialFutureMode = false
            quickLeavePersonnelId = null
        },
        onOpenAddPersonnelFromLeave = {
            personnelToEdit = null
            showAddEditDialog = true
        },
        onRequestExtendFromLeave = { target ->
            showAddLeaveDialog = false
            addLeaveInitialFutureMode = false
            quickLeavePersonnelId = null
            personnelToExtend = target
        },
        personnelForHistory = personnelForHistory,
        onDismissHistory = { personnelForHistory = null },
        onOpenExtendRecordFromHistory = { historyRecordToExtend = it },
        personnelToExtend = personnelToExtend,
        onDismissExtendPersonnel = { personnelToExtend = null },
        historyRecordToExtend = historyRecordToExtend,
        onDismissExtendHistoryRecord = { historyRecordToExtend = null },
        personnelToDelete = personnelToDelete,
        onDismissDeletePersonnel = { personnelToDelete = null },
        showFilterSortDialog = showFilterSortDialog,
        onDismissFilterSortDialog = { showFilterSortDialog = false },
        showDeveloperDialog = showDeveloperDialog,
        onDismissDeveloperDialog = { showDeveloperDialog = false },
        showExportDialog = showExportDialog,
        onDismissExportDialog = { showExportDialog = false },
        showResetConfirmDialog = showResetConfirmDialog,
        onDismissResetConfirmDialog = { showResetConfirmDialog = false },
        showTrashBinDialog = showTrashBinDialog,
        onDismissTrashBinDialog = { showTrashBinDialog = false },
        showUserPersonaPickerDialog = showUserPersonaPickerDialog,
        onDismissUserPersonaPickerDialog = { showUserPersonaPickerDialog = false },
        allPermanenceAssignments = allPermanenceAssignments,
        addLeaveInitialFutureMode = addLeaveInitialFutureMode,
        showScheduledLeavesDialog = showScheduledLeavesDialog,
        upcomingScheduledLeavesMap = upcomingScheduledLeavesMap,
        onDismissScheduledLeavesDialog = { showScheduledLeavesDialog = false },
        onSelectPersonFromScheduledLeaves = { pid -> selectedDetailPersonnelId = pid },
        onOpenScheduleFutureLeaveFromList = {
            quickLeavePersonnelId = null
            addLeaveInitialFutureMode = true
            showAddLeaveDialog = true
        },
        showDirectoryCalendarDialog = showDirectoryCalendarDialog,
        initialCalendarPersonnel = if (isReadOnlyUser) selectedUserPersonnel else (adminOwnPersonnel ?: allPersonnelList.firstOrNull()),
        dutyThresholdDays = dutyThreshold,
        todayMillis = todayMillis,
        onDismissDirectoryCalendarDialog = { showDirectoryCalendarDialog = false },
        onSignOutUser = handleSwitchRole
    )
}
