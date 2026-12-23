package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AppNotification
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.data.formatWilaya
import com.example.ui.AppAccessRole
import com.example.ui.PersonnelViewModel
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EligibleDeepRed
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SyncDialogLiquidGlassWindow
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.liquidGlassDialogShell
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.SyncDialogSecureWindow

@Composable
fun NotificationScreen(
    viewModel: PersonnelViewModel,
    onBack: () -> Unit,
    onSelectPersonnel: ((Long) -> Unit)? = null,
    isReadOnly: Boolean = false,
    topBarClearance: Dp = 0.dp,
    bottomDockClearance: Dp = 0.dp
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val currentLang by viewModel.currentLanguage.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val activePreset = LocalThemePreset.current
    val effectiveDark = activePreset?.isDark ?: isDarkMode
    val primaryAccent = activePreset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val secondaryAccent = activePreset?.secondary ?: RoyalBlueAccent
    val textPrimary = activePreset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = activePreset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val allPersonnel by viewModel.allPersonnel.collectAsStateWithLifecycle()
    val isDynamicAnimationsEnabled by viewModel.isDynamicAnimationsEnabled.collectAsStateWithLifecycle()
    val isNoScreenshotEnabled by viewModel.isNoScreenshotEnabled.collectAsStateWithLifecycle()
    val currentAccessRole by viewModel.currentAccessRole.collectAsStateWithLifecycle()
    val selectedUserPersonnel by viewModel.selectedUserPersonnel.collectAsStateWithLifecycle()

    var showClearAllConfirmDialog by remember { mutableStateOf(false) }
    var selectedNotificationForPopup by remember { mutableStateOf<AppNotification?>(null) }

    val urgentCount = remember(notifications) {
        notifications.count { it.type == "OVERDUE" || it.type == "RETURNING_TODAY" }
    }

    val statusTopDp = with(LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() }
    val effectiveTopClearance = maxOf(topBarClearance, statusTopDp) + 4.dp

    CompositionLocalProvider(
        LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = effectiveTopClearance)
                .testTag("notifications_scaffold")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 840.dp)
                        .liquidGlass(
                            shape = RoundedCornerShape(22.dp),
                            elevation = 5.dp,
                            borderAlpha = 0.9f,
                            isDark = effectiveDark,
                            cornerRadius = 22.dp
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (urgentCount > 0) RedDanger else primaryAccent
                                        )
                                )
                                Spacer(modifier = Modifier.width(7.dp))
                                Text(
                                    text = AppStrings.get("notifications_page_title", currentLang),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (notifications.isNotEmpty()) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    val badgeTint = if (urgentCount > 0) RedDanger else primaryAccent
                                    Box(
                                        modifier = Modifier.liquidGlassPanel(
                                            shape = RoundedCornerShape(50.dp),
                                            cornerRadius = 50.dp,
                                            isDark = effectiveDark,
                                            accent = badgeTint,
                                            secondaryAccent = badgeTint,
                                            isSelected = true,
                                            softTintWhenSelected = true
                                        )
                                    ) {
                                        Text(
                                            text = "${notifications.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = badgeTint,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        TactileCircleActionButton(
                            icon = Icons.Default.Refresh,
                            contentDescription = AppStrings.get("refresh", currentLang),
                            tint = primaryAccent,
                            isDark = effectiveDark,
                            haptic = haptic,
                            onClick = {
                                val count = viewModel.checkUpcomingNotifications()
                                Toast.makeText(
                                    context,
                                    "${AppStrings.get("notifications_checked", currentLang)} ($count)",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier.testTag("notifications_refresh_button")
                        )

                        if (notifications.isNotEmpty()) {
                            Spacer(modifier = Modifier.width(6.dp))
                            TactileCircleActionButton(
                                icon = Icons.Default.ClearAll,
                                contentDescription = AppStrings.get("clear_all", currentLang),
                                tint = RedDanger,
                                isDark = effectiveDark,
                                haptic = haptic,
                                onClick = { showClearAllConfirmDialog = true },
                                modifier = Modifier.testTag("notifications_clear_all_button")
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp)
                    ) {
                        if (currentAccessRole == AppAccessRole.USER || isReadOnly) {
                            val scopedTargetName = selectedUserPersonnel?.let {
                                "${formatRank(it.rank, currentLang)} / ${it.getLocalizedName(currentLang)}"
                            } ?: AppStrings.get("user_select_persona_none", currentLang)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                                    .liquidGlassPanel(
                                        shape = RoundedCornerShape(16.dp),
                                        cornerRadius = 16.dp,
                                        isDark = effectiveDark,
                                        accent = primaryAccent,
                                        secondaryAccent = secondaryAccent,
                                        isSelected = true,
                                        softTintWhenSelected = true
                                    )
                                    .testTag("user_scoped_notifications_banner")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = primaryAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "${AppStrings.get("user_notifications_scoped_hint", currentLang)} • $scopedTargetName",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        if (notifications.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 24.dp, vertical = 20.dp)
                                    .padding(bottom = bottomDockClearance),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 420.dp)
                                        .liquidGlass(
                                            shape = RoundedCornerShape(26.dp),
                                            elevation = 6.dp,
                                            borderAlpha = 0.9f,
                                            isDark = effectiveDark,
                                            cornerRadius = 26.dp
                                        )
                                        .testTag("notifications_empty_state"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 28.dp, vertical = 32.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(72.dp)
                                                .liquidGlassPanel(
                                                    shape = CircleShape,
                                                    cornerRadius = 36.dp,
                                                    isDark = effectiveDark,
                                                    accent = EmeraldSuccess,
                                                    secondaryAccent = VibrantCyan,
                                                    isSelected = true,
                                                    softTintWhenSelected = true
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = EmeraldSuccess,
                                                modifier = Modifier.size(38.dp)
                                            )
                                        }

                                        Text(
                                            text = AppStrings.get("notifications_empty_title", currentLang),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = textPrimary,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("notifications_list"),
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 10.dp,
                                    bottom = maxOf(bottomDockClearance + 24.dp, 116.dp)
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(notifications, key = { it.id }) { notification ->
                                    NotificationCard(
                                        notification = notification,
                                        isDark = effectiveDark,
                                        currentLang = currentLang,
                                        haptic = haptic,
                                        isReadOnly = isReadOnly,
                                        onCardClick = {
                                            viewModel.markNotificationViewed(notification)
                                            selectedNotificationForPopup = notification
                                        },
                                        onTogglePin = { viewModel.togglePinNotification(notification.id) },
                                        onDismiss = {
                                            viewModel.dismissNotification(notification.id)
                                            Toast.makeText(
                                                context,
                                                AppStrings.get("dismiss_notification_toast", currentLang),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        onSelectPersonnel = {
                                            viewModel.markNotificationViewed(notification)
                                            if (notification.personnelId != null && onSelectPersonnel != null) {
                                                onSelectPersonnel(notification.personnelId)
                                                onBack()
                                            }
                                        },
                                        modifier = if (isDynamicAnimationsEnabled) Modifier.animateItem() else Modifier
                                    )
                                }
                            }
                        }
                    }
                }
        }
    }

    // Floating Gradient-Halo Popup when tapping a notification card
    val activePopupNotification = selectedNotificationForPopup
    if (activePopupNotification != null) {
        val linkedPersonnel = remember(activePopupNotification.personnelId, allPersonnel) {
            allPersonnel.find { it.id == activePopupNotification.personnelId }
        }
        NotificationDetailPopup(
            notification = activePopupNotification,
            personnel = linkedPersonnel,
            isDarkMode = effectiveDark,
            animationsEnabled = isDynamicAnimationsEnabled,
            isNoScreenshotEnabled = isNoScreenshotEnabled,
            isReadOnly = isReadOnly,
            currentLang = currentLang,
            haptic = haptic,
            onTogglePin = {
                viewModel.togglePinNotification(activePopupNotification.id)
                selectedNotificationForPopup = activePopupNotification.copy(isPinned = !activePopupNotification.isPinned)
            },
            onConfirmDuty = if (!isReadOnly && linkedPersonnel != null && !linkedPersonnel.isReturnedToDuty) {
                {
                    viewModel.confirmReturnToDuty(linkedPersonnel.id)
                    selectedNotificationForPopup = null
                    Toast.makeText(
                        context,
                        "${AppStrings.get("confirm_duty_btn", currentLang)}: ${formatRank(linkedPersonnel.rank, currentLang)} / ${linkedPersonnel.getLocalizedName(currentLang)}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } else null,
            onEditRecord = if (!isReadOnly && linkedPersonnel != null && onSelectPersonnel != null) {
                {
                    selectedNotificationForPopup = null
                    onSelectPersonnel(linkedPersonnel.id)
                    onBack()
                }
            } else null,
            onDismissPopup = { selectedNotificationForPopup = null }
        )
    }

    // 5%-Transparency Liquid Glass Clear-All Confirmation Dialog
    if (showClearAllConfirmDialog) {
        com.example.ui.components.LiquidGlassConfirmDialog(
            title = AppStrings.get("clear_all_dialog_title", currentLang),
            message = AppStrings.get("clear_all_dialog_desc", currentLang),
            confirmText = AppStrings.get("clear_all_confirm", currentLang),
            cancelText = AppStrings.get("cancel", currentLang),
            icon = Icons.Default.ClearAll,
            accentColor = RedDanger,
            secondaryColor = RedDanger,
            isDarkMode = effectiveDark,
            currentLang = currentLang,
            animationsEnabled = isDynamicAnimationsEnabled,
            isNoScreenshotEnabled = isNoScreenshotEnabled,
            onConfirm = {
                viewModel.clearAllNotifications()
                showClearAllConfirmDialog = false
                Toast.makeText(
                    context,
                    AppStrings.get("clear_all_success_toast", currentLang),
                    Toast.LENGTH_SHORT
                ).show()
            },
            onDismiss = { showClearAllConfirmDialog = false }
        )
    }
}
