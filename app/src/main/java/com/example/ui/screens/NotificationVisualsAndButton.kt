package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EligibleDeepRed
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings

@Composable
internal fun TactileCircleActionButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    isDark: Boolean,
    haptic: HapticFeedback,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDark
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "notifActionBtnScale"
    )
    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        modifier = modifier
            .size(48.dp)
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .liquidGlassPanel(
                shape = RoundedCornerShape(14.dp),
                cornerRadius = 14.dp,
                isDark = effectiveDark,
                accent = tint,
                secondaryAccent = tint,
                isSelected = true,
                softTintWhenSelected = true
            )
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

internal data class NotificationVisualSpec(
    val primaryColor: Color,
    val secondaryColor: Color,
    val icon: ImageVector,
    val label: String
)

@Composable
internal fun rememberNotificationVisualSpec(
    type: String,
    currentLang: AppLanguage
): NotificationVisualSpec {
    val fallbackPrimary = MaterialTheme.colorScheme.primary
    return remember(type, currentLang, fallbackPrimary) {
        when (type) {
            "OVERDUE" -> NotificationVisualSpec(
                primaryColor = Color(0xFFDC2626),
                secondaryColor = Color(0xFFB91C1C),
                icon = Icons.Default.Warning,
                label = AppStrings.get("notif_type_overdue", currentLang)
            )
            "RETURNING_TODAY" -> NotificationVisualSpec(
                primaryColor = fallbackPrimary,
                secondaryColor = fallbackPrimary,
                icon = Icons.Default.NotificationsActive,
                label = AppStrings.get("notif_type_returning_today", currentLang)
            )
            "APPROACHING_RETURN" -> NotificationVisualSpec(
                primaryColor = Color(0xFFD97706),
                secondaryColor = Color(0xFFB45309),
                icon = Icons.Default.Event,
                label = AppStrings.get("notif_type_approaching", currentLang)
            )
            "APPROACHING_START" -> NotificationVisualSpec(
                primaryColor = Color(0xFF059669),
                secondaryColor = Color(0xFF047857),
                icon = Icons.Default.FlightTakeoff,
                label = AppStrings.get("notif_type_leave_start", currentLang)
            )
            "ELIGIBLE" -> NotificationVisualSpec(
                primaryColor = EligibleDeepRed,
                secondaryColor = Color(0xFF7F1D1D),
                icon = Icons.Default.Star,
                label = AppStrings.get("notif_type_eligible", currentLang)
            )
            "PERMANENCE_TODAY" -> NotificationVisualSpec(
                primaryColor = RoyalBlueAccent,
                secondaryColor = CyanGlow,
                icon = Icons.Default.Shield,
                label = AppStrings.get("notif_type_permanence", currentLang)
            )
            "PERMANENCE_TOMORROW" -> NotificationVisualSpec(
                primaryColor = Color(0xFF7C3AED),
                secondaryColor = RoyalBlueAccent,
                icon = Icons.Default.Shield,
                label = AppStrings.get("notif_type_permanence", currentLang)
            )
            else -> NotificationVisualSpec(
                primaryColor = fallbackPrimary,
                secondaryColor = fallbackPrimary,
                icon = Icons.Default.Notifications,
                label = AppStrings.get("notif_type_alert", currentLang)
            )
        }
    }
}
