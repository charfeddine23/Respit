package com.example.ui.components

import android.content.Context

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.util.Locale


@Composable
internal fun SettingsSecurityPage(
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    accentCyan: Color,
    dividerColor: Color,
    isFullScreenPage: Boolean,
    topBarClearance: Dp,
    bottomDockClearance: Dp,
    context: Context,
    haptic: HapticFeedback,
    isBiometricEnabled: Boolean,
    isNoScreenshotEnabled: Boolean,
    onToggleBiometric: (Boolean) -> Unit,
    onToggleNoScreenshot: (Boolean) -> Unit,
    onLockNow: () -> Unit,
    onBack: () -> Unit
) {
val secScroll = rememberScrollState()
Column(
    modifier = Modifier
        .fillMaxHeight()
        .fillMaxWidth()
        .verticalScroll(secScroll)
        .padding(16.dp)
        .testTag("settings_security_page"),
    verticalArrangement = Arrangement.spacedBy(12.dp)
) {
    if (isFullScreenPage && topBarClearance > 0.dp) {
        Spacer(modifier = Modifier.height(topBarClearance))
    }
    SettingsSubPageHeader(
        title = AppStrings.get("settings_cat_security", currentLang),
        subtitle = AppStrings.get("settings_cat_security_sub", currentLang),
        icon = Icons.Default.Shield,
        accentColor = Color(0xFF10B981),
        isDarkMode = isDarkMode,
        backContentDesc = AppStrings.get("back", currentLang),
        haptic = haptic,
        onBack = onBack
    )

    CleanSettingsCard(isDarkMode = isDarkMode) {
        TactileSwitchSettingRow(
            icon = Icons.Default.Fingerprint,
            iconTint = accentCyan,
            title = AppStrings.get("biometric_lock_title", currentLang),
            subtitle = AppStrings.get(
                if (isBiometricEnabled) "biometric_lock_active_sub" else "biometric_lock_inactive_sub",
                currentLang
            ),
            subtitleColor = if (isBiometricEnabled) Color(0xFF10B981) else null,
            checked = isBiometricEnabled,
            trackColor = accentCyan,
            isDarkMode = isDarkMode,
            haptic = haptic,
            switchTag = "drawer_biometric_lock_toggle",
            onToggle = { isChecked ->
                onToggleBiometric(isChecked)
                Toast.makeText(
                    context,
                    AppStrings.get(
                        if (isChecked) "biometric_lock_enabled_toast" else "biometric_lock_disabled_toast",
                        currentLang
                    ),
                    Toast.LENGTH_SHORT
                ).show()
            }
        )

        AnimatedVisibility(
            visible = isBiometricEnabled,
            enter = expandVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 380f,
                    visibilityThreshold = IntSize.VisibilityThreshold
                )
            ) + fadeIn(tween(200)),
            exit = shrinkVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 440f,
                    visibilityThreshold = IntSize.VisibilityThreshold
                )
            ) + fadeOut(tween(140))
        ) {
            Column {
                Spacer(modifier = Modifier.height(6.dp))
                TactileActionPillButton(
                    text = AppStrings.get("lock_now_btn", currentLang),
                    icon = Icons.Default.Lock,
                    accentColor = accentCyan,
                    isFilled = false,
                    isDarkMode = isDarkMode,
                    haptic = haptic,
                    onClick = onLockNow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drawer_lock_now_button")
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
        }

        HorizontalDivider(color = dividerColor)
        Spacer(modifier = Modifier.height(4.dp))

        TactileSwitchSettingRow(
            icon = Icons.Default.VisibilityOff,
            iconTint = Color(0xFF10B981),
            title = AppStrings.get("no_screenshot_title", currentLang),
            subtitle = AppStrings.get(
                if (isNoScreenshotEnabled) "no_screenshot_active_sub" else "no_screenshot_inactive_sub",
                currentLang
            ),
            subtitleColor = if (isNoScreenshotEnabled) Color(0xFF10B981) else null,
            checked = isNoScreenshotEnabled,
            enabled = true,
            trackColor = Color(0xFF10B981),
            isDarkMode = isDarkMode,
            haptic = haptic,
            switchTag = "drawer_no_screenshot_toggle",
            onToggle = { isChecked ->
                onToggleNoScreenshot(isChecked)
                Toast.makeText(
                    context,
                    AppStrings.get(
                        if (isChecked) "no_screenshot_enabled_toast" else "no_screenshot_disabled_toast",
                        currentLang
                    ),
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }

    if (isFullScreenPage) {
        Spacer(modifier = Modifier.height(maxOf(bottomDockClearance + 24.dp, 108.dp)))
    }
}
}

@Composable
internal fun SettingsNotificationsPage(
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    effectiveDark: Boolean,
    accentCyan: Color,
    isFullScreenPage: Boolean,
    topBarClearance: Dp,
    bottomDockClearance: Dp,
    context: Context,
    haptic: HapticFeedback,
    isReadOnly: Boolean,
    dutyThreshold: Int,
    userNotificationHour: Int,
    userNotificationMinute: Int,
    onSaveThreshold: (Int) -> Unit,
    onSaveUserNotificationSchedule: (Int, Int) -> Unit,
    onCheckNotifications: () -> Unit,
    onBack: () -> Unit
) {
val notifScroll = rememberScrollState()
Column(
    modifier = Modifier
        .fillMaxHeight()
        .fillMaxWidth()
        .verticalScroll(notifScroll)
        .padding(16.dp)
        .testTag("settings_notifications_page"),
    verticalArrangement = Arrangement.spacedBy(12.dp)
) {
    if (isFullScreenPage && topBarClearance > 0.dp) {
        Spacer(modifier = Modifier.height(topBarClearance))
    }
    SettingsSubPageHeader(
        title = AppStrings.get("settings_cat_notifications", currentLang),
        subtitle = AppStrings.get("settings_cat_notifications_sub", currentLang),
        icon = Icons.Default.NotificationsActive,
        accentColor = accentCyan,
        isDarkMode = isDarkMode,
        backContentDesc = AppStrings.get("back", currentLang),
        haptic = haptic,
        onBack = onBack
    )

    // 4.1 Check / Scan Notifications
    DrawerNavigationItem(
        icon = Icons.Default.NotificationsActive,
        iconTint = accentCyan,
        title = AppStrings.get("check_notifications", currentLang),
        subtitle = AppStrings.get("drawer_notif_sub", currentLang),
        isDarkMode = isDarkMode,
        haptic = haptic,
        onClick = onCheckNotifications,
        trailingContent = {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = accentCyan,
                modifier = Modifier.size(20.dp)
            )
        },
        testTag = "drawer_notifications_item"
    )

    // 4.1.5 Notification Reliability & Instant Push Checks
    NotificationReliabilityCard(
        currentLang = currentLang,
        isDarkMode = isDarkMode,
        accentCyan = accentCyan,
        context = context,
        haptic = haptic
    )

    // 4.2 Leave Eligibility Threshold (Days) Slider & Quick Presets (Isolated per role profile)
    CleanSettingsCard(isDarkMode = isDarkMode) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF10B981).copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.EventAvailable,
                        contentDescription = null,
                        tint = Color(0xFF10B981),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = AppStrings.get("duty_threshold_title", currentLang),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDarkMode) Color.White else Color(0xFF0F172A)
                )
            }
            Surface(
                shape = RoundedCornerShape(50.dp),
                color = accentCyan.copy(alpha = if (isDarkMode) 0.20f else 0.12f),
                border = BorderStroke(1.dp, accentCyan.copy(alpha = 0.4f))
            ) {
                Text(
                    text = "$dutyThreshold ${AppStrings.get("days", currentLang)}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentCyan,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = AppStrings.get("duty_threshold_desc", currentLang),
            fontSize = 11.sp,
            lineHeight = 16.sp,
            color = if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF64748B)
        )

        Slider(
            value = dutyThreshold.toFloat(),
            onValueChange = { newVal ->
                if (isReadOnly) return@Slider
                val rounded = newVal.toInt()
                if (rounded != dutyThreshold) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onSaveThreshold(rounded)
            },
            enabled = !isReadOnly,
            valueRange = 10f..180f,
            steps = 33,
            colors = SliderDefaults.colors(
                thumbColor = accentCyan,
                activeTrackColor = accentCyan,
                inactiveTrackColor = if (isDarkMode) Color(0x33475569) else Color(0xFFE2E8F0)
            ),
            modifier = Modifier.testTag("threshold_slider")
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(30, 45, 60, 90).forEach { preset ->
                val selected = dutyThreshold == preset
                FilterChip(
                    selected = selected,
                    enabled = !isReadOnly,
                    onClick = {
                        if (isReadOnly) return@FilterChip
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSaveThreshold(preset)
                    },
                    label = {
                        Text(
                            text = "$preset",
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            maxLines = 1
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("threshold_preset_$preset"),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = if (isDarkMode) Color(0x33334155) else Color(0xFFF1F5F9),
                        selectedContainerColor = accentCyan,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        if (isReadOnly) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = AppStrings.get("duty_threshold_readonly_note", currentLang),
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = accentCyan,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("duty_threshold_readonly_note")
            )
        }
    }

    // 4.3 Daily User Notification Time (Admin-editable, read-only for User)
    CleanSettingsCard(isDarkMode = isDarkMode) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_user_notif_time_card"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(RoyalBlueAccent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = RoyalBlueAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = AppStrings.get("user_notif_schedule_title", currentLang),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDarkMode) Color.White else Color(0xFF0F172A)
                )
            }
            Surface(
                shape = RoundedCornerShape(50.dp),
                color = RoyalBlueAccent.copy(alpha = if (isDarkMode) 0.22f else 0.12f),
                border = BorderStroke(1.dp, RoyalBlueAccent.copy(alpha = 0.4f)),
                modifier = Modifier.testTag("user_notif_time_badge")
            ) {
                Text(
                    text = String.format(Locale.US, "%02d:%02d", userNotificationHour, userNotificationMinute),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = RoyalBlueAccent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = AppStrings.get("user_notif_schedule_desc", currentLang),
            fontSize = 11.sp,
            lineHeight = 16.sp,
            color = if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF64748B)
        )

        if (!isReadOnly) {
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Hour Adjuster
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .liquidGlassPanel(
                            shape = RoundedCornerShape(14.dp),
                            cornerRadius = 14.dp,
                            isDark = effectiveDark,
                            accent = RoyalBlueAccent,
                            secondaryAccent = accentCyan
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = AppStrings.get("user_notif_hour_label", currentLang),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF64748B)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val nextHour = (userNotificationHour + 23) % 24
                                    onSaveUserNotificationSchedule(nextHour, userNotificationMinute)
                                },
                                shape = CircleShape,
                                color = RoyalBlueAccent.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("notif_hour_minus")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Remove,
                                        contentDescription = AppStrings.get("user_notif_hour_label", currentLang),
                                        tint = RoyalBlueAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = String.format(Locale.US, "%02d", userNotificationHour),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isDarkMode) Color.White else Color(0xFF0F172A)
                            )
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val nextHour = (userNotificationHour + 1) % 24
                                    onSaveUserNotificationSchedule(nextHour, userNotificationMinute)
                                },
                                shape = CircleShape,
                                color = RoyalBlueAccent.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("notif_hour_plus")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = AppStrings.get("user_notif_hour_label", currentLang),
                                        tint = RoyalBlueAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Minute Adjuster
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .liquidGlassPanel(
                            shape = RoundedCornerShape(14.dp),
                            cornerRadius = 14.dp,
                            isDark = effectiveDark,
                            accent = RoyalBlueAccent,
                            secondaryAccent = accentCyan
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = AppStrings.get("user_notif_minute_label", currentLang),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF64748B)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val nextMinute = (userNotificationMinute + 55) % 60
                                    onSaveUserNotificationSchedule(userNotificationHour, nextMinute)
                                },
                                shape = CircleShape,
                                color = RoyalBlueAccent.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("notif_minute_minus")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Remove,
                                        contentDescription = AppStrings.get("user_notif_minute_label", currentLang),
                                        tint = RoyalBlueAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = String.format(Locale.US, "%02d", userNotificationMinute),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isDarkMode) Color.White else Color(0xFF0F172A)
                            )
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val nextMinute = (userNotificationMinute + 5) % 60
                                    onSaveUserNotificationSchedule(userNotificationHour, nextMinute)
                                },
                                shape = CircleShape,
                                color = RoyalBlueAccent.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("notif_minute_plus")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = AppStrings.get("user_notif_minute_label", currentLang),
                                        tint = RoyalBlueAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(19, 20, 21, 22).forEach { presetHour ->
                    val selected = userNotificationHour == presetHour && userNotificationMinute == 0
                    FilterChip(
                        selected = selected,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSaveUserNotificationSchedule(presetHour, 0)
                            Toast.makeText(
                                context,
                                AppStrings.get("user_notif_saved_toast", currentLang),
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        label = {
                            Text(
                                text = "$presetHour:00",
                                fontSize = 10.5.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                maxLines = 1
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("notif_preset_${presetHour}_00"),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = if (isDarkMode) Color(0x33334155) else Color(0xFFF1F5F9),
                            selectedContainerColor = RoyalBlueAccent,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            if (userNotificationHour != 20 || userNotificationMinute != 0) {
                Spacer(modifier = Modifier.height(6.dp))
                TactileActionPillButton(
                    text = AppStrings.get("user_notif_reset_default", currentLang),
                    icon = Icons.Default.RestartAlt,
                    accentColor = RoyalBlueAccent,
                    isFilled = false,
                    isDarkMode = isDarkMode,
                    haptic = haptic,
                    onClick = {
                        onSaveUserNotificationSchedule(20, 0)
                        Toast.makeText(
                            context,
                            AppStrings.get("user_notif_saved_toast", currentLang),
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notif_reset_default_btn")
                )
            }
        } else {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = String.format(
                    Locale.US,
                    AppStrings.get("user_notif_schedule_readonly_note", currentLang),
                    userNotificationHour,
                    userNotificationMinute
                ),
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = RoyalBlueAccent,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("user_notif_schedule_readonly_note")
            )
        }
    }

    if (isFullScreenPage) {
        Spacer(modifier = Modifier.height(maxOf(bottomDockClearance + 24.dp, 108.dp)))
    }
}
}
