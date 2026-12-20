package com.example.ui.screens

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.fragment.app.FragmentActivity
import com.example.ui.components.LiquidGlassActionButton
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SyncDialogLiquidGlassWindow
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlassDialogShell
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.BiometricAuthHelper
import com.example.util.SyncDialogSecureWindow


@Composable
internal fun ClearPersonnelConfirmationDialog(
    isDarkMode: Boolean,
    animationsEnabled: Boolean,
    isNoScreenshotEnabled: Boolean,
    currentLang: AppLanguage,
    onDismiss: () -> Unit,
    onConfirmedWithBiometric: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var authError by remember { mutableStateOf<String?>(null) }

    val enterState = remember { MutableTransitionState(!animationsEnabled).apply { targetState = true } }

    fun launchBiometricVerification() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        authError = null
        val activity = context.findFragmentActivity()
        if (activity == null || !BiometricAuthHelper.isBiometricOrDeviceCredentialAvailable(context)) {
            authError = AppStrings.get("room_clear_biometric_unavailable", currentLang)
            return
        }
        BiometricAuthHelper.authenticate(
            activity = activity,
            title = AppStrings.get("room_clear_biometric_title", currentLang),
            subtitle = AppStrings.get("room_clear_biometric_subtitle", currentLang),
            defaultError = AppStrings.get("biometric_default_error", currentLang),
            onSuccess = {
                onConfirmedWithBiometric()
            },
            onError = { err ->
                authError = err.ifBlank { AppStrings.get("biometric_default_error", currentLang) }
            },
            onFailed = {
                authError = AppStrings.get("biometric_auth_failed", currentLang)
            }
        )
    }

    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val cardShape = RoundedCornerShape(28.dp)
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SyncDialogSecureWindow(isNoScreenshotEnabled)
        SyncDialogLiquidGlassWindow()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visibleState = enterState,
                enter = if (animationsEnabled) {
                    fadeIn(tween(240)) + scaleIn(
                        initialScale = 0.88f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
                    )
                } else androidx.compose.animation.EnterTransition.None
            ) {
                Surface(
                    shape = cardShape,
                    color = Color.Transparent,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                        .liquidGlassDialogShell(
                            shape = cardShape,
                            cornerRadius = 28.dp,
                            isDark = effectiveDark,
                            primaryAccent = RedDanger,
                            secondaryAccent = RedDanger
                        )
                        .testTag("room_clear_confirm_dialog")
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.size(68.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .liquidGlassPanel(
                                        shape = CircleShape,
                                        cornerRadius = 28.dp,
                                        isDark = effectiveDark,
                                        accent = RedDanger,
                                        secondaryAccent = Color(0xFFF43F5E),
                                        isSelected = true,
                                        softTintWhenSelected = false
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Fingerprint,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(if (effectiveDark) Color(0xFF101827) else Color.White)
                                    .padding(2.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFF59E0B)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Box(
                            modifier = Modifier.liquidGlassPanel(
                                shape = RoundedCornerShape(999.dp),
                                cornerRadius = 50.dp,
                                isDark = effectiveDark,
                                accent = RedDanger,
                                secondaryAccent = RedDanger,
                                isSelected = true,
                                softTintWhenSelected = true
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = RedDanger,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = AppStrings.get("room_clear_biometric_badge", currentLang),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (effectiveDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = AppStrings.get("room_clear_confirm_title", currentLang),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassPanel(
                                    shape = RoundedCornerShape(16.dp),
                                    cornerRadius = 16.dp,
                                    isDark = effectiveDark,
                                    accent = RedDanger,
                                    secondaryAccent = RedDanger
                                )
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = AppStrings.get("room_clear_confirm_desc", currentLang),
                                style = MaterialTheme.typography.bodySmall,
                                color = textSecondary,
                                textAlign = TextAlign.Center,
                                lineHeight = 19.sp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        AnimatedVisibility(visible = authError != null) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .liquidGlassPanel(
                                            shape = RoundedCornerShape(12.dp),
                                            cornerRadius = 12.dp,
                                            isDark = effectiveDark,
                                            accent = RedDanger,
                                            secondaryAccent = RedDanger,
                                            isSelected = true,
                                            softTintWhenSelected = true
                                        )
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = authError.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (effectiveDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LiquidGlassActionButton(
                                text = AppStrings.get("cancel", currentLang),
                                onClick = onDismiss,
                                isDark = effectiveDark,
                                primaryAccent = if (effectiveDark) CyanGlow else VibrantCyan,
                                secondaryAccent = RoyalBlueAccent,
                                isPrimary = false,
                                modifier = Modifier
                                    .weight(0.9f)
                                    .testTag("room_clear_cancel_btn")
                            )

                            LiquidGlassActionButton(
                                text = AppStrings.get("room_clear_verify_btn", currentLang),
                                onClick = { launchBiometricVerification() },
                                isDark = effectiveDark,
                                primaryAccent = Color(0xFFDC2626),
                                secondaryAccent = Color(0xFFF43F5E),
                                icon = Icons.Default.Fingerprint,
                                isPrimary = true,
                                modifier = Modifier
                                    .weight(1.35f)
                                    .testTag("room_clear_biometric_confirm_btn")
                            )
                        }
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}
