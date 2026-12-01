package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DynamicAuroraBackground
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.KufiArabicBrandFontFamily
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings

@Composable
fun RoleGateScreen(
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    animationsEnabled: Boolean = true,
    isAdminPasswordSaved: Boolean = false,
    onLanguageChange: (AppLanguage) -> Unit,
    onSelectUser: () -> Unit,
    onOpenAdminPortal: (() -> Unit)? = null,
    onQuickAdminEnter: () -> Unit = {},
    onAttemptAdminUnlock: (String) -> Boolean,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val primaryAccent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val secondaryAccent = preset?.secondary ?: RoyalBlueAccent
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF475569)

    var showAdminPasswordBox by rememberSaveable { mutableStateOf(false) }
    var passwordInput by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun submitAdminPassword() {
        val candidate = passwordInput.trim()
        if (candidate.isEmpty()) {
            errorMessage = AppStrings.get("role_admin_empty_password", currentLang)
            return
        }
        val accepted = onAttemptAdminUnlock(candidate)
        if (!accepted) {
            errorMessage = AppStrings.get("role_admin_wrong_password", currentLang)
        } else {
            errorMessage = null
            passwordInput = ""
            showAdminPasswordBox = false
            onOpenAdminPortal?.invoke()
        }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
    ) {
        Surface(
            modifier = modifier
                .fillMaxSize()
                .testTag("role_gate_screen"),
            color = Color.Transparent
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                DynamicAuroraBackground(
                    isDark = effectiveDark,
                    animationsEnabled = animationsEnabled
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Compact language selector row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 500.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .liquidGlassPanel(
                                    shape = RoundedCornerShape(50.dp),
                                    cornerRadius = 50.dp,
                                    isDark = effectiveDark,
                                    accent = primaryAccent,
                                    secondaryAccent = secondaryAccent,
                                    isSelected = false,
                                    softTintWhenSelected = true
                                )
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppLanguage.entries.forEach { langOption ->
                                val selected = langOption == currentLang
                                val shortCode = when (langOption) {
                                    AppLanguage.ARABIC -> "AR"
                                    AppLanguage.FRENCH -> "FR"
                                    AppLanguage.ENGLISH -> "EN"
                                    AppLanguage.TAMAZIGHT -> "TMZ"
                                }
                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 36.dp)
                                        .clip(RoundedCornerShape(40.dp))
                                        .background(
                                            if (selected) primaryAccent else Color.Transparent
                                        )
                                        .clickable {
                                            onLanguageChange(langOption)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = shortCode,
                                        color = if (selected) contrastOnAccent(primaryAccent) else textSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    // Main Glass Container
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 500.dp)
                            .liquidGlass(
                                shape = RoundedCornerShape(30.dp),
                                elevation = 8.dp,
                                borderAlpha = 0.92f,
                                isDark = effectiveDark,
                                cornerRadius = 30.dp
                            )
                            .padding(horizontal = 20.dp, vertical = 22.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Top Protection Pill + Brand
                            Box(
                                modifier = Modifier.liquidGlassPanel(
                                    shape = RoundedCornerShape(50.dp),
                                    cornerRadius = 50.dp,
                                    isDark = effectiveDark,
                                    accent = primaryAccent,
                                    secondaryAccent = secondaryAccent,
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
                                        imageVector = Icons.Default.Shield,
                                        contentDescription = null,
                                        tint = primaryAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = AppStrings.get("app_title", currentLang),
                                        color = primaryAccent,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = KufiArabicBrandFontFamily
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .liquidGlass(
                                        shape = CircleShape,
                                        elevation = 4.dp,
                                        borderAlpha = 0.85f,
                                        isDark = effectiveDark,
                                        cornerRadius = 32.dp
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.app_logo),
                                    contentDescription = AppStrings.get("app_title", currentLang),
                                    contentScale = ContentScale.Fit,
                                    colorFilter = ColorFilter.tint(if (effectiveDark) Color.White else primaryAccent),
                                    modifier = Modifier.size(38.dp)
                                )
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = AppStrings.get("role_gate_title", currentLang),
                                    color = textPrimary,
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = AppStrings.get("role_gate_subtitle", currentLang),
                                    color = textSecondary,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            // Option 1: USER (Read-only mode -> opens User Login Screen)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlassPanel(
                                        shape = RoundedCornerShape(22.dp),
                                        cornerRadius = 22.dp,
                                        isDark = effectiveDark,
                                        accent = EmeraldSuccess,
                                        secondaryAccent = primaryAccent,
                                        isSelected = !showAdminPasswordBox,
                                        softTintWhenSelected = true
                                    )
                                    .clickable {
                                        showAdminPasswordBox = false
                                        errorMessage = null
                                        onSelectUser()
                                    }
                                    .padding(16.dp)
                                    .testTag("role_user_card")
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(EmeraldSuccess.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Person,
                                                contentDescription = null,
                                                tint = EmeraldSuccess,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = AppStrings.get("role_user_title", currentLang),
                                                color = textPrimary,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = AppStrings.get("role_user_desc", currentLang),
                                                color = textSecondary,
                                                fontSize = 12.sp,
                                                lineHeight = 17.sp
                                            )
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            showAdminPasswordBox = false
                                            errorMessage = null
                                            onSelectUser()
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("role_user_enter_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Visibility,
                                            contentDescription = null,
                                            tint = EmeraldSuccess,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.size(8.dp))
                                        Text(
                                            text = AppStrings.get("role_user_btn", currentLang),
                                            color = EmeraldSuccess,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.5.sp
                                        )
                                    }
                                }
                            }

                            // Option 2: ADMINISTRATOR (Auth Portal)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlassPanel(
                                        shape = RoundedCornerShape(22.dp),
                                        cornerRadius = 22.dp,
                                        isDark = effectiveDark,
                                        accent = secondaryAccent,
                                        secondaryAccent = primaryAccent,
                                        isSelected = showAdminPasswordBox,
                                        softTintWhenSelected = true
                                    )
                                    .clickable {
                                        if (isAdminPasswordSaved && onOpenAdminPortal == null) {
                                            onQuickAdminEnter()
                                        } else {
                                            errorMessage = null
                                            showAdminPasswordBox = true
                                        }
                                    }
                                    .padding(16.dp)
                                    .testTag("role_admin_card")
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(secondaryAccent.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AdminPanelSettings,
                                                contentDescription = null,
                                                tint = secondaryAccent,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = AppStrings.get("role_admin_title", currentLang),
                                                    color = textPrimary,
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (isAdminPasswordSaved && onOpenAdminPortal == null) {
                                                    Surface(
                                                        shape = RoundedCornerShape(50.dp),
                                                        color = EmeraldSuccess.copy(alpha = 0.18f),
                                                        modifier = Modifier.testTag("role_admin_saved_badge")
                                                    ) {
                                                        Text(
                                                            text = AppStrings.get("role_admin_saved_badge", currentLang),
                                                            color = EmeraldSuccess,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = if (isAdminPasswordSaved && onOpenAdminPortal == null) {
                                                    AppStrings.get("role_admin_desc", currentLang)
                                                } else {
                                                    "${AppStrings.get("role_admin_desc", currentLang)}\n${AppStrings.get("role_admin_once_hint", currentLang)}"
                                                },
                                                color = textSecondary,
                                                fontSize = 12.sp,
                                                lineHeight = 17.sp
                                            )
                                        }
                                    }

                                    if ((isAdminPasswordSaved && onOpenAdminPortal == null) || !showAdminPasswordBox) {
                                        Button(
                                            onClick = {
                                                if (isAdminPasswordSaved && onOpenAdminPortal == null) {
                                                    onQuickAdminEnter()
                                                } else {
                                                    errorMessage = null
                                                    showAdminPasswordBox = true
                                                }
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isAdminPasswordSaved && onOpenAdminPortal == null) EmeraldSuccess else secondaryAccent,
                                                contentColor = contrastOnAccent(if (isAdminPasswordSaved && onOpenAdminPortal == null) EmeraldSuccess else secondaryAccent)
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("role_admin_expand_btn")
                                        ) {
                                            Icon(
                                                imageVector = if (isAdminPasswordSaved && onOpenAdminPortal == null) Icons.Default.LockOpen else Icons.Default.Key,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.size(8.dp))
                                            Text(
                                                text = AppStrings.get(
                                                    if (isAdminPasswordSaved && onOpenAdminPortal == null) "role_admin_saved_btn" else "role_admin_btn",
                                                    currentLang
                                                ),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.5.sp
                                            )
                                        }
                                    }

                                    AnimatedVisibility(
                                        visible = !(isAdminPasswordSaved && onOpenAdminPortal == null) && showAdminPasswordBox,
                                        enter = expandVertically() + fadeIn(),
                                        exit = shrinkVertically() + fadeOut()
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = passwordInput,
                                                onValueChange = {
                                                    passwordInput = it
                                                    if (errorMessage != null) errorMessage = null
                                                },
                                                singleLine = true,
                                                label = {
                                                    Text(AppStrings.get("role_admin_password_label", currentLang))
                                                },
                                                placeholder = {
                                                    Text(AppStrings.get("role_admin_password_hint", currentLang))
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.Key,
                                                        contentDescription = null,
                                                        tint = secondaryAccent
                                                    )
                                                },
                                                trailingIcon = {
                                                    IconButton(
                                                        onClick = { passwordVisible = !passwordVisible },
                                                        modifier = Modifier.minimumInteractiveComponentSize()
                                                    ) {
                                                        Icon(
                                                            imageVector = if (passwordVisible) {
                                                                Icons.Default.VisibilityOff
                                                            } else {
                                                                Icons.Default.Visibility
                                                            },
                                                            contentDescription = null,
                                                            tint = textSecondary
                                                        )
                                                    }
                                                },
                                                visualTransformation = if (passwordVisible) {
                                                    VisualTransformation.None
                                                } else {
                                                    PasswordVisualTransformation()
                                                },
                                                keyboardOptions = KeyboardOptions(
                                                    keyboardType = KeyboardType.Password,
                                                    imeAction = ImeAction.Done
                                                ),
                                                keyboardActions = KeyboardActions(
                                                    onDone = { submitAdminPassword() }
                                                ),
                                                isError = errorMessage != null,
                                                shape = RoundedCornerShape(14.dp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = secondaryAccent,
                                                    unfocusedBorderColor = textSecondary.copy(alpha = 0.35f),
                                                    errorBorderColor = RedDanger,
                                                    focusedTextColor = textPrimary,
                                                    unfocusedTextColor = textPrimary
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("role_admin_password_field")
                                            )

                                            if (errorMessage != null) {
                                                Text(
                                                    text = errorMessage.orEmpty(),
                                                    color = RedDanger,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("role_admin_error_text")
                                                )
                                            }

                                            Button(
                                                onClick = { submitAdminPassword() },
                                                shape = RoundedCornerShape(14.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = secondaryAccent,
                                                    contentColor = contrastOnAccent(secondaryAccent)
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .testTag("role_admin_submit_btn")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.LockOpen,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.size(8.dp))
                                                Text(
                                                    text = AppStrings.get("role_admin_unlock_btn", currentLang),
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Text(
                                text = "© 2026 CHARFEDDINE",
                                color = textSecondary.copy(alpha = 0.6f),
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}
