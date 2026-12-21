package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppUpdateState

@Composable
internal fun UpdateHeroEmblem(
    updateState: AppUpdateState,
    accentCyan: Color,
    secondaryAccent: Color,
    isDarkMode: Boolean,
    animationsEnabled: Boolean
) {
    val coreAccent = when (updateState) {
        is AppUpdateState.ReadyToInstall,
        is AppUpdateState.UpToDate -> EmeraldSuccess
        is AppUpdateState.Error -> AmberWarning
        else -> accentCyan
    }

    val isActivelyBusy = updateState is AppUpdateState.Checking ||
        updateState is AppUpdateState.Downloading
    val isIndeterminateBusy = updateState is AppUpdateState.Checking ||
        (updateState is AppUpdateState.Downloading && updateState.totalBytes <= 0L)
    val isOrbitalActive = animationsEnabled && isIndeterminateBusy

    val orbitAngle = if (isOrbitalActive) {
        val infinite = rememberInfiniteTransition(label = "updateEmblemOrbit")
        val angle by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = 1100,
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "orbitAngle"
        )
        angle
    } else 0f

    val rawDownloadProgress = (updateState as? AppUpdateState.Downloading)
        ?.takeIf { it.totalBytes > 0L }
        ?.progress
        ?.coerceIn(0f, 1f) ?: 0f
    val downloadProgress by animateFloatAsState(
        targetValue = rawDownloadProgress,
        animationSpec = if (animationsEnabled && updateState is AppUpdateState.Downloading) {
            tween(durationMillis = 90, easing = LinearEasing)
        } else {
            tween(durationMillis = 0)
        },
        label = "emblemDownloadProgress"
    )
    val isDeterminateDownloading = updateState is AppUpdateState.Downloading && updateState.totalBytes > 0L
    val animatedHaloAlpha by animateFloatAsState(
        targetValue = if (isActivelyBusy) (if (isDarkMode) 0.16f else 0.11f) else 0f,
        animationSpec = if (animationsEnabled) tween(durationMillis = 200, easing = FastOutSlowInEasing) else tween(0),
        label = "emblemHaloAlpha"
    )
    val animatedRingAlpha by animateFloatAsState(
        targetValue = if (isActivelyBusy) (if (isDarkMode) 0.18f else 0.14f) else 0f,
        animationSpec = if (animationsEnabled) tween(durationMillis = 200, easing = FastOutSlowInEasing) else tween(0),
        label = "emblemRingAlpha"
    )

    Box(
        modifier = Modifier.size(96.dp),
        contentAlignment = Alignment.Center
    ) {
        // Cached halo + progress ring; draws glow only while actively checking or downloading
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val haloBrush = Brush.radialGradient(
                        colors = listOf(
                            coreAccent,
                            Color.Transparent
                        ),
                        center = center,
                        radius = size.minDimension / 2f
                    )
                    val strokePx = 3.dp.toPx()
                    val ringInset = strokePx / 2f + 2.dp.toPx()
                    val arcSize = Size(
                        size.width - ringInset * 2f,
                        size.height - ringInset * 2f
                    )
                    val arcTopLeft = Offset(ringInset, ringInset)
                    val ringStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                    val progressBrush = Brush.sweepGradient(listOf(coreAccent, secondaryAccent, coreAccent))

                    onDrawBehind {
                        if (animatedHaloAlpha > 0.005f) {
                            drawCircle(brush = haloBrush, alpha = animatedHaloAlpha)
                        }
                        if (animatedRingAlpha > 0.005f) {
                            drawArc(
                                color = coreAccent,
                                alpha = animatedRingAlpha,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = ringStroke
                            )
                        }
                        if (isDeterminateDownloading) {
                            drawArc(
                                brush = progressBrush,
                                startAngle = -90f,
                                sweepAngle = (downloadProgress * 360f).coerceAtLeast(12f),
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = ringStroke
                            )
                        }
                    }
                }
        )

        // Hardware-accelerated rotating spinner arc only while checking / indeterminate download
        if (isOrbitalActive) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationZ = orbitAngle
                    }
                    .drawWithCache {
                        val strokePx = 3.dp.toPx()
                        val ringInset = strokePx / 2f + 2.dp.toPx()
                        val arcSize = Size(
                            size.width - ringInset * 2f,
                            size.height - ringInset * 2f
                        )
                        val arcTopLeft = Offset(ringInset, ringInset)
                        val ringStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                        val sweepBrush = Brush.sweepGradient(
                            listOf(
                                Color.Transparent,
                                coreAccent.copy(alpha = 0.85f),
                                secondaryAccent.copy(alpha = 0.70f),
                                Color.Transparent
                            )
                        )
                        onDrawBehind {
                            drawArc(
                                brush = sweepBrush,
                                startAngle = 0f,
                                sweepAngle = 150f,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = ringStroke
                            )
                        }
                    }
            )
        }

        Box(
            modifier = Modifier
                .size(76.dp)
                .liquidGlassPanel(
                    shape = CircleShape,
                    cornerRadius = 38.dp,
                    isDark = isDarkMode,
                    accent = coreAccent,
                    secondaryAccent = secondaryAccent,
                    isSelected = isActivelyBusy,
                    softTintWhenSelected = true
                ),
            contentAlignment = Alignment.Center
        ) {
            val icon = when (updateState) {
                is AppUpdateState.UpToDate -> Icons.Default.CheckCircle
                is AppUpdateState.ReadyToInstall ->
                    if (updateState.requiresPermission) Icons.Default.Security else Icons.Default.DownloadDone
                is AppUpdateState.Error -> Icons.Default.ErrorOutline
                else -> Icons.Default.RocketLaunch
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = coreAccent,
                modifier = Modifier.size(34.dp)
            )
        }
    }
}

