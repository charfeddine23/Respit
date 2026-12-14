package com.example.ui.components

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DynamicAuroraBackground
import com.example.ui.theme.KufiArabicBrandFontFamily
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.VibrantCyan
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.BiometricAuthHelper
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun BiometricLockScreen(
    onUnlockSuccess: () -> Unit,
    isDarkMode: Boolean = false,
    currentLang: AppLanguage = AppLanguage.ARABIC,
    modifier: Modifier = Modifier,
    animationsEnabled: Boolean = true
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var authErrorFeedback by remember { mutableStateOf<String?>(null) }

    fun triggerBiometricPrompt() {
        authErrorFeedback = null
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        val activity = context.findFragmentActivity()
        if (activity != null) {
            BiometricAuthHelper.authenticate(
                activity = activity,
                title = AppStrings.get("biometric_prompt_title", currentLang),
                subtitle = AppStrings.get("biometric_prompt_subtitle", currentLang),
                defaultError = AppStrings.get("biometric_default_error", currentLang),
                onSuccess = { onUnlockSuccess() },
                onError = { err -> authErrorFeedback = err },
                onFailed = { authErrorFeedback = AppStrings.get("biometric_auth_failed", currentLang) }
            )
        } else {
            authErrorFeedback = AppStrings.get("biometric_default_error", currentLang)
        }
    }

    LaunchedEffect(Unit) {
        triggerBiometricPrompt()
    }

    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val primaryAccent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val secondaryAccent = preset?.secondary ?: RoyalBlueAccent
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color(0xFFF8FAFC) else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF475569)

    val haloPulse: Float = if (animationsEnabled) {
        val infiniteTransition = rememberInfiniteTransition(label = "vaultHaloPulse")
        val value by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "haloBreath"
        )
        value
    } else {
        0.5f
    }

    val medallionCoreBrush = remember(effectiveDark, preset?.id, primaryAccent) {
        if (effectiveDark) {
            Brush.radialGradient(
                colors = listOf(
                    (preset?.surfacePrimary ?: Color(0xFF152236)).copy(alpha = 0.96f),
                    (preset?.backgroundBottom ?: Color(0xFF0A111D)).copy(alpha = 0.98f)
                )
            )
        } else {
            Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.98f),
                    Color(0xFFF1F5F9).copy(alpha = 0.96f)
                )
            )
        }
    }

    val medallionRimBrush = remember(effectiveDark, primaryAccent, secondaryAccent) {
        Brush.linearGradient(
            colors = listOf(
                if (effectiveDark) Color.White.copy(alpha = 0.42f) else Color.White,
                primaryAccent.copy(alpha = if (effectiveDark) 0.72f else 0.52f),
                secondaryAccent.copy(alpha = if (effectiveDark) 0.36f else 0.25f)
            )
        )
    }

    val ctaInteraction = remember { MutableInteractionSource() }
    val isCtaPressed by ctaInteraction.collectIsPressedAsState()
    val ctaScale by animateFloatAsState(
        targetValue = if (isCtaPressed) 0.975f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "biometricCtaScale"
    )

    CompositionLocalProvider(
        LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
    ) {
        Surface(
            modifier = modifier
                .fillMaxSize()
                .testTag("biometric_lock_screen"),
            color = Color.Transparent
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                DynamicAuroraBackground(
                    isDark = effectiveDark,
                    animationsEnabled = animationsEnabled
                )

                // Subtle architectural vignette so the centered vault stands out with depth
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = if (effectiveDark) {
                                    listOf(
                                        Color.Black.copy(alpha = 0.22f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.38f)
                                    )
                                } else {
                                    listOf(
                                        Color.White.copy(alpha = 0.20f),
                                        Color.Transparent,
                                        Color(0xFF0F172A).copy(alpha = 0.05f)
                                    )
                                }
                            )
                        )
                )

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    val availableHeight = maxHeight
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .heightIn(min = availableHeight)
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Top understated security pill
                        Surface(
                            shape = CircleShape,
                            color = if (effectiveDark) {
                                Color.White.copy(alpha = 0.06f)
                            } else {
                                Color.White.copy(alpha = 0.72f)
                            },
                            border = BorderStroke(
                                width = 0.8.dp,
                                color = if (effectiveDark) {
                                    Color.White.copy(alpha = 0.14f)
                                } else {
                                    primaryAccent.copy(alpha = 0.22f)
                                }
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = primaryAccent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = AppStrings.get("biometric_title", currentLang),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = if (currentLang.isRtl) 0.sp else 0.4.sp,
                                    color = textPrimary.copy(alpha = 0.88f)
                                )
                            }
                        }

                        // Central Luxury Vault Medallion + Editorial Brand Copy
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier.size(176.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    val maxR = size.minDimension / 2f
                                    val outerRingR = maxR * 0.94f
                                    val innerRingR = maxR * 0.73f

                                    // Soft ambient radial spotlight
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                primaryAccent.copy(
                                                    alpha = (if (effectiveDark) 0.18f else 0.12f) +
                                                        0.06f * haloPulse
                                                ),
                                                secondaryAccent.copy(alpha = if (effectiveDark) 0.06f else 0.03f),
                                                Color.Transparent
                                            ),
                                            center = center,
                                            radius = maxR
                                        ),
                                        center = center,
                                        radius = maxR
                                    )

                                    // Outer precision bezel hairline
                                    drawCircle(
                                        color = primaryAccent.copy(alpha = if (effectiveDark) 0.20f else 0.22f),
                                        radius = outerRingR,
                                        center = center,
                                        style = Stroke(width = 1.dp.toPx())
                                    )

                                    // Inner fine ring
                                    drawCircle(
                                        color = textPrimary.copy(alpha = if (effectiveDark) 0.12f else 0.10f),
                                        radius = innerRingR,
                                        center = center,
                                        style = Stroke(width = 0.8.dp.toPx())
                                    )

                                    // 12 watch-bezel micro-ticks along the outer ring
                                    val tickInner = outerRingR - 4.dp.toPx()
                                    val tickOuter = outerRingR + 2.dp.toPx()
                                    for (i in 0 until 12) {
                                        val angleRad = (i * 30.0) * PI / 180.0
                                        val cosA = cos(angleRad).toFloat()
                                        val sinA = sin(angleRad).toFloat()
                                        val isCardinal = i % 3 == 0
                                        drawLine(
                                            color = primaryAccent.copy(
                                                alpha = if (isCardinal) 0.45f else 0.18f
                                            ),
                                            start = Offset(
                                                center.x + tickInner * cosA,
                                                center.y + tickInner * sinA
                                            ),
                                            end = Offset(
                                                center.x + tickOuter * cosA,
                                                center.y + tickOuter * sinA
                                            ),
                                            strokeWidth = if (isCardinal) 1.5.dp.toPx() else 0.9.dp.toPx()
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .size(96.dp)
                                        .minimumInteractiveComponentSize()
                                        .shadow(
                                            elevation = if (effectiveDark) 18.dp else 12.dp,
                                            shape = CircleShape,
                                            ambientColor = primaryAccent.copy(alpha = 0.32f),
                                            spotColor = primaryAccent.copy(alpha = 0.35f)
                                        )
                                        .clip(CircleShape)
                                        .background(medallionCoreBrush)
                                        .border(width = 1.5.dp, brush = medallionRimBrush, shape = CircleShape)
                                        .clickable { triggerBiometricPrompt() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.app_logo),
                                        contentDescription = AppStrings.get("app_icon_desc", currentLang),
                                        contentScale = ContentScale.Fit,
                                        colorFilter = ColorFilter.tint(
                                            if (effectiveDark) Color.White else primaryAccent
                                        ),
                                        modifier = Modifier.size(width = 62.dp, height = 50.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            val isArabicTitle = currentLang == AppLanguage.ARABIC
                            Text(
                                text = AppStrings.get("app_title", currentLang),
                                fontFamily = if (isArabicTitle) KufiArabicBrandFontFamily else FontFamily.Default,
                                fontSize = if (isArabicTitle) 32.sp else 30.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = if (isArabicTitle) 0.sp else 0.8.sp,
                                color = textPrimary,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Box(
                                modifier = Modifier
                                    .width(38.dp)
                                    .height(2.5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(primaryAccent, secondaryAccent)
                                        )
                                    )
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                text = AppStrings.get("biometric_screen_protected", currentLang),
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textPrimary.copy(alpha = 0.92f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.widthIn(max = 320.dp)
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = AppStrings.get("biometric_screen_instruction", currentLang),
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                color = textSecondary.copy(alpha = 0.86f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.widthIn(max = 300.dp)
                            )
                        }

                        // Bottom Action Dock
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 380.dp)
                                .padding(bottom = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AnimatedVisibility(
                                visible = authErrorFeedback != null,
                                enter = fadeIn(tween(180)) + expandVertically(),
                                exit = fadeOut(tween(150)) + shrinkVertically()
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = RedDanger.copy(alpha = if (effectiveDark) 0.14f else 0.08f),
                                    border = BorderStroke(0.9.dp, RedDanger.copy(alpha = 0.36f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ErrorOutline,
                                            contentDescription = null,
                                            tint = RedDanger,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = authErrorFeedback.orEmpty(),
                                            fontSize = 12.5.sp,
                                            color = RedDanger,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }

                            val ctaBgColor = if (effectiveDark) {
                                (preset?.surfacePrimary ?: Color(0xFF0E1828)).copy(alpha = 0.90f)
                            } else {
                                Color.White.copy(alpha = 0.95f)
                            }
                            val ctaBorderBrush = Brush.linearGradient(
                                colors = listOf(
                                    primaryAccent.copy(alpha = if (effectiveDark) 0.78f else 0.62f),
                                    secondaryAccent.copy(alpha = if (effectiveDark) 0.38f else 0.32f)
                                )
                            )

                            Surface(
                                onClick = { triggerBiometricPrompt() },
                                interactionSource = ctaInteraction,
                                shape = RoundedCornerShape(29.dp),
                                color = ctaBgColor,
                                border = BorderStroke(1.2.dp, ctaBorderBrush),
                                shadowElevation = if (effectiveDark) 10.dp else 6.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 58.dp)
                                    .graphicsLayer {
                                        scaleX = ctaScale
                                        scaleY = ctaScale
                                    }
                                    .testTag("biometric_unlock_button")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(primaryAccent, secondaryAccent)
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Fingerprint,
                                            contentDescription = null,
                                            tint = contrastOnAccent(primaryAccent),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }

                                    Text(
                                        text = AppStrings.get("biometric_unlock_device_btn", currentLang),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )

                                    Spacer(modifier = Modifier.width(12.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext?.findFragmentActivity()
    else -> null
}
