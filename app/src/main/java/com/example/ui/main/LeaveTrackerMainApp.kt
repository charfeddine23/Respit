package com.example

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.UserAuthHelper
import com.example.cloud.AdminAccountStatus
import com.example.cloud.SilentErrorReporter
import com.example.data.LeaveRecord
import com.example.data.Personnel
import com.example.ui.AppAccessRole
import com.example.ui.PersonnelViewModel
import com.example.ui.components.AppBottomNavigationPanel
import com.example.ui.components.AppNavPage
import com.example.ui.components.AppNavigationRail
import com.example.ui.components.AppWindowWidthClass
import com.example.ui.components.BiometricLockScreen
import com.example.ui.components.DashboardDialogsHost
import com.example.ui.components.MainTopBar
import com.example.ui.components.windowWidthClassFor
import com.example.ui.navigation.AuthPortalFlow
import com.example.ui.screens.AnalyticsDashboardScreen
import com.example.ui.screens.EligiblePersonnelScreen
import com.example.ui.screens.NotificationScreen
import com.example.ui.screens.PermanenceScreen
import com.example.ui.screens.RoomDatabaseScreen
import com.example.ui.theme.AuroraCyanTop
import com.example.ui.theme.AuroraPurpleBottom
import com.example.ui.theme.DynamicAuroraBackground
import com.example.ui.theme.LocalThemePreset
import com.example.util.AppStrings
import com.example.util.WindowSecurityHelper
import com.google.firebase.auth.FirebaseAuth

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
    val activeThemePreset = LocalThemePreset.current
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
        onDispose { firebaseAuth?.removeAuthStateListener(listener) }
    }

    LaunchedEffect(effectiveNoScreenshot) {
        WindowSecurityHelper.applySecureFlag(context as? android.app.Activity, effectiveNoScreenshot)
    }

    LaunchedEffect(isFitToScreenEnabled) {
        val window = (context as? android.app.Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isFitToScreenEnabled) controller.hide(WindowInsetsCompat.Type.statusBars())
            else controller.show(WindowInsetsCompat.Type.statusBars())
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
        UserAuthHelper.signOut(credentialManager, authScope) {
            firebaseUserEmail = null
            firebaseUserPhotoUrl = null
        }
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
    val isLivingLuxuryMode by viewModel.isLivingLuxuryMode.collectAsStateWithLifecycle()
    val trashedPersonnel by viewModel.trashedPersonnel.collectAsStateWithLifecycle()
    val trashedCount by viewModel.trashedCount.collectAsStateWithLifecycle()
    val pendingAdminRequestsCount = remember(adminAccessRequests) {
        adminAccessRequests.count { it.status == AdminAccountStatus.PENDING }
    }

    LaunchedEffect(workspaceActionMessage) {
        workspaceActionMessage?.takeIf { it.isNotBlank() }?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearWorkspaceActionMessage()
        }
    }
    LaunchedEffect(superAdminActionMessage) {
        superAdminActionMessage?.takeIf { it.isNotBlank() }?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearSuperAdminActionMessage()
        }
    }

    val scope = rememberCoroutineScope()
    val fileLaunchers = rememberMainAppFileLaunchers(context, scope, viewModel, allPersonnelList, allLeavesList, currentLang)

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
    var previousNavPage by remember { mutableStateOf(AppNavPage.DASHBOARD) }
    var openWorkspaceSignal by rememberSaveable { mutableIntStateOf(0) }
    var openSuperAdminSignal by rememberSaveable { mutableIntStateOf(0) }
    var isRecordsSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var selectedDetailPersonnelId by rememberSaveable { mutableStateOf<Long?>(null) }
    val selectedDetailPerson = remember(selectedDetailPersonnelId, allPersonnelList) {
        selectedDetailPersonnelId?.let { id -> allPersonnelList.firstOrNull { it.id == id } }
    }

    LaunchedEffect(selectedNavPage) { SilentErrorReporter.updateActiveContext(screen = selectedNavPage.name) }
    LaunchedEffect(selectedDetailPersonnelId, allPersonnelList) {
        if (selectedDetailPersonnelId != null && allPersonnelList.none { it.id == selectedDetailPersonnelId }) {
            selectedDetailPersonnelId = null
        }
    }
    LaunchedEffect(isReadOnlyUser, allPersonnelList, selectedUserPersonnelIdState, isUserPersonaLockedState) {
        if (isReadOnlyUser) {
            if (selectedNavPage == AppNavPage.DATABASE) selectedNavPage = AppNavPage.DASHBOARD
            if (!isUserPersonaLockedState && (selectedUserPersonnelIdState <= 0L || !viewModel.ensureValidSelectedUserPersonnel(allPersonnelList))) {
                viewModel.refreshCloudPersonnelForSelection()
                showUserPersonaPickerDialog = true
            }
        }
    }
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
    val openAddLeaveFor: (Long?, Boolean) -> Unit = { pid, futureMode ->
        quickLeavePersonnelId = pid
        addLeaveInitialFutureMode = futureMode
        showAddLeaveDialog = true
    }

    MainAppNotificationDeepLinkEffect(
        openNotificationsSignal = openNotificationsSignal,
        openNotificationPersonnelId = openNotificationPersonnelId,
        openNotificationPermanence = openNotificationPermanence,
        allPersonnelList = allPersonnelList,
        currentAccessRole = currentAccessRole,
        isLocked = isLocked,
        selectedNavPage = selectedNavPage,
        onNavigateToPage = { page, savePrev ->
            if (savePrev) previousNavPage = selectedNavPage
            selectedNavPage = page
        },
        onSelectDetailPersonnelId = { selectedDetailPersonnelId = it },
        onConsumeNotificationDeepLink = onConsumeNotificationDeepLink
    )

    var resumeRefreshCount by remember { mutableIntStateOf(0) }
    MainAppSessionEffects(
        context = context,
        viewModel = viewModel,
        isLocked = isLocked,
        currentAccessRole = currentAccessRole,
        selectedUserPersonnelIdState = selectedUserPersonnelIdState,
        lastSyncTimeMillis = cloudSyncState.lastSyncTimeMillis,
        onResumeRefresh = { resumeRefreshCount++ }
    )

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
        if (selectedDetailPerson != null) selectedDetailPersonnelId = null
        else selectedNavPage = if (selectedNavPage == AppNavPage.NOTIFICATIONS) previousNavPage else AppNavPage.DASHBOARD
    }

    CompositionLocalProvider(LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)) {
        val backdropLayer = rememberGraphicsLayer()
        var backdropOffsetInRoot by remember { mutableStateOf(Offset.Zero) }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val widthClass = windowWidthClassFor(maxWidth)
            val useNavRail = widthClass != AppWindowWidthClass.COMPACT
            val isTablet = widthClass != AppWindowWidthClass.COMPACT
            val isExpandedListDetail = widthClass == AppWindowWidthClass.EXPANDED && selectedNavPage == AppNavPage.DASHBOARD
            val showFullScreenDetail = selectedDetailPerson != null && !isExpandedListDetail
            val showUnifiedHeroScreen = !showFullScreenDetail &&
                selectedNavPage != AppNavPage.NOTIFICATIONS &&
                selectedNavPage != AppNavPage.ELIGIBLE

            val effectiveContainerDark = activeThemePreset?.isDark ?: isDarkMode
            val statusBarView = LocalView.current
            LaunchedEffect(effectiveContainerDark, selectedNavPage) {
                val window = (context as? android.app.Activity)?.window ?: return@LaunchedEffect
                val darkSurface = effectiveContainerDark || selectedNavPage == AppNavPage.DASHBOARD
                WindowCompat.getInsetsController(window, statusBarView).isAppearanceLightStatusBars = !darkSurface
            }

            val heroSubtitle = AppStrings.get("personnel_header_greeting", currentLang)
            val heroTitle = AppStrings.get("app_title", currentLang)
            val railBackdropBrush = remember(effectiveContainerDark, activeThemePreset) {
                val topColor = activeThemePreset?.backgroundTop ?: if (effectiveContainerDark) Color(0xFF0B1220) else AuroraCyanTop
                val bottomColor = activeThemePreset?.backgroundBottom ?: if (effectiveContainerDark) Color(0xFF111B2E) else AuroraPurpleBottom
                Brush.verticalGradient(listOf(topColor, bottomColor))
            }

            Row(modifier = Modifier.fillMaxSize().background(railBackdropBrush)) {
                if (useNavRail) {
                    AppNavigationRail(
                        selectedPage = selectedNavPage,
                        onSelectPage = { page ->
                            if (!isReadOnlyUser || page != AppNavPage.DATABASE) {
                                if (page != AppNavPage.DASHBOARD) selectedDetailPersonnelId = null
                                if (page == AppNavPage.NOTIFICATIONS && selectedNavPage != AppNavPage.NOTIFICATIONS) previousNavPage = selectedNavPage
                                if (page == AppNavPage.SETTINGS) { pendingOpenAccountHub = false; resetSettingsHomeSignal++ }
                                selectedNavPage = page
                            }
                        },
                        isDarkMode = isDarkMode, animationsEnabled = isDynamicAnimationsEnabled,
                        currentLang = currentLang, notificationsCount = notificationsCount, isReadOnly = isReadOnlyUser
                    )
                }

                Scaffold(
                    modifier = Modifier.weight(1f).fillMaxHeight().testTag("main_scaffold"),
                    containerColor = Color.Transparent,
                    topBar = {
                        if (showUnifiedHeroScreen) {
                            MainTopBar(
                                currentLang = currentLang, isDarkMode = isDarkMode,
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
                                currentThemeMode = currentThemeMode,
                                isCustomThemeSelected = selectedThemeEngineId.isNotBlank(),
                                recordsHeroSubtitle = heroSubtitle,
                                recordsHeroTitle = heroTitle,
                                isRecordsSearchActive = isRecordsSearchExpanded || searchQuery.isNotBlank(),
                                onToggleRecordsSearch = {
                                    if (isRecordsSearchExpanded || searchQuery.isNotBlank()) {
                                        isRecordsSearchExpanded = false
                                        if (searchQuery.isNotBlank()) viewModel.searchQuery.value = ""
                                    } else isRecordsSearchExpanded = true
                                }
                            )
                        }
                    },
                    floatingActionButton = {
                        if (!showFullScreenDetail && selectedNavPage == AppNavPage.RECORDS && !isReadOnlyUser) {
                            MainAppRecordsFab(
                                isDarkMode = isDarkMode,
                                isLivingLuxuryMode = isLivingLuxuryMode,
                                isDynamicAnimationsEnabled = isDynamicAnimationsEnabled,
                                currentLang = currentLang,
                                backdropLayer = backdropLayer,
                                backdropOffsetInRoot = backdropOffsetInRoot,
                                onClick = { openAddLeaveFor(null, false) }
                            )
                        }
                    },
                    floatingActionButtonPosition = FabPosition.End,
                    bottomBar = {
                        if (!showFullScreenDetail && !useNavRail) {
                            AppBottomNavigationPanel(
                                selectedPage = selectedNavPage,
                                onSelectPage = { page ->
                                    if (!isReadOnlyUser || page != AppNavPage.DATABASE) {
                                        if (page == AppNavPage.SETTINGS) { pendingOpenAccountHub = false; resetSettingsHomeSignal++ }
                                        selectedNavPage = page
                                    }
                                },
                                isDarkMode = isDarkMode, animationsEnabled = isDynamicAnimationsEnabled,
                                currentLang = currentLang, isReadOnly = isReadOnlyUser,
                                backdropLayer = backdropLayer, backdropOffsetInRoot = backdropOffsetInRoot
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
                                backdropLayer.record { this@drawWithContent.drawContent() }
                                drawLayer(backdropLayer)
                            }
                    ) {
                        val contentMaxWidth = if (widthClass == AppWindowWidthClass.EXPANDED) 1260.dp else if (isTablet) 980.dp else 680.dp
                        val horizontalPadding = if (isTablet) 24.dp else 18.dp
                        val sheetContentPadding = PaddingValues(start = horizontalPadding, end = horizontalPadding, top = topBarClearance + 10.dp, bottom = 14.dp)
                        val saveableStateHolder = rememberSaveableStateHolder()
                        val dashboardListState = rememberLazyListState()
                        val recordsListState = rememberLazyListState()

                        if (!isExpandedListDetail && selectedDetailPerson != null) {
                            MainAppDetailScreenBranch(
                                context = context, viewModel = viewModel, selectedDetailPerson = selectedDetailPerson,
                                allLeavesList = allLeavesList, dutyReferenceMap = dutyReferenceMap,
                                lastShortLeaveMap = lastShortLeaveMap, upcomingScheduledLeavesMap = upcomingScheduledLeavesMap,
                                dutyThreshold = dutyThreshold, isDarkMode = isDarkMode,
                                isDynamicAnimationsEnabled = isDynamicAnimationsEnabled,
                                isFitToScreenEnabled = isFitToScreenEnabled, isReadOnlyUser = isReadOnlyUser,
                                currentLang = currentLang,
                                onBack = { selectedDetailPersonnelId = null },
                                onEdit = { personnelToEdit = it; showAddEditDialog = true },
                                onDelete = { personnelToDelete = it },
                                onViewHistory = { personnelForHistory = it },
                                onExtendLeave = { personnelToExtend = it },
                                onOpenAddLeave = openAddLeaveFor
                            )
                        } else if (selectedNavPage == AppNavPage.NOTIFICATIONS) {
                            DynamicAuroraBackground(isDark = isDarkMode, animationsEnabled = isDynamicAnimationsEnabled)
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                                NotificationScreen(
                                    viewModel = viewModel, onBack = { selectedNavPage = previousNavPage },
                                    onSelectPersonnel = { selectedDetailPersonnelId = it },
                                    isReadOnly = isReadOnlyUser, topBarClearance = topBarClearance,
                                    bottomDockClearance = bottomDockClearance
                                )
                            }
                        } else if (selectedNavPage == AppNavPage.ELIGIBLE) {
                            DynamicAuroraBackground(isDark = isDarkMode, animationsEnabled = isDynamicAnimationsEnabled)
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                                EligiblePersonnelScreen(
                                    allPersonnel = allPersonnelList, allLeaves = allLeavesList,
                                    dutyReferenceMap = dutyReferenceMap, lastShortLeaveMap = lastShortLeaveMap,
                                    upcomingScheduledLeavesMap = upcomingScheduledLeavesMap,
                                    dutyThresholdDays = dutyThreshold, todayMillis = todayMillis,
                                    currentLang = currentLang, isDarkMode = isDarkMode,
                                    animationsEnabled = isDynamicAnimationsEnabled, isReadOnly = isReadOnlyUser,
                                    onBack = { selectedNavPage = AppNavPage.DASHBOARD },
                                    onSelectPersonnel = { selectedDetailPersonnelId = it },
                                    onTogglePin = { viewModel.togglePinPersonnel(it) },
                                    onSwipeDelete = { person ->
                                        viewModel.deletePersonnel(person)
                                        lastSwipeDeletedPerson = person
                                        swipeUndoTicket++
                                    },
                                    topBarClearance = topBarClearance, bottomDockClearance = bottomDockClearance
                                )
                            }
                        } else {
                            DynamicAuroraBackground(isDark = isDarkMode, animationsEnabled = isDynamicAnimationsEnabled)
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                                Crossfade(
                                    targetState = selectedNavPage,
                                    animationSpec = tween(durationMillis = if (isDynamicAnimationsEnabled) 115 else 0, easing = FastOutSlowInEasing),
                                    label = "mainNavCrossfade"
                                ) { currentPage ->
                                    saveableStateHolder.SaveableStateProvider(key = currentPage) {
                                        when (currentPage) {
                                            AppNavPage.PERMANENCE -> PermanenceScreen(
                                                viewModel = viewModel, onBack = { selectedNavPage = AppNavPage.DASHBOARD },
                                                isReadOnly = isReadOnlyUser, topBarClearance = topBarClearance, bottomDockClearance = bottomDockClearance
                                            )
                                            AppNavPage.DATABASE -> if (isReadOnlyUser) {
                                                LaunchedEffect(Unit) { selectedNavPage = AppNavPage.DASHBOARD }
                                            } else {
                                                RoomDatabaseScreen(
                                                    viewModel = viewModel, onBack = { selectedNavPage = AppNavPage.DASHBOARD },
                                                    isReadOnly = false, topBarClearance = topBarClearance, bottomDockClearance = bottomDockClearance
                                                )
                                            }
                                            AppNavPage.ANALYTICS -> AnalyticsDashboardScreen(
                                                viewModel = viewModel, onBack = { selectedNavPage = AppNavPage.DASHBOARD },
                                                onSelectPersonnel = { selectedDetailPersonnelId = it },
                                                topBarClearance = topBarClearance, bottomDockClearance = bottomDockClearance
                                            )
                                            AppNavPage.ELIGIBLE, AppNavPage.NOTIFICATIONS -> Unit
                                            AppNavPage.SETTINGS -> MainAppSettingsSection(
                                                context = context, viewModel = viewModel, fileLaunchers = fileLaunchers,
                                                contentMaxWidth = contentMaxWidth, topBarClearance = topBarClearance,
                                                bottomDockClearance = bottomDockClearance, currentLang = currentLang,
                                                isDarkMode = isDarkMode, isReadOnlyUser = isReadOnlyUser,
                                                isUserPersonaLockedState = isUserPersonaLockedState,
                                                selectedNavPage = selectedNavPage, lastUndo = lastUndo, stats = stats,
                                                allPersonnelList = allPersonnelList, allLeavesList = allLeavesList,
                                                dutyReferenceMap = dutyReferenceMap, selectedUserPersonnel = selectedUserPersonnel,
                                                adminOwnPersonnel = adminOwnPersonnel, firebaseUserEmail = firebaseUserEmail,
                                                firebaseUserPhotoUrl = firebaseUserPhotoUrl, signedInUserEmail = signedInUserEmail,
                                                currentThemeMode = currentThemeMode, selectedThemeEngineId = selectedThemeEngineId,
                                                dutyThreshold = dutyThreshold, isBiometricEnabled = isBiometricEnabled,
                                                isNoScreenshotEnabled = isNoScreenshotEnabled,
                                                isDynamicAnimationsEnabled = isDynamicAnimationsEnabled,
                                                isLivingLuxuryMode = isLivingLuxuryMode, isFitToScreenEnabled = isFitToScreenEnabled,
                                                trashedCount = trashedCount, isDriveSyncEnabled = isDriveSyncEnabled,
                                                lastDriveBackupTime = lastDriveBackupTime, appUpdateState = appUpdateState,
                                                cloudSyncState = cloudSyncState, userNotificationHour = userNotificationHour,
                                                userNotificationMinute = userNotificationMinute, userAccessLogs = userAccessLogs,
                                                isUserAccessLogsLoading = isUserAccessLogsLoading, liquidGlassOptics = liquidGlassOptics,
                                                openWorkspaceSignal = openWorkspaceSignal, workspaceConfig = workspaceConfig,
                                                workspaceMembers = workspaceMembers, isWorkspaceActionLoading = isWorkspaceActionLoading,
                                                userActivationKeyCode = userActivationKeyCode, isSuperAdmin = isSuperAdmin,
                                                pendingAdminRequestsCount = pendingAdminRequestsCount,
                                                openSuperAdminSignal = openSuperAdminSignal, adminAccessRequests = adminAccessRequests,
                                                adminActivationCodes = adminActivationCodes, approvedAdmins = approvedAdmins,
                                                isSuperAdminConsoleLoading = isSuperAdminConsoleLoading,
                                                isSuperAdminActionLoading = isSuperAdminActionLoading, errorReports = errorReports,
                                                pendingOpenAccountHub = pendingOpenAccountHub,
                                                resetSettingsHomeSignal = resetSettingsHomeSignal,
                                                onConsumeOpenAccountHub = { pendingOpenAccountHub = false },
                                                onOpenNotifications = { openNotificationsPage() },
                                                onOpenExportDialog = { showExportDialog = true },
                                                onOpenRoomDatabase = { selectedNavPage = AppNavPage.DATABASE },
                                                onOpenDeveloperDialog = { showDeveloperDialog = true },
                                                onOpenResetConfirmDialog = { showResetConfirmDialog = true },
                                                onOpenTrashBinDialog = { showTrashBinDialog = true },
                                                onOpenPersonaPicker = {
                                                    if (isReadOnlyUser) viewModel.refreshCloudPersonnelForSelection()
                                                    showUserPersonaPickerDialog = true
                                                },
                                                onSwitchRole = handleSwitchRole
                                            )
                                            AppNavPage.DASHBOARD -> MainAppDashboardSection(
                                                context = context, viewModel = viewModel,
                                                dashboardListState = dashboardListState,
                                                sheetContentPadding = sheetContentPadding,
                                                contentMaxWidth = contentMaxWidth,
                                                horizontalPadding = horizontalPadding,
                                                topBarClearance = topBarClearance,
                                                bottomListSpacer = bottomListSpacer,
                                                isExpandedListDetail = isExpandedListDetail,
                                                isReadOnlyUser = isReadOnlyUser,
                                                isUserPersonaLockedState = isUserPersonaLockedState,
                                                isDarkMode = isDarkMode,
                                                isDynamicAnimationsEnabled = isDynamicAnimationsEnabled,
                                                currentLang = currentLang,
                                                firebaseUserEmail = firebaseUserEmail,
                                                firebaseUserPhotoUrl = firebaseUserPhotoUrl,
                                                signedInUserEmail = signedInUserEmail,
                                                selectedUserPersonnel = selectedUserPersonnel,
                                                adminOwnPersonnel = adminOwnPersonnel,
                                                selectedDetailPerson = selectedDetailPerson,
                                                workspaceMembers = workspaceMembers,
                                                personnelList = personnelList,
                                                allPersonnelList = allPersonnelList,
                                                allLeavesList = allLeavesList,
                                                allPermanenceAssignments = allPermanenceAssignments,
                                                dutyReferenceMap = dutyReferenceMap,
                                                lastShortLeaveMap = lastShortLeaveMap,
                                                upcomingScheduledLeavesMap = upcomingScheduledLeavesMap,
                                                stats = stats, notificationsCount = notificationsCount,
                                                searchQuery = searchQuery, recentSearches = recentSearches,
                                                selectedRank = selectedRank, selectedStatus = selectedStatus,
                                                currentSort = currentSort, dutyThreshold = dutyThreshold,
                                                todayMillis = todayMillis, resumeRefreshCount = resumeRefreshCount,
                                                cloudSyncState = cloudSyncState,
                                                onOpenPersonaPicker = {
                                                    if (isReadOnlyUser) viewModel.refreshCloudPersonnelForSelection()
                                                    showUserPersonaPickerDialog = true
                                                },
                                                onOpenAccountProfile = {
                                                    pendingOpenAccountHub = true
                                                    selectedNavPage = AppNavPage.SETTINGS
                                                },
                                                onNavigatePage = { selectedNavPage = it },
                                                onOpenNotifications = {
                                                    if (selectedNavPage != AppNavPage.NOTIFICATIONS) previousNavPage = selectedNavPage
                                                    selectedNavPage = AppNavPage.NOTIFICATIONS
                                                },
                                                onOpenAddPersonnel = { personnelToEdit = null; showAddEditDialog = true },
                                                onOpenAddLeave = openAddLeaveFor,
                                                onOpenScheduledLeaves = { showScheduledLeavesDialog = true },
                                                onOpenDirectoryCalendar = { showDirectoryCalendarDialog = true },
                                                onOpenFilterDialog = { showFilterSortDialog = true },
                                                onSelectPersonDetail = { selectedDetailPersonnelId = it },
                                                onEditPersonnel = { personnelToEdit = it; showAddEditDialog = true },
                                                onDeletePersonnel = { personnelToDelete = it },
                                                onViewHistory = { personnelForHistory = it },
                                                onExtendLeave = { personnelToExtend = it },
                                                onSwipeDeleted = { lastSwipeDeletedPerson = it; swipeUndoTicket++ }
                                            )
                                            AppNavPage.RECORDS -> RecordsListPane(
                                                viewModel = viewModel, recordsListState = recordsListState,
                                                scope = scope, personnelList = personnelList,
                                                allPersonnelList = allPersonnelList, dutyReferenceMap = dutyReferenceMap,
                                                lastShortLeaveMap = lastShortLeaveMap,
                                                upcomingScheduledLeavesMap = upcomingScheduledLeavesMap,
                                                stats = stats, cloudSyncState = cloudSyncState,
                                                recentSearches = recentSearches, searchQuery = searchQuery,
                                                selectedRank = selectedRank, selectedStatus = selectedStatus,
                                                currentSort = currentSort, personnelViewMode = personnelViewMode,
                                                dutyThreshold = dutyThreshold, trashedCount = trashedCount,
                                                isReadOnlyUser = isReadOnlyUser, isDarkMode = isDarkMode,
                                                effectiveContainerDark = effectiveContainerDark,
                                                activeThemePreset = activeThemePreset,
                                                isDynamicAnimationsEnabled = isDynamicAnimationsEnabled,
                                                isRecordsSearchExpanded = isRecordsSearchExpanded,
                                                currentLang = currentLang, contentMaxWidth = contentMaxWidth,
                                                horizontalPadding = horizontalPadding, topBarClearance = topBarClearance,
                                                bottomListSpacer = bottomListSpacer,
                                                onOpenFilterSort = { showFilterSortDialog = true },
                                                onOpenTrashBin = { showTrashBinDialog = true },
                                                onOpenDirectoryCalendar = { showDirectoryCalendarDialog = true },
                                                onSelectPersonDetail = { selectedDetailPersonnelId = it },
                                                onQuickAddLeave = { id -> openAddLeaveFor(id, false) },
                                                onSwipeDeleted = { lastSwipeDeletedPerson = it; swipeUndoTicket++ }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        val isAddFabVisible = !showFullScreenDetail && selectedNavPage == AppNavPage.RECORDS && !isReadOnlyUser
                        MainAppSwipeUndoBanner(
                            visible = !isReadOnlyUser,
                            deletedPerson = lastSwipeDeletedPerson,
                            bottomOffset = bottomDockClearance + if (isAddFabVisible) 80.dp else 14.dp,
                            isDarkMode = isDarkMode,
                            currentLang = currentLang,
                            onUndo = { deletedPerson ->
                                viewModel.restorePersonnelFromTrash(deletedPerson)
                                lastSwipeDeletedPerson = null
                                Toast.makeText(context, AppStrings.get("trash_restored_toast", currentLang), Toast.LENGTH_SHORT).show()
                            },
                            onOpenTrash = {
                                lastSwipeDeletedPerson = null
                                showTrashBinDialog = true
                            },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
    }

    DashboardDialogsHost(
        context = context, viewModel = viewModel, isReadOnlyUser = isReadOnlyUser,
        isDarkMode = isDarkMode, isDynamicAnimationsEnabled = isDynamicAnimationsEnabled,
        isNoScreenshotEnabled = isNoScreenshotEnabled, effectiveNoScreenshot = effectiveNoScreenshot,
        currentLang = currentLang, allPersonnelList = allPersonnelList, allLeavesList = allLeavesList,
        trashedPersonnel = trashedPersonnel, uniqueRanks = uniqueRanks, stats = stats,
        currentSort = currentSort, selectedStatus = selectedStatus, selectedRank = selectedRank,
        appUpdateState = appUpdateState, showUpdateDialog = showUpdateDialog,
        cloudSelectionPersonnel = cloudSelectionPersonnel, isCloudSelectionLoading = isCloudSelectionLoading,
        cloudSelectionError = cloudSelectionError, selectedUserPersonnelIdState = selectedUserPersonnelIdState,
        showAddEditDialog = showAddEditDialog, personnelToEdit = personnelToEdit,
        onDismissAddEditDialog = { showAddEditDialog = false; personnelToEdit = null },
        showAddLeaveDialog = showAddLeaveDialog, quickLeavePersonnelId = quickLeavePersonnelId,
        onDismissAddLeaveDialog = { showAddLeaveDialog = false; addLeaveInitialFutureMode = false; quickLeavePersonnelId = null },
        onOpenAddPersonnelFromLeave = { personnelToEdit = null; showAddEditDialog = true },
        onRequestExtendFromLeave = { target ->
            showAddLeaveDialog = false; addLeaveInitialFutureMode = false; quickLeavePersonnelId = null
            personnelToExtend = target
        },
        personnelForHistory = personnelForHistory, onDismissHistory = { personnelForHistory = null },
        onOpenExtendRecordFromHistory = { historyRecordToExtend = it },
        personnelToExtend = personnelToExtend, onDismissExtendPersonnel = { personnelToExtend = null },
        historyRecordToExtend = historyRecordToExtend, onDismissExtendHistoryRecord = { historyRecordToExtend = null },
        personnelToDelete = personnelToDelete, onDismissDeletePersonnel = { personnelToDelete = null },
        showFilterSortDialog = showFilterSortDialog, onDismissFilterSortDialog = { showFilterSortDialog = false },
        showDeveloperDialog = showDeveloperDialog, onDismissDeveloperDialog = { showDeveloperDialog = false },
        showExportDialog = showExportDialog, onDismissExportDialog = { showExportDialog = false },
        showResetConfirmDialog = showResetConfirmDialog, onDismissResetConfirmDialog = { showResetConfirmDialog = false },
        showTrashBinDialog = showTrashBinDialog, onDismissTrashBinDialog = { showTrashBinDialog = false },
        showUserPersonaPickerDialog = showUserPersonaPickerDialog, onDismissUserPersonaPickerDialog = { showUserPersonaPickerDialog = false },
        allPermanenceAssignments = allPermanenceAssignments, addLeaveInitialFutureMode = addLeaveInitialFutureMode,
        showScheduledLeavesDialog = showScheduledLeavesDialog, upcomingScheduledLeavesMap = upcomingScheduledLeavesMap,
        onDismissScheduledLeavesDialog = { showScheduledLeavesDialog = false },
        onSelectPersonFromScheduledLeaves = { selectedDetailPersonnelId = it },
        onOpenScheduleFutureLeaveFromList = { openAddLeaveFor(null, true) },
        showDirectoryCalendarDialog = showDirectoryCalendarDialog,
        initialCalendarPersonnel = if (isReadOnlyUser) selectedUserPersonnel else (adminOwnPersonnel ?: allPersonnelList.firstOrNull()),
        dutyThresholdDays = dutyThreshold, todayMillis = todayMillis,
        onDismissDirectoryCalendarDialog = { showDirectoryCalendarDialog = false },
        onSignOutUser = handleSwitchRole
    )
}
