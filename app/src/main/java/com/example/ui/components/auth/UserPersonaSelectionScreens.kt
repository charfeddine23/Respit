package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.data.formatWilaya
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DynamicAuroraBackground
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SyncDialogLiquidGlassWindow
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlassDialogShell
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.SyncDialogSecureWindow


/**
 * Post-login User Persona Selection Screen:
 * Loads available personnel from the cloud so a User can select their name
 * and receive notifications scoped exclusively to that person.
 */
@Composable
fun UserPersonaSelectionScreen(
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    animationsEnabled: Boolean = true,
    personnelList: List<Personnel>,
    isLoading: Boolean,
    errorMessage: String?,
    initialSelectedId: Long = 0L,
    onBack: () -> Unit,
    onToggleTheme: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onRetry: () -> Unit,
    onConfirmSelection: (Long) -> Unit,
    onSignOut: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF475569)
    val accentCyan = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedPersonnelId by rememberSaveable(initialSelectedId) {
        mutableStateOf(initialSelectedId.takeIf { id -> id > 0L && personnelList.any { it.id == id } })
    }
    LaunchedEffect(personnelList) {
        val current = selectedPersonnelId
        if (current != null && personnelList.none { it.id == current }) {
            selectedPersonnelId = null
        }
    }

    val filteredPersonnel = remember(personnelList, searchQuery, currentLang) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            personnelList
        } else {
            personnelList.filter { p ->
                p.fullName.lowercase().contains(q) ||
                    p.fullNameLatin.lowercase().contains(q) ||
                    p.registrationNumber.lowercase().contains(q) ||
                    formatRank(p.rank, currentLang).lowercase().contains(q)
            }
        }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
    ) {
        Surface(
            modifier = modifier
                .fillMaxSize()
                .testTag("user_persona_screen"),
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
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AuthTopBar(
                        currentLang = currentLang,
                        isDark = effectiveDark,
                        showBackButton = true,
                        backButtonTestTag = "user_persona_back_btn",
                        themeButtonTestTag = "user_persona_theme_btn",
                        langButtonTestTag = "user_persona_lang_btn",
                        onBack = onBack,
                        onToggleTheme = onToggleTheme,
                        onLanguageChange = onLanguageChange
                    )

                    Spacer(modifier = Modifier.weight(0.5f, fill = true))
                    Spacer(modifier = Modifier.height(14.dp))

                    AuthGlassCard(
                        isDark = effectiveDark,
                        showCornerBlob = false
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp, vertical = 22.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = AppStrings.get("user_select_persona_title", currentLang),
                                        color = textPrimary,
                                        fontSize = 21.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = AppStrings.get("user_select_persona_required_subtitle", currentLang),
                                        color = textSecondary,
                                        fontSize = 13.sp
                                    )
                                }
                            }

                            if (personnelList.isNotEmpty()) {
                                Box(
                                    modifier = Modifier.liquidGlassPanel(
                                        shape = RoundedCornerShape(50.dp),
                                        cornerRadius = 50.dp,
                                        isDark = effectiveDark,
                                        accent = accentCyan,
                                        secondaryAccent = RoyalBlueAccent,
                                        isSelected = true,
                                        softTintWhenSelected = true
                                    )
                                ) {
                                    Text(
                                        text = "${filteredPersonnel.size} / ${personnelList.size} ${AppStrings.get("auth_persona_count_suffix", currentLang)}",
                                        color = accentCyan,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            AuthPillTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = AppStrings.get("user_select_persona_search", currentLang),
                                leadingIcon = Icons.Outlined.Search,
                                isDark = effectiveDark,
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Search,
                                modifier = Modifier.testTag("user_persona_search_field")
                            )

                            UserPersonaSelectableList(
                                personnelList = filteredPersonnel,
                                selectedId = selectedPersonnelId,
                                isLoading = isLoading,
                                errorMessage = errorMessage,
                                isDark = effectiveDark,
                                accentColor = accentCyan,
                                currentLang = currentLang,
                                onSelect = { selectedPersonnelId = it },
                                onRetry = onRetry,
                                itemTestTagPrefix = "user_persona_item",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 180.dp, max = 320.dp)
                            )

                            if (!errorMessage.isNullOrBlank() && personnelList.isNotEmpty()) {
                                Text(
                                    text = errorMessage,
                                    color = RedDanger,
                                    fontSize = 12.5.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("user_persona_error_text")
                                )
                            }

                            val confirmedId = selectedPersonnelId
                            AuthPrimaryGradientButton(
                                text = AppStrings.get("user_select_persona_confirm", currentLang),
                                enabled = confirmedId != null && !isLoading,
                                onClick = {
                                    if (confirmedId != null) {
                                        onConfirmSelection(confirmedId)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("user_persona_confirm_btn")
                            )

                            if (onSignOut != null) {
                                OutlinedButton(
                                    onClick = onSignOut,
                                    enabled = !isLoading,
                                    border = BorderStroke(1.dp, RedDanger.copy(alpha = 0.55f)),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("user_persona_sign_out_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = null,
                                        tint = RedDanger,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = AppStrings.get("auth_sign_out", currentLang),
                                        color = RedDanger,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f, fill = true))
                }
            }
        }
    }
}

