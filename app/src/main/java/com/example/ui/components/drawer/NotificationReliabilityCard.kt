package com.example.ui.components

import android.content.Context
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.cloud.RespiteFcmTokenSync
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.NotificationReliabilityHelper
import com.example.worker.DailyAlertScheduler

@Composable
internal fun NotificationReliabilityCard(
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    accentCyan: Color,
    context: Context,
    haptic: HapticFeedback
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var snapshot by remember(context) {
        mutableStateOf(NotificationReliabilityHelper.snapshot(context))
    }
    var isSyncingFcm by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                snapshot = NotificationReliabilityHelper.snapshot(context)
                DailyAlertScheduler.scheduleDailyCheck(context.applicationContext)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val okColor = Color(0xFF10B981)
    val warnColor = Color(0xFFF59E0B)
    val dividerColor = if (isDarkMode) Color(0x2294A3B8) else Color(0xFFE2E8F0)
    val headerAccent = if (snapshot.allLocalChecksPassing) okColor else warnColor

    Box(modifier = Modifier.testTag("notif_reliability_card")) {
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
                        .background(headerAccent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (snapshot.allLocalChecksPassing) {
                            Icons.Default.VerifiedUser
                        } else {
                            Icons.Default.WarningAmber
                        },
                        contentDescription = null,
                        tint = headerAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = AppStrings.get("notif_reliability_title", currentLang),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDarkMode) Color.White else Color(0xFF0F172A)
                )
            }

            Surface(
                shape = RoundedCornerShape(50.dp),
                color = headerAccent.copy(alpha = if (isDarkMode) 0.18f else 0.12f),
                border = BorderStroke(1.dp, headerAccent.copy(alpha = 0.35f))
            ) {
                Text(
                    text = AppStrings.get(
                        if (snapshot.allLocalChecksPassing) "notif_reliability_status_ok"
                        else "notif_reliability_status_action",
                        currentLang
                    ),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = headerAccent,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = AppStrings.get("notif_reliability_sub", currentLang),
            fontSize = 11.sp,
            lineHeight = 16.sp,
            color = if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF64748B)
        )

        Spacer(modifier = Modifier.height(10.dp))

        ReliabilityCheckRow(
            icon = Icons.Default.NotificationsActive,
            title = AppStrings.get("notif_reliability_popup_title", currentLang),
            subtitle = AppStrings.get("notif_reliability_popup_sub", currentLang),
            isPassing = snapshot.notificationsEnabled && snapshot.urgentChannelHighImportance,
            statusLabel = AppStrings.get(
                if (snapshot.notificationsEnabled && snapshot.urgentChannelHighImportance) {
                    "notif_reliability_status_ok"
                } else {
                    "notif_reliability_action_fix"
                },
                currentLang
            ),
            isDarkMode = isDarkMode,
            accentColor = accentCyan,
            buttonTag = "notif_fix_popup_btn",
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                NotificationReliabilityHelper.openNotificationChannelSettings(context)
            }
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(vertical = 4.dp))
            ReliabilityCheckRow(
                icon = Icons.Default.AlarmOn,
                title = AppStrings.get("notif_reliability_exact_alarm_title", currentLang),
                subtitle = AppStrings.get("notif_reliability_exact_alarm_sub", currentLang),
                isPassing = snapshot.canScheduleExactAlarms,
                statusLabel = AppStrings.get(
                    if (snapshot.canScheduleExactAlarms) "notif_reliability_status_ok"
                    else "notif_reliability_action_fix",
                    currentLang
                ),
                isDarkMode = isDarkMode,
                accentColor = accentCyan,
                buttonTag = "notif_fix_exact_alarm_btn",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    NotificationReliabilityHelper.openExactAlarmSettings(context)
                }
            )
        }

        HorizontalDivider(color = dividerColor, modifier = Modifier.padding(vertical = 4.dp))
        ReliabilityCheckRow(
            icon = Icons.Default.BatteryChargingFull,
            title = AppStrings.get("notif_reliability_battery_title", currentLang),
            subtitle = AppStrings.get("notif_reliability_battery_sub", currentLang),
            isPassing = snapshot.ignoringBatteryOptimizations,
            statusLabel = AppStrings.get(
                if (snapshot.ignoringBatteryOptimizations) "notif_reliability_status_ok"
                else "notif_reliability_action_fix",
                currentLang
            ),
            isDarkMode = isDarkMode,
            accentColor = accentCyan,
            buttonTag = "notif_fix_battery_btn",
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                NotificationReliabilityHelper.openBatteryOptimizationSettings(context)
            }
        )

        HorizontalDivider(color = dividerColor, modifier = Modifier.padding(vertical = 4.dp))
        ReliabilityCheckRow(
            icon = if (snapshot.fcmTokenSynced) Icons.Default.CloudDone else Icons.Default.Sync,
            title = AppStrings.get("notif_reliability_push_title", currentLang),
            subtitle = AppStrings.get(
                if (snapshot.fcmTokenSynced) "notif_reliability_push_ready_sub"
                else "notif_reliability_push_pending_sub",
                currentLang
            ),
            isPassing = snapshot.fcmTokenSynced,
            statusLabel = AppStrings.get(
                when {
                    isSyncingFcm -> "notif_reliability_push_sync_btn"
                    snapshot.fcmTokenSynced -> "notif_reliability_push_synced_badge"
                    else -> "notif_reliability_push_sync_btn"
                },
                currentLang
            ),
            isDarkMode = isDarkMode,
            accentColor = accentCyan,
            buttonTag = "notif_fcm_status_row",
            onClick = {
                if (!isSyncingFcm) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    isSyncingFcm = true
                    RespiteFcmTokenSync.syncCurrentTokenAsync(
                        context = context.applicationContext,
                        force = true
                    ) { _ ->
                        isSyncingFcm = false
                        snapshot = NotificationReliabilityHelper.snapshot(context)
                    }
                }
            }
        )
    }
    }
}

@Composable
private fun ReliabilityCheckRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isPassing: Boolean,
    statusLabel: String,
    isDarkMode: Boolean,
    accentColor: Color,
    buttonTag: String,
    onClick: () -> Unit
) {
    val badgeColor = if (isPassing) Color(0xFF10B981) else accentColor
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        ) {
            Icon(
                imageVector = if (isPassing) Icons.Default.CheckCircle else icon,
                contentDescription = null,
                tint = badgeColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = title,
                    fontSize = 11.8.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isDarkMode) Color.White else Color(0xFF0F172A)
                )
                Text(
                    text = subtitle,
                    fontSize = 10.2.sp,
                    lineHeight = 14.sp,
                    color = if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF64748B)
                )
            }
        }

        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(10.dp),
            color = badgeColor.copy(alpha = if (isDarkMode) 0.18f else 0.10f),
            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f)),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag(buttonTag)
        ) {
            Text(
                text = statusLabel,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = badgeColor,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}
