package com.example

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.Personnel
import com.example.ui.AppAccessRole
import com.example.ui.PersonnelViewModel
import com.example.ui.components.AppNavPage
import com.example.ui.components.LiquidGlassFloatingCapsule
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalThemePreset
import com.example.util.AppLanguage
import com.example.util.AppStrings

@Composable
internal fun MainAppRecordsFab(
    isDarkMode: Boolean,
    isLivingLuxuryMode: Boolean,
    isDynamicAnimationsEnabled: Boolean,
    currentLang: AppLanguage,
    backdropLayer: GraphicsLayer,
    backdropOffsetInRoot: Offset,
    onClick: () -> Unit
) {
    val fabPreset = LocalThemePreset.current
    val effectiveFabDark = fabPreset?.isDark ?: isDarkMode
    val fabActiveAccent = fabPreset?.primary ?: if (effectiveFabDark) CyanGlow else EmeraldSuccess
    val fabHaptic = LocalHapticFeedback.current
    LiquidGlassFloatingCapsule(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button) {
                fabHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .testTag("add_personnel_fab"),
        isDarkMode = effectiveFabDark,
        activeAccent = fabActiveAccent,
        isLiving = isLivingLuxuryMode && isDynamicAnimationsEnabled,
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

@Composable
internal fun MainAppNotificationDeepLinkEffect(
    openNotificationsSignal: Int,
    openNotificationPersonnelId: Long,
    openNotificationPermanence: Boolean,
    allPersonnelList: List<Personnel>,
    currentAccessRole: AppAccessRole,
    isLocked: Boolean,
    selectedNavPage: AppNavPage,
    onNavigateToPage: (AppNavPage, savePrevious: Boolean) -> Unit,
    onSelectDetailPersonnelId: (Long?) -> Unit,
    onConsumeNotificationDeepLink: () -> Unit
) {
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
                    onSelectDetailPersonnelId(null)
                    onNavigateToPage(AppNavPage.PERMANENCE, false)
                    lastConsumedNotifSignal = openNotificationsSignal
                    onConsumeNotificationDeepLink()
                }
                openNotificationPersonnelId > 0L -> {
                    if (allPersonnelList.any { it.id == openNotificationPersonnelId }) {
                        onNavigateToPage(AppNavPage.DASHBOARD, false)
                        onSelectDetailPersonnelId(openNotificationPersonnelId)
                        lastConsumedNotifSignal = openNotificationsSignal
                        onConsumeNotificationDeepLink()
                    } else if (allPersonnelList.isNotEmpty()) {
                        onNavigateToPage(AppNavPage.NOTIFICATIONS, selectedNavPage != AppNavPage.NOTIFICATIONS)
                        lastConsumedNotifSignal = openNotificationsSignal
                        onConsumeNotificationDeepLink()
                    }
                }
                else -> {
                    onNavigateToPage(AppNavPage.NOTIFICATIONS, selectedNavPage != AppNavPage.NOTIFICATIONS)
                    lastConsumedNotifSignal = openNotificationsSignal
                    onConsumeNotificationDeepLink()
                }
            }
        }
    }
}

@Composable
internal fun MainAppSessionEffects(
    context: Context,
    viewModel: PersonnelViewModel,
    isLocked: Boolean,
    currentAccessRole: AppAccessRole,
    selectedUserPersonnelIdState: Long,
    lastSyncTimeMillis: Long,
    onResumeRefresh: () -> Unit
) {
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.checkUpcomingNotifications()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, isLocked) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    viewModel.refreshDateSensitiveState()
                    viewModel.triggerCloudSyncOnAppEntry()
                    if (!isLocked) viewModel.checkForAppUpdate(manual = false)
                }
                Lifecycle.Event.ON_RESUME -> {
                    onResumeRefresh()
                    viewModel.refreshDateSensitiveState()
                    viewModel.refreshInstallPermissionState()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var hasPromptedNotificationPermission by rememberSaveable { mutableStateOf(false) }
    var hasCheckedAutoUpdateThisSession by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(isLocked, currentAccessRole, selectedUserPersonnelIdState, lastSyncTimeMillis) {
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
}