@Composable
fun UserPersonaPickerDialog(
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    animationsEnabled: Boolean = true,
    isNoScreenshotEnabled: Boolean = true,
    personnelList: List<Personnel>,
    isLoading: Boolean,
    errorMessage: String?,
    currentSelectedId: Long,
    isAdminMode: Boolean = false,
    isMandatory: Boolean = false,
    onRefresh: () -> Unit,
    onConfirmSelection: (Long) -> Unit,
    onClearSelection: (() -> Unit)? = null,
    onSignOut: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF475569)
    val accentCyan = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val secondaryAccent = preset?.secondary ?: RoyalBlueAccent
    val dividerColor = if (effectiveDark) Color.White.copy(alpha = 0.08f) else Color(0xFFE2E8F0)
    val subtleSurface = if (effectiveDark) Color.White.copy(alpha = 0.05f) else Color(0xFFF4F6FA)

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedPersonnelId by rememberSaveable(currentSelectedId) {
        mutableStateOf(currentSelectedId.takeIf { id -> id > 0L && personnelList.any { it.id == id } })
    }
    LaunchedEffect(personnelList) {
        val current = selectedPersonnelId
        if (current != null && personnelList.none { it.id == current }) {
            selectedPersonnelId = null
        }
    }

    val currentlyLinkedPerson = remember(personnelList, currentSelectedId) {
        if (currentSelectedId > 0L) personnelList.firstOrNull { it.id == currentSelectedId } else null
    }

    val filteredPersonnel = remember(personnelList, searchQuery, currentLang) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            personnelList
        } else {
            personnelList.filter { p ->
                p.fullName.lowercase().contains(q) ||
                    p.fullNameLatin.lowercase().contains(q) ||
                    p.registrationNumber.lowercase().contains(q) ||
                    formatRank(p.rank, currentLang).lowercase().contains(q) ||
                    formatWilaya(p.wilaya, currentLang, includeCode = false).lowercase().contains(q)
            }
        }
    }

    Dialog(
        onDismissRequest = {
            if (!isMandatory) onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !isMandatory,
            dismissOnClickOutside = !isMandatory
        )
    ) {
        BackHandler(enabled = isMandatory) { }
        SyncDialogSecureWindow(enabled = isNoScreenshotEnabled)
        SyncDialogLiquidGlassWindow()
        CompositionLocalProvider(
            LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.93f)
                    .widthIn(max = 460.dp)
                    .liquidGlassDialogShell(
                        shape = RoundedCornerShape(28.dp),
                        cornerRadius = 28.dp,
                        isDark = effectiveDark,
                        elevation = 18.dp
                    )
                    .clip(RoundedCornerShape(28.dp))
                    .testTag("user_persona_picker_dialog")
            ) {
                // Subtle executive top halo gradient
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(108.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    accentCyan.copy(alpha = if (effectiveDark) 0.16f else 0.10f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Executive Header Block
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(accentCyan, secondaryAccent)
                                    )
                                )
                                .border(
                                    0.8.dp,
                                    Color.White.copy(alpha = 0.30f),
                                    RoundedCornerShape(13.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isAdminMode) Icons.Default.Link else Icons.Default.Badge,
                                contentDescription = null,
                                tint = contrastOnAccent(accentCyan),
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = AppStrings.get(
                                    if (isAdminMode) "admin_link_persona_title" else "user_select_persona_title",
                                    currentLang
                                ),
                                color = textPrimary,
                                fontSize = 17.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.2).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = AppStrings.get(
                                    when {
                                        isAdminMode -> "admin_link_persona_subtitle"
                                        isMandatory -> "user_select_persona_required_subtitle"
                                        else -> "user_select_persona_subtitle"
                                    },
                                    currentLang
                                ),
                                color = textSecondary,
                                fontSize = 11.5.sp,
                                lineHeight = 15.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(0.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onRefresh,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("user_persona_dialog_refresh_btn")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(subtleSurface)
                                        .border(0.8.dp, dividerColor, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = AppStrings.get("refresh", currentLang),
                                        tint = accentCyan,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                            if (!isMandatory) {
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("user_persona_dialog_close_btn")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(subtleSurface)
                                            .border(0.8.dp, dividerColor, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = AppStrings.get("cancel", currentLang),
                                            tint = textSecondary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. Currently Linked Preview Chip (when editing existing link)
                    if (currentlyLinkedPerson != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(EmeraldSuccess.copy(alpha = if (effectiveDark) 0.14f else 0.08f))
                                .border(
                                    0.8.dp,
                                    EmeraldSuccess.copy(alpha = if (effectiveDark) 0.35f else 0.24f),
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldSuccess)
                            )
                            Text(
                                text = "${currentlyLinkedPerson.getLocalizedName(currentLang)} • ${formatRank(currentlyLinkedPerson.rank, currentLang)}",
                                color = if (effectiveDark) Color(0xFFD1FAE5) else Color(0xFF065F46),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = null,
                                tint = EmeraldSuccess,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    // 3. Search Bar + Live Count Strip
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AuthPillTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = AppStrings.get("user_select_persona_search", currentLang),
                            leadingIcon = Icons.Outlined.Search,
                            isDark = effectiveDark,
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Search,
                            modifier = Modifier.testTag("user_persona_dialog_search_field")
                        )

                        if (!isLoading && personnelList.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = subtleSurface,
                                    border = BorderStroke(0.6.dp, dividerColor)
                                ) {
                                    Text(
                                        text = if (searchQuery.isBlank()) {
                                            "${personnelList.size}"
                                        } else {
                                            "${filteredPersonnel.size} / ${personnelList.size}"
                                        },
                                        color = textSecondary,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }

                                if (searchQuery.isNotBlank()) {
                                    Text(
                                        text = AppStrings.get("cancel", currentLang),
                                        color = accentCyan,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { searchQuery = "" }
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 4. Spacious Scrollable Personnel List (no nested verticalScroll!)
                    UserPersonaSelectableList(
                        personnelList = filteredPersonnel,
                        selectedId = selectedPersonnelId,
                        currentlyLinkedId = currentSelectedId,
                        isSearchActive = searchQuery.isNotBlank(),
                        isLoading = isLoading,
                        errorMessage = errorMessage,
                        isDark = effectiveDark,
                        accentColor = accentCyan,
                        currentLang = currentLang,
                        onSelect = { selectedPersonnelId = it },
                        onRetry = onRefresh,
                        itemTestTagPrefix = "user_persona_dialog_item",
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(min = 84.dp, max = 310.dp)
                    )

                    if (!errorMessage.isNullOrBlank() && personnelList.isNotEmpty()) {
                        Text(
                            text = errorMessage,
                            color = RedDanger,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("user_persona_dialog_error_text")
                        )
                    }

                    HorizontalDivider(color = dividerColor, thickness = 0.8.dp)

                    // 5. Pinned Footer Action Dock
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val chosenId = selectedPersonnelId
                        AuthPrimaryGradientButton(
                            text = AppStrings.get("user_select_persona_confirm", currentLang),
                            enabled = chosenId != null && !isLoading,
                            onClick = {
                                if (chosenId != null) {
                                    onConfirmSelection(chosenId)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("user_persona_dialog_confirm_btn")
                        )

                        if (isMandatory && onSignOut != null) {
                            OutlinedButton(
                                onClick = onSignOut,
                                enabled = !isLoading,
                                border = BorderStroke(1.dp, RedDanger.copy(alpha = 0.48f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("user_persona_dialog_sign_out_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = null,
                                    tint = RedDanger,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = AppStrings.get("auth_sign_out", currentLang),
                                    color = RedDanger,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                )
                            }
                        } else if (currentSelectedId > 0L && onClearSelection != null) {
                            OutlinedButton(
                                onClick = onClearSelection,
                                enabled = !isLoading,
                                border = BorderStroke(1.dp, RedDanger.copy(alpha = 0.42f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("user_persona_dialog_unlink_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LinkOff,
                                    contentDescription = null,
                                    tint = RedDanger,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(7.dp))
                                Text(
                                    text = AppStrings.get("admin_unlink_persona_btn", currentLang),
                                    color = RedDanger,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserPersonaSelectableList(
    personnelList: List<Personnel>,
    selectedId: Long?,
    isLoading: Boolean,
    errorMessage: String?,
    isDark: Boolean,
    accentColor: Color,
    currentLang: AppLanguage,
    onSelect: (Long) -> Unit,
    onRetry: () -> Unit,
    itemTestTagPrefix: String,
    modifier: Modifier = Modifier,
    currentlyLinkedId: Long = 0L,
    isSearchActive: Boolean = false
) {
    val textPrimary = if (isDark) Color.White else SlateTextPrimary
    val textSecondary = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)

    when {
        isLoading && personnelList.isEmpty() -> {
            Box(modifier = modifier, contentAlignment = Alignment.TopCenter) {
                GenericListSkeleton(
                    count = 4,
                    isDark = isDark,
                    statusLabel = AppStrings.get("user_select_persona_loading", currentLang),
                    testTag = "user_persona_shimmer"
                )
            }
        }
        personnelList.isEmpty() -> {
            Column(
                modifier = modifier,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (!errorMessage.isNullOrBlank()) {
                    GenericListSkeleton(
                        count = 2,
                        isDark = isDark,
                        testTag = "user_persona_error_shimmer"
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = if (isDark) 0.14f else 0.10f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSearchActive) Icons.Outlined.SearchOff else Icons.Default.Person,
                        contentDescription = null,
                        tint = if (!errorMessage.isNullOrBlank()) RedDanger else accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = when {
                        !errorMessage.isNullOrBlank() -> errorMessage
                        isSearchActive -> AppStrings.get("no_results", currentLang)
                        else -> AppStrings.get("user_select_persona_empty", currentLang)
                    },
                    color = if (!errorMessage.isNullOrBlank()) RedDanger else textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                if (!isSearchActive) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onRetry,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("user_persona_retry_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = AppStrings.get("user_select_persona_retry", currentLang))
                    }
                }
            }
        }
        else -> {
            LazyColumn(
                modifier = modifier,
                verticalArrangement = Arrangement.spacedBy(7.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(personnelList, key = { it.id }) { person ->
                    val isSelected = selectedId == person.id
                    val isCurrentLink = currentlyLinkedId > 0L && person.id == currentlyLinkedId
                    val itemBgBrush = when {
                        isSelected -> Brush.horizontalGradient(
                            listOf(
                                accentColor.copy(alpha = if (isDark) 0.24f else 0.14f),
                                accentColor.copy(alpha = if (isDark) 0.12f else 0.06f)
                            )
                        )
                        isDark -> Brush.horizontalGradient(
                            listOf(Color(0x99132234), Color(0x80101B29))
                        )
                        else -> Brush.horizontalGradient(
                            listOf(Color(0xF5FFFFFF), Color(0xFFF8FAFC))
                        )
                    }
                    val itemBorder = when {
                        isSelected -> BorderStroke(1.3.dp, accentColor)
                        isCurrentLink -> BorderStroke(1.dp, EmeraldSuccess.copy(alpha = if (isDark) 0.45f else 0.35f))
                        else -> BorderStroke(0.8.dp, if (isDark) Color(0x3364748B) else Color(0xFFE2E8F0))
                    }
                    val initials = remember(person.fullName, person.fullNameLatin, currentLang) {
                        val parts = person.getLocalizedName(currentLang)
                            .trim()
                            .split(Regex("\\s+"))
                            .filter { it.isNotBlank() }
                        when {
                            parts.size >= 2 -> "${parts.first().first()}${parts.last().first()}".uppercase()
                            parts.size == 1 -> parts.first().take(2).uppercase()
                            else -> "?"
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 58.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(itemBgBrush)
                            .border(itemBorder, RoundedCornerShape(15.dp))
                            .clickable { onSelect(person.id) }
                            .testTag("${itemTestTagPrefix}_${person.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 11.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(11.dp)
                        ) {
                            // Executive Monogram Squircle
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(
                                        if (isSelected) {
                                            Brush.linearGradient(
                                                listOf(
                                                    accentColor,
                                                    accentColor.copy(alpha = 0.72f)
                                                )
                                            )
                                        } else {
                                            Brush.linearGradient(
                                                listOf(
                                                    accentColor.copy(alpha = if (isDark) 0.24f else 0.14f),
                                                    accentColor.copy(alpha = if (isDark) 0.10f else 0.06f)
                                                )
                                            )
                                        }
                                    )
                                    .border(
                                        0.7.dp,
                                        if (isSelected) Color.White.copy(alpha = 0.35f)
                                        else accentColor.copy(alpha = if (isDark) 0.32f else 0.20f),
                                        RoundedCornerShape(11.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = initials,
                                    color = if (isSelected) contrastOnAccent(accentColor) else accentColor,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.4.sp
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = person.getLocalizedName(currentLang),
                                        color = textPrimary,
                                        fontSize = 13.8.sp,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isCurrentLink) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(EmeraldSuccess.copy(alpha = 0.18f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Link,
                                                contentDescription = null,
                                                tint = EmeraldSuccess,
                                                modifier = Modifier.size(10.dp)
                                            )
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val subtitleText = buildString {
                                        append(formatRank(person.rank, currentLang))
                                        if (person.wilaya.isNotBlank()) {
                                            append(" • ")
                                            append(formatWilaya(person.wilaya, currentLang, includeCode = false))
                                        }
                                    }
                                    Text(
                                        text = subtitleText,
                                        color = textSecondary,
                                        fontSize = 11.2.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (person.registrationNumber.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(5.dp),
                                            color = if (isDark) Color.White.copy(alpha = 0.06f) else Color(0xFFF1F5F9)
                                        ) {
                                            Text(
                                                text = "#${person.registrationNumber}",
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = textSecondary,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Icon(
                                imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (isSelected) EmeraldSuccess else textSecondary.copy(alpha = 0.45f),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
