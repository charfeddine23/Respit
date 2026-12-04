package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DarkTealBorder
import com.example.ui.theme.DarkTealSurface
import com.example.ui.theme.GlassCardBorder
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SeriesPurpleStart
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.VibrantCyan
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
    val pillFill = if (isDark) DarkTealSurface.copy(alpha = 0.94f) else Color.White.copy(alpha = 0.96f)
    val pillBorder = if (isDark) DarkTealBorder else GlassCardBorder
    val iconColor = if (isDark) Color.White else SlateTextPrimary
    val cyanAccent = if (isDark) CyanGlow else VibrantCyan

    var showLangMenu by remember { mutableStateOf(false) }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showBackButton) {
                Surface(
                    shape = CircleShape,
                    color = pillFill,
                    border = BorderStroke(1.dp, pillBorder),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onBack() }
                        .testTag(backButtonTestTag)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = AppStrings.get("user_login_back_desc", currentLang),
                            tint = iconColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = pillFill,
                border = BorderStroke(1.dp, pillBorder),
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onToggleTheme() }
                    .testTag(themeButtonTestTag)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isDark) Icons.Outlined.WbSunny else Icons.Outlined.DarkMode,
                        contentDescription = AppStrings.get("user_login_toggle_theme_desc", currentLang),
                        tint = cyanAccent,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }

        Box {
            Surface(
                shape = CircleShape,
                color = pillFill,
                border = BorderStroke(1.dp, pillBorder),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(CircleShape)
                    .clickable { showLangMenu = true }
                    .testTag(langButtonTestTag)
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
    val cardShape = RoundedCornerShape(28.dp)
    val cardBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xF51A253A),
                DarkTealSurface.copy(alpha = 0.97f),
                Color(0xF5101827)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White,
                Color(0xFFFAFBFD),
                Color(0xFFF6F8FD)
            )
        )
    }
    val borderBrush = Brush.verticalGradient(
        colors = if (isDark) {
            listOf(Color(0x553A4B6C), DarkTealBorder, Color(0x401E293B))
        } else {
            listOf(Color.White, GlassCardBorder, Color(0xFFDCE3F1))
        }
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 440.dp)
            .shadow(
                elevation = if (isDark) 18.dp else 14.dp,
                shape = cardShape,
                ambientColor = if (isDark) Color.Black.copy(alpha = 0.40f) else VibrantCyan.copy(alpha = 0.10f),
                spotColor = if (isDark) Color.Black.copy(alpha = 0.40f) else VibrantCyan.copy(alpha = 0.12f)
            )
            .clip(cardShape)
            .background(cardBrush)
            .border(width = 1.dp, brush = borderBrush, shape = cardShape)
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
                            SeriesPurpleStart,
                            RoyalBlueAccent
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
fun AuthPillTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePasswordVisibility: (() -> Unit)? = null,
    isError: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Email,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: () -> Unit = {}
) {
    val containerColor = if (isDark) Color(0xFF0F172A) else Color(0xFFF6F7FB)
    val borderColor = if (isDark) DarkTealBorder else GlassCardBorder
    val focusedBorder = if (isDark) CyanGlow else VibrantCyan
    val textColor = if (isDark) Color.White else SlateTextPrimary
    val hintColor = if (isDark) Color(0xFF94A3B8) else SlateTextSecondary

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        placeholder = {
            Text(
                text = placeholder,
                color = hintColor,
                fontSize = 14.sp
            )
        },
        leadingIcon = {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = hintColor,
                modifier = Modifier.size(20.dp)
            )
        },
        trailingIcon = if (isPassword && onTogglePasswordVisibility != null) {
            {
                IconButton(
                    onClick = onTogglePasswordVisibility,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = null,
                        tint = hintColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        } else {
            null
        },
        visualTransformation = if (isPassword && !passwordVisible) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = imeAction
        ),
        keyboardActions = KeyboardActions(
            onNext = { onImeAction() },
            onDone = { onImeAction() }
        ),
        isError = isError,
        shape = RoundedCornerShape(50),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = containerColor,
            unfocusedContainerColor = containerColor,
            errorContainerColor = containerColor,
            focusedBorderColor = focusedBorder,
            unfocusedBorderColor = borderColor,
            errorBorderColor = RedDanger,
            focusedTextColor = textColor,
            unfocusedTextColor = textColor,
            cursorColor = focusedBorder
        ),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 54.dp)
    )
}

@Composable
fun AuthPrimaryGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    enabled: Boolean = true
) {
    val pillShape = RoundedCornerShape(50)
    val gradientBrush = Brush.horizontalGradient(
        colors = listOf(
            SeriesPurpleStart,
            RoyalBlueAccent
        )
    )

    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        shape = pillShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            contentColor = Color.White,
            disabledContentColor = Color.White.copy(alpha = 0.7f)
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp)
            .shadow(
                elevation = 12.dp,
                shape = pillShape,
                ambientColor = VibrantCyan.copy(alpha = 0.45f),
                spotColor = RoyalBlueAccent.copy(alpha = 0.45f)
            )
            .clip(pillShape)
            .background(gradientBrush)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 13.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            } else {
                Text(
                    text = text,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun AuthGoogleButton(
    text: String,
    isDark: Boolean,
    isLoading: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (isDark) DarkTealSurface else Color.White
    val borderColor = if (isDark) DarkTealBorder else GlassCardBorder
    val labelColor = if (isDark) Color.White else SlateTextPrimary

    OutlinedButton(
        onClick = onClick,
        enabled = !isLoading,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = bgColor,
            contentColor = labelColor
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = labelColor,
                strokeWidth = 2.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
        } else {
            GoogleColorLogoMark(modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(12.dp))
        }
        Text(
            text = text,
            color = labelColor,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun AuthGuestModeButton(
    text: String,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cyan = if (isDark) CyanGlow else VibrantCyan
    val bgColor = if (isDark) Color(0x285B5CE6) else Color(0x125B5CE6)

    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.2.dp, cyan.copy(alpha = 0.72f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = bgColor,
            contentColor = cyan
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.Person,
            contentDescription = null,
            tint = cyan,
            modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = text,
            color = cyan,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun GoogleColorLogoMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.22f
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(inset, inset)

        // Blue right & bottom-right arc
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -10f,
            sweepAngle = 95f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Green bottom-left arc
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 85f,
            sweepAngle = 95f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Yellow left arc
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 180f,
            sweepAngle = 55f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Red top arc
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = 235f,
            sweepAngle = 85f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Horizontal blue bar
        val midY = size.height / 2f
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.52f, midY),
            end = Offset(size.width - inset * 0.35f, midY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt
        )
    }
}

@Composable
fun AuthRememberLoginToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    isDark: Boolean,
    enabled: Boolean = true,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val cyan = if (isDark) CyanGlow else VibrantCyan
    val labelColor = if (isDark) Color(0xFFCBD5E1) else SlateTextSecondary
    val uncheckedBorder = if (isDark) Color(0xFF64748B) else Color(0xFF94A3B8)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(end = 6.dp)
            .testTag(testTag)
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = CheckboxDefaults.colors(
                checkedColor = cyan,
                uncheckedColor = uncheckedBorder,
                checkmarkColor = Color.White
            )
        )
        Text(
            text = label,
            color = labelColor,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
