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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Personnel
import com.example.data.formatRank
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
    val textPrimary = if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = if (effectiveDark) Color(0xFF94A3B8) else Color(0xFF475569)
    val accentCyan = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan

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
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 460.dp)
                    .liquidGlassDialogShell(
                        shape = RoundedCornerShape(28.dp),
                        cornerRadius = 28.dp,
                        isDark = effectiveDark,
                        elevation = 16.dp
                    )
                    .testTag("user_persona_picker_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = AppStrings.get(
                                    if (isAdminMode) "admin_link_persona_title" else "user_select_persona_title",
                                    currentLang
                                ),
                                color = textPrimary,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold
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
                                fontSize = 12.sp
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onRefresh,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("user_persona_dialog_refresh_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = AppStrings.get("refresh", currentLang),
                                    tint = accentCyan
                                )
                            }
                            if (!isMandatory) {
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("user_persona_dialog_close_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = AppStrings.get("cancel", currentLang),
                                        tint = textSecondary
                                    )
                                }
                            }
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
                        modifier = Modifier.testTag("user_persona_dialog_search_field")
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
                        onRetry = onRefresh,
                        itemTestTagPrefix = "user_persona_dialog_item",
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 240.dp)
                    )

                    if (!errorMessage.isNullOrBlank() && personnelList.isNotEmpty()) {
                        Text(
                            text = errorMessage,
                            color = RedDanger,
                            fontSize = 12.5.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("user_persona_dialog_error_text")
                        )
                    }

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
                            border = BorderStroke(1.dp, RedDanger.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("user_persona_dialog_sign_out_btn")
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
                    } else if (currentSelectedId > 0L && onClearSelection != null) {
                        OutlinedButton(
                            onClick = onClearSelection,
                            enabled = !isLoading,
                            border = BorderStroke(1.dp, RedDanger.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("user_persona_dialog_unlink_btn")
                        ) {
                            Text(
                                text = AppStrings.get("admin_unlink_persona_btn", currentLang),
                                color = RedDanger,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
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
    modifier: Modifier = Modifier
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!errorMessage.isNullOrBlank()) {
                    GenericListSkeleton(
                        count = 2,
                        isDark = isDark,
                        testTag = "user_persona_error_shimmer"
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Text(
                        text = errorMessage?.takeIf { it.isNotBlank() }
                            ?: AppStrings.get("user_select_persona_empty", currentLang),
                        color = if (!errorMessage.isNullOrBlank()) RedDanger else textSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    OutlinedButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("user_persona_retry_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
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
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(personnelList, key = { it.id }) { person ->
                    val isSelected = selectedId == person.id
                    val itemBg = when {
                        isSelected && isDark -> accentColor.copy(alpha = 0.22f)
                        isSelected -> accentColor.copy(alpha = 0.14f)
                        isDark -> Color(0x99132234)
                        else -> Color(0xD9FFFFFF)
                    }
                    val itemBorder = if (isSelected) {
                        BorderStroke(1.5.dp, accentColor)
                    } else {
                        BorderStroke(1.dp, if (isDark) Color(0x3864748B) else Color(0x66CBD5E1))
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = itemBg,
                        border = itemBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelect(person.id) }
                            .testTag("${itemTestTagPrefix}_${person.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) accentColor.copy(alpha = 0.26f)
                                        else accentColor.copy(alpha = 0.12f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = person.getLocalizedName(currentLang),
                                    color = textPrimary,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subtitleText = buildString {
                                    append(formatRank(person.rank, currentLang))
                                    if (person.registrationNumber.isNotBlank()) {
                                        append(" • ")
                                        append(person.registrationNumber)
                                    }
                                }
                                Text(
                                    text = subtitleText,
                                    color = textSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = EmeraldSuccess,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
