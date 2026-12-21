package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.ui.graphics.Brush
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
import com.example.data.formatWilaya
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SyncDialogLiquidGlassWindow
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlassDialogShell
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.SyncDialogSecureWindow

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
