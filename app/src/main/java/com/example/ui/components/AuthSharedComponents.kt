package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.AutofillNode
import androidx.compose.ui.autofill.AutofillType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalAutofill
import androidx.compose.ui.platform.LocalAutofillTree
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DarkTealBorder
import com.example.ui.theme.DarkTealSurface
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassCardBorder
import com.example.ui.theme.KufiArabicBrandFontFamily
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SeriesPurpleStart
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

enum class AuthAutofillKind {
    EMAIL,
    PASSWORD
}

@OptIn(ExperimentalComposeUiApi::class)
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
    trailingAction: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Email,
    imeAction: ImeAction = ImeAction.Next,
    autofillKind: AuthAutofillKind? = null,
    onImeAction: () -> Unit = {}
) {
    val containerColor = if (isDark) Color(0x990F172A) else Color(0xCCF6F7FB)
    val borderColor = if (isDark) DarkTealBorder else GlassCardBorder
    val focusedBorder = if (isDark) CyanGlow else VibrantCyan
    val textColor = if (isDark) Color.White else SlateTextPrimary
    val hintColor = if (isDark) Color(0xFF94A3B8) else SlateTextSecondary

    val autofillTypes = remember(autofillKind) {
        when (autofillKind) {
            AuthAutofillKind.EMAIL -> listOf(AutofillType.EmailAddress)
            AuthAutofillKind.PASSWORD -> listOf(AutofillType.Password)
            null -> emptyList()
        }
    }

    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val autofill = LocalAutofill.current
    val autofillTree = LocalAutofillTree.current
    val autofillNode = remember(autofillTypes) {
        if (autofillTypes.isNotEmpty()) {
            AutofillNode(
                autofillTypes = autofillTypes,
                onFill = { filled -> latestOnValueChange(filled) }
            )
        } else null
    }

    if (autofillNode != null) {
        DisposableEffect(autofillNode, autofillTree) {
            autofillTree += autofillNode
            onDispose {
                autofill?.cancelAutofillForNode(autofillNode)
            }
        }
    }

    val fieldModifier = if (autofillNode != null) {
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 54.dp)
            .onGloballyPositioned { coords ->
                autofillNode.boundingBox = coords.boundsInWindow()
            }
            .onFocusChanged { focusState ->
                if (focusState.isFocused) {
                    autofill?.requestAutofillForNode(autofillNode)
                } else {
                    autofill?.cancelAutofillForNode(autofillNode)
                }
            }
    } else {
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 54.dp)
    }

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
        trailingIcon = when {
            trailingAction != null -> trailingAction
            isPassword && onTogglePasswordVisibility != null -> {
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
            }
            else -> null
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
        modifier = fieldModifier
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
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (isDark) Color(0xCC111D30) else Color(0xEBFFFFFF)
    val borderColor = if (isDark) DarkTealBorder else GlassCardBorder
    val labelColor = if (isDark) Color.White else SlateTextPrimary

    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !isLoading,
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
            fontSize = 12.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun GoogleAccountAvatar(
    photoUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = CircleShape,
    fallbackIcon: ImageVector = Icons.Default.Person,
    fallbackIconTint: Color = Color.White,
    fallbackIconSize: androidx.compose.ui.unit.Dp = 24.dp,
    backgroundBrush: Brush? = null,
    backgroundColor: Color = Color(0xFF5B3DF5)
) {
    val cleanUrl = remember(photoUrl) { photoUrl?.trim()?.takeIf { it.isNotBlank() } }
    var hasLoadedImage by remember(cleanUrl) { mutableStateOf(false) }
    val bgModifier = if (backgroundBrush != null) {
        Modifier.background(backgroundBrush)
    } else {
        Modifier.background(backgroundColor)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .then(bgModifier),
        contentAlignment = Alignment.Center
    ) {
        if (!hasLoadedImage) {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = contentDescription,
                tint = fallbackIconTint,
                modifier = Modifier.size(fallbackIconSize)
            )
        }
        if (cleanUrl != null) {
            val context = LocalContext.current
            val imageRequest = remember(cleanUrl, context) {
                ImageRequest.Builder(context)
                    .data(cleanUrl)
                    .crossfade(true)
                    .build()
            }
            AsyncImage(
                model = imageRequest,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                onSuccess = { hasLoadedImage = true },
                onError = { hasLoadedImage = false },
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