@Composable
internal fun VersionPillBadge(
    text: String,
    tint: Color,
    isDarkMode: Boolean,
    highlighted: Boolean = false
) {
    Box(
        modifier = Modifier.liquidGlassPanel(
            shape = RoundedCornerShape(50.dp),
            cornerRadius = 50.dp,
            isDark = isDarkMode,
            accent = tint,
            secondaryAccent = tint,
            isSelected = highlighted,
            softTintWhenSelected = true
        )
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            color = if (isDarkMode) tint else tint.copy(alpha = 0.95f),
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
        )
    }
}

@Composable
internal fun ThemedPillCtaButton(
    text: String,
    icon: ImageVector? = null,
    gradientColors: List<Color>,
    animationsEnabled: Boolean = true,
    onClick: () -> Unit,
    testTag: String
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && animationsEnabled) 0.965f else 1f,
        animationSpec = if (animationsEnabled) {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        } else tween(0),
        label = "ctaPressScale"
    )

    val ctaFill = gradientColors.first()
    val ctaEnd = gradientColors.lastOrNull() ?: ctaFill
    val ctaContent = contrastOnAccent(ctaFill)
    val gradientBrush = remember(ctaFill, ctaEnd) {
        Brush.horizontalGradient(listOf(ctaFill, ctaEnd))
    }

    Button(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = ctaContent
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(gradientBrush)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 20.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = ctaContent,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = ctaContent
            )
        }
    }
}

@Composable
internal fun TactileSecondaryPillButton(
    text: String,
    icon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    accentColor: Color,
    isDarkMode: Boolean,
    animationsEnabled: Boolean = true,
    onClick: () -> Unit,
    testTag: String
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && animationsEnabled) 0.965f else 1f,
        animationSpec = if (animationsEnabled) {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        } else tween(0),
        label = "secondaryPressScale"
    )

    OutlinedButton(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = CircleShape,
        border = BorderStroke(1.1.dp, accentColor.copy(alpha = if (isDarkMode) 0.50f else 0.42f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = accentColor.copy(alpha = if (isDarkMode) 0.12f else 0.08f),
            contentColor = accentColor
        ),
        contentPadding = PaddingValues(horizontal = 18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .testTag(testTag)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isDarkMode) accentColor else accentColor.copy(alpha = 0.95f),
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (isDarkMode) accentColor else accentColor.copy(alpha = 0.95f)
        )
        if (trailingIcon != null) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = if (isDarkMode) accentColor else accentColor.copy(alpha = 0.95f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
