package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.KufiArabicBrandFontFamily
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings

@Composable
fun AuthTopBar(
    currentLang: AppLanguage,
    isDark: Boolean,
    showBackButton: Boolean = true,
    backButtonTestTag: String = "auth_back_btn",
    themeButtonTestTag: String = "auth_theme_btn",
    langButtonTestTag: String = "auth_lang_btn",
    onBack: () -> Unit = {},
    onToggleTheme: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDark
    val iconColor = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val cyanAccent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val secondaryAccent = preset?.secondary ?: RoyalBlueAccent

    var showLangMenu by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 500.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showBackButton) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlassPanel(
                            shape = CircleShape,
                            cornerRadius = 24.dp,
                            isDark = effectiveDark,
                            accent = cyanAccent,
                            secondaryAccent = secondaryAccent,
                            isSelected = false,
                            softTintWhenSelected = true
                        )
                        .clip(CircleShape)
                        .clickable { onBack() }
                        .testTag(backButtonTestTag),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = AppStrings.get("user_login_back_desc", currentLang),
                        tint = iconColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .liquidGlassPanel(
                        shape = CircleShape,
                        cornerRadius = 24.dp,
                        isDark = effectiveDark,
                        accent = cyanAccent,
                        secondaryAccent = secondaryAccent,
                        isSelected = false,
                        softTintWhenSelected = true
                    )
                    .clip(CircleShape)
                    .clickable { onToggleTheme() }
                    .testTag(themeButtonTestTag),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (effectiveDark) Icons.Outlined.WbSunny else Icons.Outlined.DarkMode,
                    contentDescription = AppStrings.get("user_login_toggle_theme_desc", currentLang),
                    tint = cyanAccent,
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        Box {
            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .liquidGlassPanel(
                        shape = CircleShape,
                        cornerRadius = 24.dp,
                        isDark = effectiveDark,
                        accent = cyanAccent,
                        secondaryAccent = secondaryAccent,
                        isSelected = false,
                        softTintWhenSelected = true
                    )
                    .clip(CircleShape)
                    .clickable { showLangMenu = true }
                    .testTag(langButtonTestTag),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = null,
                        tint = cyanAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = AppStrings.get("user_login_language_chip", currentLang),
                        color = iconColor,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            DropdownMenu(
                expanded = showLangMenu,
                onDismissRequest = { showLangMenu = false }
            ) {
                AppLanguage.entries.forEach { langOption ->
                    val label = when (langOption) {
                        AppLanguage.ARABIC -> "العربية"
                        AppLanguage.FRENCH -> "Français"
                        AppLanguage.ENGLISH -> "English"
                        AppLanguage.TAMAZIGHT -> "Tamazight"
                    }
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = label,
                                fontWeight = if (langOption == currentLang) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            showLangMenu = false
                            onLanguageChange(langOption)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun AuthGlassCard(
    isDark: Boolean,
    showCornerBlob: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val cardShape = RoundedCornerShape(30.dp)
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDark
    val primaryAccent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val secondaryAccent = preset?.secondary ?: RoyalBlueAccent

    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .liquidGlass(
                shape = cardShape,
                elevation = if (effectiveDark) 10.dp else 8.dp,
                borderAlpha = 0.92f,
                isDark = effectiveDark,
                cornerRadius = 30.dp
            )
    ) {
        if (showCornerBlob) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val blobPath = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width * 0.42f, 0f)
                    cubicTo(
                        size.width * 0.44f, size.height * 0.08f,
                        size.width * 0.35f, size.height * 0.14f,
                        size.width * 0.27f, size.height * 0.15f
                    )
                    cubicTo(
                        size.width * 0.24f, size.height * 0.23f,
                        size.width * 0.12f, size.height * 0.28f,
                        0f, size.height * 0.26f
                    )
                    close()
                }
                drawPath(
                    path = blobPath,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            secondaryAccent.copy(alpha = 0.85f),
                            primaryAccent.copy(alpha = 0.72f)
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width * 0.45f, size.height * 0.3f)
                    )
                )
            }
        }
        content()
    }
}

@Composable
fun AuthBrandHeader(
    badgeText: String,
    badgeIcon: ImageVector,
    badgeAccent: Color,
    isDark: Boolean,
    appTitle: String,
    title: String? = null,
    subtitle: String? = null,
    showLogoCircle: Boolean = true,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDark
    val brandAccent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF475569)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier.liquidGlassPanel(
                shape = RoundedCornerShape(50.dp),
                cornerRadius = 50.dp,
                isDark = effectiveDark,
                accent = badgeAccent,
                secondaryAccent = brandAccent,
                isSelected = true,
                softTintWhenSelected = true
            )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = null,
                    tint = badgeAccent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = badgeText,
                    color = badgeAccent,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        if (showLogoCircle) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .liquidGlass(
                        shape = CircleShape,
                        elevation = 4.dp,
                        borderAlpha = 0.85f,
                        isDark = effectiveDark,
                        cornerRadius = 29.dp
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.app_logo),
                    contentDescription = appTitle,
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.tint(if (effectiveDark) Color.White else brandAccent),
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        Text(
            text = appTitle,
            color = brandAccent,
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = KufiArabicBrandFontFamily,
            textAlign = TextAlign.Center
        )

        if (!title.isNullOrBlank() || !subtitle.isNullOrBlank()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title,
                        color = textPrimary,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = textSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                }
            }
        }
    }
}

@Composable
fun AuthOrDivider(
    label: String,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val lineColor = if (isDark) Color(0x4464748B) else Color(0x5594A3B8)
    val labelColor = if (isDark) Color(0xFF94A3B8) else SlateTextSecondary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = lineColor, thickness = 1.dp)
        Text(
            text = label,
            color = labelColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
        HorizontalDivider(modifier = Modifier.weight(1f), color = lineColor, thickness = 1.dp)
    }
}

@Composable
fun AuthFeedbackBanner(
    message: String,
    isError: Boolean,
    textTestTag: String,
    modifier: Modifier = Modifier
) {
    val accent = if (isError) RedDanger else EmeraldSuccess
    val icon = if (isError) Icons.Default.ErrorOutline else Icons.Default.CheckCircleOutline

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                color = accent,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .weight(1f)
                    .testTag(textTestTag)
            )
        }
    }
}
