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
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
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
import com.example.data.Personnel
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
import com.example.ui.components.PersonnelCard
import com.example.ui.components.SideNavigationDrawerContent
import com.example.ui.components.TopBarFadeToBlurOverlay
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
import com.example.ui.theme.KufiArabicBrandFontFamily
import com.example.ui.theme.LiquidGlassDefaults
import com.example.ui.theme.LiquidGlassLabHeaderButton
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.liquidGlassDialogShell
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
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
                return PersonnelViewModel(application) as T
            }
        }
    }
    private val openNotificationsSignal = mutableIntStateOf(0)
    private val openNotificationPersonnelId = mutableLongStateOf(-1L)
    private val openNotificationPermanence = mutableStateOf(false)

    private fun applyRobolectricTestRoleIfAny(targetIntent: Intent?) {
        if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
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
            viewModel.markNotificationKeyViewed(notifKey)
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
        // Enforce Maximum Security (No Screenshot) from very first frame when enabled or in User mode
        WindowSecurityHelper.applySecureFlag(this, viewModel.isNoScreenshotEnabled.value || viewModel.isReadOnlyUser)
        setContent {
            val themeMode by viewModel.currentThemeMode.collectAsState()
            val selectedThemeEngineId by viewModel.selectedThemeEngineId.collectAsState()
            val isLivingLuxuryMode by viewModel.isLivingLuxuryMode.collectAsState()
            val isDynamicAnimationsEnabled by viewModel.isDynamicAnimationsEnabled.collectAsState()
            val liquidGlassOptics by viewModel.liquidGlassOptics.collectAsState()
            val activeThemePreset = remember(selectedThemeEngineId) {
                com.example.ui.theme.ThemeEngine.findById(selectedThemeEngineId)
            }
            val isDarkTheme = activeThemePreset?.isDark ?: (themeMode == AppThemeMode.DARK)

            LaunchedEffect(isDarkTheme) {
                viewModel.isDarkMode.value = isDarkTheme
            }

            val currentLang by viewModel.currentLanguage.collectAsState()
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
    val currentAccessRole by viewModel.currentAccessRole.collectAsState()
    val signedInUserEmail by viewModel.signedInUserEmail.collectAsState()
    val isReadOnlyUser = currentAccessRole == AppAccessRole.USER

    var firebaseUserEmail by remember { mutableStateOf(UserAuthHelper.currentSignedInEmail()) }

    val isLocked by viewModel.isLocked.collectAsState()
    val currentThemeMode by viewModel.currentThemeMode.collectAsState()
    val selectedThemeEngineId by viewModel.selectedThemeEngineId.collectAsState()
    val activeThemePreset = com.example.ui.theme.LocalThemePreset.current
    val isBiometricEnabled by viewModel.isBiometricEnabled.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val dutyThreshold by viewModel.dutyThresholdDays.collectAsState()
    val lastUndo by viewModel.lastUndoAction.collectAsState()
    val currentLang by viewModel.currentLanguage.collectAsState()
    val isNoScreenshotEnabled by viewModel.isNoScreenshotEnabled.collectAsState()
    val effectiveNoScreenshot = isNoScreenshotEnabled || isReadOnlyUser
    val isFitToScreenEnabled by viewModel.isFitToScreenEnabled.collectAsState()
    val isDynamicAnimationsEnabled by viewModel.isDynamicAnimationsEnabled.collectAsState()

    DisposableEffect(Unit) {
        val firebaseAuth = UserAuthHelper.authInstanceOrNull()
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val email = auth.currentUser?.email
            firebaseUserEmail = email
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
        AuthPortalFlow(
            viewModel = viewModel,
            currentAccessRole = currentAccessRole,
            currentLang = currentLang,
            isDarkMode = isDarkMode,
            isDynamicAnimationsEnabled = isDynamicAnimationsEnabled,
            onFirebaseUserEmailChanged = { email ->
                firebaseUserEmail = email
                viewModel.updateSignedInUserEmail(email)
            }
        )
        return
    }

    val handleSwitchRole: () -> Unit = {
        viewModel.logoutAccessRole()
        firebaseUserEmail = null
        if (UserAuthHelper.isSignedIn()) {
            UserAuthHelper.signOut(
                credentialManager = credentialManager,
                scope = authScope,
                onSignOutComplete = {
                    firebaseUserEmail = null
                }
            )
        }
    }

    val selectedUserPersonnelIdState by viewModel.selectedUserPersonnelId.collectAsState()
    val personnelList by viewModel.filteredPersonnel.collectAsState()
    val allPersonnelList by viewModel.allPersonnel.collectAsState()
    val allLeavesList by viewModel.allLeaves.collectAsState()
    val dutyReferenceMap by viewModel.dutyReferenceMap.collectAsState()
    val lastShortLeaveMap by viewModel.lastShortLeaveMap.collectAsState()
    val stats by viewModel.stats.collectAsState()
    val uniqueRanks by viewModel.uniqueRanks.collectAsState()

    val searchQuery by viewModel.searchQuery.collectAsState()
    val recentSearches by viewModel.recentSearches.collectAsState()
    val selectedRank by viewModel.selectedRank.collectAsState()
    val selectedStatus by viewModel.selectedStatus.collectAsState()
    val currentSort by viewModel.sortOption.collectAsState()

    val notificationsList by viewModel.notifications.collectAsState()
    val notificationsCount = notificationsList.size
    val todayMillis by viewModel.todayMillis.collectAsState()
    val cloudSyncState by viewModel.cloudSyncState.collectAsState()
    val selectedUserPersonnel by viewModel.selectedUserPersonnel.collectAsState()
    val cloudSelectionPersonnel by viewModel.cloudSelectionPersonnel.collectAsState()
    val isCloudSelectionLoading by viewModel.isCloudSelectionLoading.collectAsState()
    val cloudSelectionError by viewModel.cloudSelectionError.collectAsState()
    val isDriveSyncEnabled by viewModel.isDriveSyncEnabled.collectAsState()
    val lastDriveBackupTime by viewModel.lastDriveBackupTime.collectAsState()
    val appUpdateState by viewModel.appUpdateState.collectAsState()
    val showUpdateDialog by viewModel.showUpdateDialog.collectAsState()
    val userNotificationHour by viewModel.userNotificationHour.collectAsState()
    val userNotificationMinute by viewModel.userNotificationMinute.collectAsState()
    val liquidGlassOptics by viewModel.liquidGlassOptics.collectAsState()
    val userAccessLogs by viewModel.userAccessLogs.collectAsState()
    val isUserAccessLogsLoading by viewModel.isUserAccessLogsLoading.collectAsState()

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
    var lastSwipeDeletedPerson by remember { mutableStateOf<Personnel?>(null) }
    var swipeUndoTicket by remember { mutableIntStateOf(0) }
    var selectedNavPage by remember { mutableStateOf(AppNavPage.DASHBOARD) }
    var previousNavPage by remember { mutableStateOf(AppNavPage.DASHBOARD) }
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
    LaunchedEffect(isReadOnlyUser, allPersonnelList, selectedUserPersonnelIdState) {
        if (isReadOnlyUser) {
            if (selectedNavPage == AppNavPage.DATABASE) {
                selectedNavPage = AppNavPage.DASHBOARD
            }
            if (allPersonnelList.isNotEmpty() && !viewModel.ensureValidSelectedUserPersonnel(allPersonnelList)) {
                showUserPersonaPickerDialog = true
            }
        }
    }
    val isLivingLuxuryMode by viewModel.isLivingLuxuryMode.collectAsState()
    val trashedPersonnel by viewModel.trashedPersonnel.collectAsState()
    val trashedCount by viewModel.trashedCount.collectAsState()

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
        allPersonnelList
    ) {
        if (openNotificationsSignal > lastConsumedNotifSignal) {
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
                } else {
                    notificationLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }
            } else {
                viewModel.checkUpcomingNotifications()
            }
            viewModel.checkForAppUpdate(manual = false)
        }
    }

    if (isLocked) {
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

            val effectiveContainerDark = activeThemePreset?.isDark ?: isDarkMode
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
                        if (!showFullScreenDetail) {
                            CompositionLocalProvider(
                                LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
                            ) {
                                val topPreset = LocalThemePreset.current
                                val effectiveTopDark = topPreset?.isDark ?: isDarkMode
                                val topActiveAccent = topPreset?.primary ?: if (effectiveTopDark) CyanGlow else VibrantCyan

                                val localDensity = androidx.compose.ui.platform.LocalDensity.current
                                val liveStatusBarTopPx = WindowInsets.statusBars.getTop(localDensity)
                                val ignoringVisStatusBarTopPx = WindowInsets.statusBarsIgnoringVisibility.getTop(localDensity)
                                val cutoutTopPx = WindowInsets.displayCutout.getTop(localDensity)
                                var cachedStatusBarTopPx by remember { mutableIntStateOf(0) }
                                val observedStatusBarTopPx = maxOf(liveStatusBarTopPx, ignoringVisStatusBarTopPx)
                                if (observedStatusBarTopPx > cachedStatusBarTopPx) {
                                    cachedStatusBarTopPx = observedStatusBarTopPx
                                }
                                val preservedStatusBarTopDp = remember(observedStatusBarTopPx, cachedStatusBarTopPx, cutoutTopPx, isFitToScreenEnabled, localDensity) {
                                    val fallbackTopPx = if (observedStatusBarTopPx == 0 && cachedStatusBarTopPx == 0 && isFitToScreenEnabled) {
                                        with(localDensity) { 24.dp.roundToPx() }
                                    } else {
                                        0
                                    }
                                    val effectiveTopPx = maxOf(observedStatusBarTopPx, cachedStatusBarTopPx, cutoutTopPx, fallbackTopPx)
                                    with(localDensity) { effectiveTopPx.toDp() }
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color.Transparent)
                                ) {
                                    TopBarFadeToBlurOverlay(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .testTag("top_bar_fade_to_blur"),
                                        isDarkMode = effectiveTopDark,
                                        backdropLayer = backdropLayer,
                                        backdropOffsetInRoot = backdropOffsetInRoot
                                    )

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = preservedStatusBarTopDp)
                                            .padding(horizontal = 18.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .widthIn(max = if (isExpandedListDetail) 1240.dp else 680.dp)
                                                .fillMaxWidth()
                                                .testTag("top_bar_glass_capsule"),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(vertical = 2.dp)
                                                    .testTag("app_title_row")
                                            ) {
                                                val isLivingHeader = isLivingLuxuryMode && isDynamicAnimationsEnabled
                                                val headerBreath = if (isLivingHeader) {
                                                    val inf = rememberInfiniteTransition(label = "livingHeaderLogo")
                                                    val p by inf.animateFloat(
                                                        initialValue = 0f,
                                                        targetValue = 1f,
                                                        animationSpec = infiniteRepeatable(
                                                            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
                                                            repeatMode = RepeatMode.Reverse
                                                        ),
                                                        label = "headerLogoBreath"
                                                    )
                                                    p
                                                } else 0f

                                                Image(
                                                    painter = painterResource(id = R.drawable.app_logo),
                                                    contentDescription = AppStrings.get("app_icon_desc", currentLang),
                                                    contentScale = ContentScale.Fit,
                                                    colorFilter = ColorFilter.tint(topActiveAccent),
                                                    modifier = Modifier
                                                        .size(width = 56.dp, height = 46.dp)
                                                        .graphicsLayer {
                                                            if (isLivingHeader) {
                                                                val s = 1f + 0.042f * headerBreath
                                                                scaleX = s
                                                                scaleY = s
                                                            }
                                                        }
                                                        .testTag("top_bar_app_logo")
                                                )

                                                val isArabicTitle = currentLang == AppLanguage.ARABIC
                                                Text(
                                                    text = AppStrings.get("app_title", currentLang),
                                                    style = MaterialTheme.typography.titleLarge.copy(
                                                        fontFamily = if (isArabicTitle) KufiArabicBrandFontFamily else androidx.compose.ui.text.font.FontFamily.Default,
                                                        fontSize = if (isArabicTitle) 22.sp else 21.sp,
                                                        lineHeight = if (isArabicTitle) 27.sp else 26.sp
                                                    ),
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = topPreset?.textPrimary ?: if (effectiveTopDark) Color.White else SlateTextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                val hasAvailableUpdate = appUpdateState is AppUpdateState.UpdateAvailable ||
                                                    appUpdateState is AppUpdateState.Downloading ||
                                                    appUpdateState is AppUpdateState.ReadyToInstall

                                                AnimatedVisibility(
                                                    visible = hasAvailableUpdate,
                                                    enter = fadeIn(tween(260)) + scaleIn(
                                                        initialScale = 0.72f,
                                                        animationSpec = spring(
                                                            dampingRatio = 0.65f,
                                                            stiffness = Spring.StiffnessMediumLow
                                                        )
                                                    ),
                                                    exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.75f)
                                                ) {
                                                    HeaderUpdateDownloadButton(
                                                        updateState = appUpdateState,
                                                        isDarkMode = isDarkMode,
                                                        animationsEnabled = isDynamicAnimationsEnabled,
                                                        contentDescription = AppStrings.get("update_top_banner_desc", currentLang),
                                                        onClick = { viewModel.openUpdateDialog() }
                                                    )
                                                }

                                                val isNotifOpen = selectedNavPage == AppNavPage.NOTIFICATIONS
                                                val iconInk = topPreset?.textPrimary ?: if (effectiveTopDark) Color.White else SlateTextPrimary
                                                LiquidGlassLabHeaderButton(
                                                    onClick = { openNotificationsPage() },
                                                    isDarkMode = effectiveTopDark,
                                                    activeAccent = if (isNotifOpen) RedDanger else topActiveAccent,
                                                    backdropLayer = backdropLayer,
                                                    backdropOffsetInRoot = backdropOffsetInRoot,
                                                    modifier = Modifier.testTag("header_notifications_button")
                                                ) {
                                                    BadgedBox(
                                                        badge = {
                                                            if (notificationsCount > 0) {
                                                                Badge(
                                                                    containerColor = RedDanger,
                                                                    contentColor = Color.White
                                                                ) {
                                                                    Text(
                                                                        text = if (notificationsCount > 99) "99+" else "$notificationsCount",
                                                                        fontSize = 9.sp,
                                                                        fontWeight = FontWeight.Bold
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isNotifOpen) Icons.Default.NotificationsActive else Icons.Outlined.Notifications,
                                                            contentDescription = AppStrings.get("header_notifications_desc", currentLang),
                                                            tint = if (isNotifOpen) RedDanger else iconInk,
                                                            modifier = Modifier.size(21.dp)
                                                        )
                                                    }
                                                }

                                                val isCustomThemeActive = topPreset != null
                                                LiquidGlassLabHeaderButton(
                                                    onClick = { viewModel.cycleTopBarThemeMode() },
                                                    isDarkMode = effectiveTopDark,
                                                    activeAccent = when {
                                                        isCustomThemeActive -> topPreset.primary
                                                        isDarkMode -> AmberWarning
                                                        else -> topActiveAccent
                                                    },
                                                    backdropLayer = backdropLayer,
                                                    backdropOffsetInRoot = backdropOffsetInRoot,
                                                    modifier = Modifier.testTag("header_theme_toggle")
                                                ) {
                                                    Icon(
                                                        imageVector = when {
                                                            isCustomThemeActive -> Icons.Outlined.Palette
                                                            isDarkMode -> Icons.Outlined.DarkMode
                                                            else -> Icons.Outlined.WbSunny
                                                        },
                                                        contentDescription = when {
                                                            isCustomThemeActive -> AppStrings.get("theme_custom_mode", currentLang)
                                                            isDarkMode -> AppStrings.get("theme_dark", currentLang)
                                                            else -> AppStrings.get("theme_light", currentLang)
                                                        },
                                                        tint = when {
                                                            isCustomThemeActive -> topPreset.primary
                                                            isDarkMode -> AmberWarning
                                                            else -> iconInk
                                                        },
                                                        modifier = Modifier.size(21.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    },
                    floatingActionButton = {
                        if (!showFullScreenDetail && selectedNavPage == AppNavPage.RECORDS && !isReadOnlyUser) {
                            val fabPreset = LocalThemePreset.current
                            val effectiveFabDark = fabPreset?.isDark ?: isDarkMode
                            val fabActiveAccent = fabPreset?.primary ?: if (effectiveFabDark) CyanGlow else EmeraldSuccess
                            val fabHaptic = LocalHapticFeedback.current
                            val fabIconTint = if (fabActiveAccent.luminance() > 0.45f) Color(0xFF0F172A) else Color.White

                            Surface(
                                onClick = {
                                    fabHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    quickLeavePersonnelId = null
                                    showAddLeaveDialog = true
                                },
                                shape = CircleShape,
                                color = fabActiveAccent,
                                shadowElevation = 5.dp,
                                modifier = Modifier
                                    .size(56.dp)
                                    .testTag("add_personnel_fab")
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = AppStrings.get("add_leave_dialog_title", currentLang),
                                        tint = fabIconTint,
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
                        DynamicAuroraBackground(
                            isDark = isDarkMode,
                            animationsEnabled = isDynamicAnimationsEnabled
                        )

                        val contentMaxWidth = if (widthClass == AppWindowWidthClass.EXPANDED) 1260.dp else if (isTablet) 980.dp else 680.dp
                        val horizontalPadding = if (isTablet) 24.dp else 16.dp
                        val contentPadding = PaddingValues(
                            start = horizontalPadding,
                            end = horizontalPadding,
                            top = topBarClearance + 10.dp,
                            bottom = 14.dp
                        )

                        val saveableStateHolder = rememberSaveableStateHolder()
                        val dashboardListState = rememberLazyListState()
                        val recordsListState = rememberLazyListState()

                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            if (!isExpandedListDetail && selectedDetailPerson != null) {
                                val detailLeavesCount = remember(
                                    selectedDetailPerson.id,
                                    selectedDetailPerson.registrationNumber,
                                    allLeavesList
                                ) {
                                    Personnel.findLeavesForPersonnel(selectedDetailPerson, allLeavesList).size
                                }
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
                                            showAddLeaveDialog = true
                                        }
                                    },
                                    topClearance = if (isFitToScreenEnabled) 24.dp else 0.dp
                                )
                            } else {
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
                                                        if (isReadOnlyUser) {
                                                            selectedDetailPersonnelId = personnelId
                                                        } else {
                                                            val p = allPersonnelList.find { it.id == personnelId }
                                                            if (p != null) {
                                                                personnelToEdit = p
                                                                showAddEditDialog = true
                                                            }
                                                        }
                                                    },
                                                    topBarClearance = topBarClearance,
                                                    bottomDockClearance = bottomDockClearance
                                                )
                                            }
                                            AppNavPage.NOTIFICATIONS -> {
                                                NotificationScreen(
                                                    viewModel = viewModel,
                                                    onBack = { selectedNavPage = previousNavPage },
                                                    onSelectPersonnel = { personnelId ->
                                                        if (isReadOnlyUser) {
                                                            selectedDetailPersonnelId = personnelId
                                                        } else {
                                                            val p = allPersonnelList.find { it.id == personnelId }
                                                            if (p != null) {
                                                                personnelToEdit = p
                                                                showAddEditDialog = true
                                                            }
                                                        }
                                                    },
                                                    isReadOnly = isReadOnlyUser,
                                                    topBarClearance = topBarClearance,
                                                    bottomDockClearance = bottomDockClearance
                                                )
                                            }
                                            AppNavPage.SETTINGS -> {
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
                                                        isNoScreenshotEnabled = effectiveNoScreenshot,
                                                        onToggleNoScreenshot = { enabled ->
                                                            if (!isReadOnlyUser) {
                                                                viewModel.setNoScreenshotEnabled(enabled)
                                                            }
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
                                                        selectedUserPersonnel = selectedUserPersonnel,
                                                        onChangeUserPersona = if (isReadOnlyUser) {
                                                            {
                                                                viewModel.refreshCloudPersonnelForSelection()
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
                                                            contentPadding = contentPadding,
                                                            bottomSpacerHeight = bottomListSpacer,
                                                            personnelList = personnelList,
                                                            allPersonnelList = allPersonnelList,
                                                            allLeavesList = allLeavesList,
                                                            dutyReferenceMap = dutyReferenceMap,
                                                            lastShortLeaveMap = lastShortLeaveMap,
                                                            stats = stats,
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
                                                            onSwitchRole = handleSwitchRole,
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
                                                                    top = topBarClearance + 10.dp,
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
                                                                            showAddLeaveDialog = true
                                                                        }
                                                                    },
                                                                    topClearance = 0.dp,
                                                                    bottomClearance = 16.dp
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
                                                        contentPadding = contentPadding,
                                                        bottomSpacerHeight = bottomListSpacer,
                                                        personnelList = personnelList,
                                                        allPersonnelList = allPersonnelList,
                                                        allLeavesList = allLeavesList,
                                                        dutyReferenceMap = dutyReferenceMap,
                                                        lastShortLeaveMap = lastShortLeaveMap,
                                                        stats = stats,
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
                                                        onSwitchRole = handleSwitchRole,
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

                                                LazyColumn(
                                                    state = recordsListState,
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .widthIn(max = contentMaxWidth)
                                                        .testTag("records_lazy_column"),
                                                    contentPadding = contentPadding,
                                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                                ) {
                                                    item {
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
                                                    }

                                                    item {
                                                        val primaryAccent = activeThemePreset?.primary ?: if (isDarkMode) CyanGlow else VibrantCyan
                                                        val quickFilterItems = remember(stats, currentLang, primaryAccent) {
                                                            listOf(
                                                                Triple("ALL", AppStrings.get("status_all", currentLang) to Icons.Default.Person, stats.total to primaryAccent),
                                                                Triple("ON_DUTY", stripLeadingEmojiPrefix(AppStrings.get("status_on_duty", currentLang)) to Icons.Default.CheckCircle, stats.onDuty to EmeraldSuccess),
                                                                Triple("AT_HOME", stripLeadingEmojiPrefix(AppStrings.get("status_at_home", currentLang)) to Icons.Default.Home, stats.atHome to primaryAccent),
                                                                Triple("RETURNING_TODAY", stripLeadingEmojiPrefix(AppStrings.get("status_returning_today", currentLang)) to Icons.Default.NotificationsActive, stats.returningToday to AmberWarning),
                                                                Triple("OVERDUE", stripLeadingEmojiPrefix(AppStrings.get("status_overdue", currentLang)) to Icons.Default.Warning, stats.overdue to RedDanger),
                                                                Triple("ELIGIBLE", stripLeadingEmojiPrefix(AppStrings.get("status_eligible", currentLang)) to Icons.Default.Star, stats.eligible to AmberWarning)
                                                            )
                                                        }
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .horizontalScroll(rememberScrollState())
                                                                .testTag("records_quick_filter_strip"),
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            quickFilterItems.forEach { (statusKey, labelAndIcon, countAndAccent) ->
                                                                val (labelText, iconVec) = labelAndIcon
                                                                val (countVal, chipAccent) = countAndAccent
                                                                val isChipSelected = selectedStatus == statusKey
                                                                Box(
                                                                    modifier = Modifier
                                                                        .defaultMinSize(minHeight = 42.dp)
                                                                        .liquidGlassPanel(
                                                                            shape = CircleShape,
                                                                            cornerRadius = 21.dp,
                                                                            isDark = isDarkMode,
                                                                            accent = chipAccent,
                                                                            secondaryAccent = activeThemePreset?.secondary ?: RoyalBlueAccent,
                                                                            isSelected = isChipSelected
                                                                        )
                                                                        .clickable {
                                                                            viewModel.selectedStatus.value = statusKey
                                                                        }
                                                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                                                        .testTag("records_quick_filter_$statusKey"),
                                                                    contentAlignment = Alignment.Center
                                                                ) {
                                                                    Row(
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = iconVec,
                                                                            contentDescription = null,
                                                                            tint = if (isChipSelected) chipAccent else if (isDarkMode) Color(0xFFCBD5E1) else Color(0xFF475569),
                                                                            modifier = Modifier.size(15.dp)
                                                                        )
                                                                        Text(
                                                                            text = labelText,
                                                                            fontSize = 11.5.sp,
                                                                            fontWeight = if (isChipSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                                            color = if (isChipSelected) {
                                                                                if (isDarkMode) Color.White else Color(0xFF0F172A)
                                                                            } else {
                                                                                if (isDarkMode) Color(0xFFE2E8F0) else Color(0xFF334155)
                                                                            },
                                                                            maxLines = 1
                                                                        )
                                                                        Box(
                                                                            modifier = Modifier
                                                                                .background(
                                                                                    color = chipAccent.copy(alpha = if (isChipSelected) 0.22f else 0.12f),
                                                                                    shape = CircleShape
                                                                                )
                                                                                .padding(horizontal = 6.dp, vertical = 1.dp),
                                                                            contentAlignment = Alignment.Center
                                                                        ) {
                                                                            Text(
                                                                                text = "$countVal",
                                                                                fontSize = 10.sp,
                                                                                fontWeight = FontWeight.ExtraBold,
                                                                                color = chipAccent
                                                                            )
                                                                        }
                                                                    }
                                                                }
                                                            }

                                                            if (activeFilterCount > 0) {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .defaultMinSize(minHeight = 42.dp)
                                                                        .liquidGlassPanel(
                                                                            shape = CircleShape,
                                                                            cornerRadius = 21.dp,
                                                                            isDark = isDarkMode,
                                                                            accent = CoralRedAccent,
                                                                            isSelected = true
                                                                        )
                                                                        .clickable {
                                                                            viewModel.selectedStatus.value = "ALL"
                                                                            viewModel.selectedRank.value = "ALL"
                                                                            viewModel.sortOption.value = SortOption.RETURN_SOON
                                                                        }
                                                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                                                        .testTag("records_quick_filter_reset"),
                                                                    contentAlignment = Alignment.Center
                                                                ) {
                                                                    Row(
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = Icons.Default.Refresh,
                                                                            contentDescription = null,
                                                                            tint = CoralRedAccent,
                                                                            modifier = Modifier.size(15.dp)
                                                                        )
                                                                        Text(
                                                                            text = AppStrings.get("reset_filters", currentLang),
                                                                            fontSize = 11.5.sp,
                                                                            fontWeight = FontWeight.Bold,
                                                                            color = CoralRedAccent,
                                                                            maxLines = 1
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }

                                                    item {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 4.dp),
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = "${AppStrings.get("total_personnel", currentLang)} (${personnelList.size} / ${allPersonnelList.size})",
                                                                style = MaterialTheme.typography.titleSmall,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = MaterialTheme.colorScheme.onSurface,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f)
                                                            )

                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                            ) {
                                                                if (!isReadOnlyUser) {
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .defaultMinSize(minHeight = 48.dp)
                                                                            .liquidGlassPanel(
                                                                                shape = RoundedCornerShape(50.dp),
                                                                                cornerRadius = 50.dp,
                                                                                isDark = isDarkMode,
                                                                                accent = CoralRedAccent,
                                                                                isSelected = trashedCount > 0
                                                                            )
                                                                            .clickable { showTrashBinDialog = true }
                                                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                                                            .testTag("records_trash_bin_button"),
                                                                        contentAlignment = Alignment.Center
                                                                    ) {
                                                                        Row(
                                                                            verticalAlignment = Alignment.CenterVertically,
                                                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                                        ) {
                                                                            Icon(
                                                                                imageVector = Icons.Default.DeleteSweep,
                                                                                contentDescription = AppStrings.get("trash_bin_title", currentLang),
                                                                                tint = CoralRedAccent,
                                                                                modifier = Modifier.size(16.dp)
                                                                            )
                                                                            Text(
                                                                                text = if (trashedCount > 0) {
                                                                                    "${AppStrings.get("trash_bin_title", currentLang)} ($trashedCount)"
                                                                                } else {
                                                                                    AppStrings.get("trash_bin_title", currentLang)
                                                                                },
                                                                                fontSize = 11.sp,
                                                                                fontWeight = FontWeight.Bold,
                                                                                color = CoralRedAccent,
                                                                                maxLines = 1,
                                                                                overflow = TextOverflow.Ellipsis
                                                                            )
                                                                        }
                                                                    }
                                                                }

                                                                Text(
                                                                    text = currentSort.getTitle(currentLang),
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = MaterialTheme.colorScheme.primary,
                                                                    fontWeight = FontWeight.Bold,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }
                                                        }
                                                    }

                                                    if (personnelList.isEmpty()) {
                                                        item {
                                                            Box(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .liquidGlass(
                                                                        shape = LiquidGlassDefaults.CardShape,
                                                                        elevation = 4.dp,
                                                                        isDark = isDarkMode
                                                                    )
                                                                    .padding(32.dp),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                                    Icon(
                                                                        imageVector = Icons.Default.FilterList,
                                                                        contentDescription = null,
                                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                                                        modifier = Modifier.size(48.dp)
                                                                    )
                                                                    Spacer(modifier = Modifier.height(12.dp))
                                                                    Text(
                                                                        text = AppStrings.get("no_results", currentLang),
                                                                        style = MaterialTheme.typography.titleMedium,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = MaterialTheme.colorScheme.onSurface
                                                                    )
                                                                    Spacer(modifier = Modifier.height(4.dp))
                                                                    Text(
                                                                        text = AppStrings.get("no_results_desc", currentLang),
                                                                        style = MaterialTheme.typography.bodySmall,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    } else if (isTablet) {
                                                        items(
                                                            items = chunkedPersonnel,
                                                            key = { pair -> pair.joinToString("-") { it.id.toString() } },
                                                            contentType = { "personnel_tablet_row" }
                                                        ) { rowItems ->
                                                            Row(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .animateItem(
                                                                        placementSpec = if (isDynamicAnimationsEnabled) {
                                                                            spring(
                                                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                                                stiffness = 380f,
                                                                                visibilityThreshold = IntOffset.VisibilityThreshold
                                                                            )
                                                                        } else null
                                                                    ),
                                                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                                                            ) {
                                                                for (person in rowItems) {
                                                                    androidx.compose.runtime.key(person.id) {
                                                                        Box(modifier = Modifier.weight(1f)) {
                                                                            PersonnelCard(
                                                                                personnel = person,
                                                                                dutyThresholdDays = dutyThreshold,
                                                                                onOpenDetails = {
                                                                                    selectedDetailPersonnelId = person.id
                                                                                },
                                                                                isDarkMode = isDarkMode,
                                                                                animationsEnabled = isDynamicAnimationsEnabled,
                                                                                currentLang = currentLang,
                                                                                effectiveDaysSinceDuty = dutyReferenceMap[person.id]?.daysSinceReference ?: person.daysSinceDutyReturn,
                                                                                lastShortLeaveInfo = lastShortLeaveMap[person.id],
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
                                                                }
                                                                if (rowItems.size == 1) {
                                                                    Spacer(modifier = Modifier.weight(1f))
                                                                }
                                                            }
                                                        }
                                                    } else {
                                                        items(
                                                            items = personnelList,
                                                            key = { it.id },
                                                            contentType = { "personnel_card" }
                                                        ) { person ->
                                                            PersonnelCard(
                                                                personnel = person,
                                                                dutyThresholdDays = dutyThreshold,
                                                                onOpenDetails = {
                                                                    selectedDetailPersonnelId = person.id
                                                                },
                                                                modifier = Modifier.animateItem(
                                                                    placementSpec = if (isDynamicAnimationsEnabled) {
                                                                        spring(
                                                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                                                            stiffness = 380f,
                                                                            visibilityThreshold = IntOffset.VisibilityThreshold
                                                                        )
                                                                    } else null
                                                                ),
                                                                isDarkMode = isDarkMode,
                                                                animationsEnabled = isDynamicAnimationsEnabled,
                                                                currentLang = currentLang,
                                                                effectiveDaysSinceDuty = dutyReferenceMap[person.id]?.daysSinceReference ?: person.daysSinceDutyReturn,
                                                                lastShortLeaveInfo = lastShortLeaveMap[person.id],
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
            quickLeavePersonnelId = null
        },
        onOpenAddPersonnelFromLeave = {
            personnelToEdit = null
            showAddEditDialog = true
        },
        onRequestExtendFromLeave = { target ->
            showAddLeaveDialog = false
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
        onDismissUserPersonaPickerDialog = { showUserPersonaPickerDialog = false }
    )
}

private fun stripLeadingEmojiPrefix(label: String): String {
    val trimmed = label.trim()
    val firstSpace = trimmed.indexOf(' ')
    if (firstSpace <= 0) return trimmed
    val prefix = trimmed.substring(0, firstSpace)
    return if (prefix.none { it.isLetterOrDigit() }) {
        trimmed.substring(firstSpace + 1).trimStart()
    } else {
        trimmed
    }
}

@Composable
private fun HeaderUpdateDownloadButton(
    updateState: AppUpdateState,
    isDarkMode: Boolean,
    animationsEnabled: Boolean,
    contentDescription: String,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 1f,
        animationSpec = if (animationsEnabled) {
            spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium)
        } else {
            tween(durationMillis = 0)
        },
        label = "headerDownloadScale"
    )

    val shape = RoundedCornerShape(14.dp)
    val isReady = updateState is AppUpdateState.ReadyToInstall
    val isDownloading = updateState is AppUpdateState.Downloading
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val accentColor = if (isReady) EmeraldSuccess else (preset?.primary ?: MaterialTheme.colorScheme.primary)

    Box(
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .liquidGlass(
                shape = shape,
                elevation = 3.dp,
                isDark = effectiveDark,
                cornerRadius = 14.dp
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClickLabel = contentDescription
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .testTag("header_update_download_button"),
        contentAlignment = Alignment.Center
    ) {
        when {
            isDownloading -> {
                if (updateState.totalBytes > 0L) {
                    CircularProgressIndicator(
                        progress = { updateState.progress.coerceIn(0f, 1f) },
                        color = accentColor,
                        trackColor = accentColor.copy(alpha = 0.22f),
                        strokeWidth = 2.4.dp,
                        modifier = Modifier.size(26.dp)
                    )
                } else {
                    CircularProgressIndicator(
                        color = accentColor,
                        strokeWidth = 2.4.dp,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = contentDescription,
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
            }
            isReady -> {
                Icon(
                    imageVector = Icons.Default.DownloadDone,
                    contentDescription = contentDescription,
                    tint = EmeraldSuccess,
                    modifier = Modifier.size(20.dp)
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = contentDescription,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
