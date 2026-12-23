package com.example.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DynamicAuroraBackground
import com.example.ui.theme.KufiArabicBrandFontFamily
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlass
import com.example.util.AppLanguage
import com.example.util.AppStrings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object IntroAnimationState {
    @Volatile
    var hasPlayedThisProcess: Boolean = false

    fun shouldShow(animationsEnabled: Boolean): Boolean {
        if (!animationsEnabled) return false
        if (BuildConfig.DEBUG && Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            return false
        }
        return !hasPlayedThisProcess
    }
}

@Composable
fun IntroAnimationOverlay(
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val primaryAccent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val secondaryAccent = preset?.secondary ?: RoyalBlueAccent
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val baseColor = if (effectiveDark) Color(0xFF070E1A) else Color(0xFFF4F7FC)

    val logoScale = remember { Animatable(0.68f) }
    val logoAlpha = remember { Animatable(0f) }
    val ringProgress = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleOffsetDp = remember { Animatable(18f) }
    val barProgress = remember { Animatable(0f) }
    val overlayAlpha = remember { Animatable(1f) }
    val overlayScale = remember { Animatable(1f) }

    val finishImmediately = remember { { IntroAnimationState.hasPlayedThisProcess = true } }

    LaunchedEffect(Unit) {
        IntroAnimationState.hasPlayedThisProcess = true
        launch {
            logoAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        launch {
            delay(80)
            ringProgress.animateTo(1f, tween(920, easing = FastOutSlowInEasing))
        }
        launch {
            delay(210)
            titleAlpha.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
        }
        launch {
            delay(210)
            titleOffsetDp.animateTo(0f, tween(420, easing = FastOutSlowInEasing))
        }
        launch {
            delay(320)
            barProgress.animateTo(1f, tween(680, easing = FastOutSlowInEasing))
        }

        delay(1080)
        launch {
            overlayScale.animateTo(1.04f, tween(280, easing = FastOutSlowInEasing))
        }
        overlayAlpha.animateTo(0f, tween(280, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = overlayAlpha.value
                scaleX = overlayScale.value
                scaleY = overlayScale.value
            }
            .background(baseColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                finishImmediately()
                onFinished()
            }
            .testTag("intro_animation_overlay"),
        contentAlignment = Alignment.Center
    ) {
        DynamicAuroraBackground(
            isDark = effectiveDark,
            animationsEnabled = true
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(160.dp)
                    .drawBehind {
                        val glowAlpha = logoAlpha.value * (if (effectiveDark) 0.34f else 0.20f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    primaryAccent.copy(alpha = glowAlpha),
                                    secondaryAccent.copy(alpha = glowAlpha * 0.45f),
                                    Color.Transparent
                                )
                            )
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val p = ringProgress.value
                    if (p > 0f && p < 1f) {
                        val radius = size.minDimension * (0.28f + 0.22f * p)
                        drawCircle(
                            color = primaryAccent.copy(alpha = (1f - p) * 0.55f),
                            radius = radius,
                            style = Stroke(width = 2.2.dp.toPx())
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .graphicsLayer {
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                            alpha = logoAlpha.value
                        }
                        .liquidGlass(
                            shape = CircleShape,
                            elevation = 10.dp,
                            borderAlpha = 0.92f,
                            isDark = effectiveDark,
                            cornerRadius = 46.dp
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.app_logo),
                        contentDescription = AppStrings.get("app_title", currentLang),
                        contentScale = ContentScale.Fit,
                        colorFilter = ColorFilter.tint(
                            if (effectiveDark) Color.White else primaryAccent
                        ),
                        modifier = Modifier.size(52.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = AppStrings.get("app_title", currentLang),
                color = textPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = KufiArabicBrandFontFamily,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    alpha = titleAlpha.value
                    translationY = titleOffsetDp.value * density
                }
            )

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .width(92.dp)
                    .height(3.5.dp)
                    .clip(RoundedCornerShape(50.dp))
                    .background(
                        if (effectiveDark) Color.White.copy(alpha = 0.12f)
                        else Color.Black.copy(alpha = 0.08f)
                    )
            ) {
                Box(
                    modifier = Modifier
                        .width(92.dp * barProgress.value.coerceIn(0f, 1f))
                        .height(3.5.dp)
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(50.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(secondaryAccent, primaryAccent)
                            )
                        )
                )
            }
        }
    }
}
