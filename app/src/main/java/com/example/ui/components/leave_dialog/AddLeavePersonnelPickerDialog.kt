package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.ui.theme.SyncDialogLiquidGlassWindow
import com.example.ui.theme.liquidGlassDialogShell
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.SyncDialogSecureWindow

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.material3.TextFieldColors

@Composable
internal fun AddLeavePersonnelPickerDialog(
    filteredPersonnel: List<Personnel>,
    selectedPersonnel: Personnel?,
    selectedPersonnelId: Long?,
    personnelSearchQuery: String,
    effectiveDark: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    glassDividerColor: Color,
    inputColors: TextFieldColors,
    dialogLayoutDir: LayoutDirection,
    currentLang: AppLanguage,
    isNoScreenshotEnabled: Boolean,
    haptic: HapticFeedback,
    onSearchQueryChange: (String) -> Unit,
    onSelectPersonnelId: (Long) -> Unit,
    onDismiss: () -> Unit
) {
Dialog(
    onDismissRequest = { onDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false)
) {
    SyncDialogSecureWindow(enabled = isNoScreenshotEnabled)
    SyncDialogLiquidGlassWindow()

    CompositionLocalProvider(LocalLayoutDirection provides dialogLayoutDir) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color.Transparent,
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .heightIn(max = 560.dp)
                .liquidGlassDialogShell(
                    shape = RoundedCornerShape(28.dp),
                    cornerRadius = 28.dp,
                    isDark = effectiveDark,
                    primaryAccent = primaryColor,
                    secondaryAccent = secondaryColor,
                    minOpacity = 0.96f
                )
                .testTag("add_leave_personnel_picker_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Liquid Glass Picker Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    primaryColor.copy(alpha = if (effectiveDark) 0.22f else 0.12f),
                                    secondaryColor.copy(alpha = if (effectiveDark) 0.12f else 0.06f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .liquidGlassPanel(
                                        shape = RoundedCornerShape(13.dp),
                                        cornerRadius = 13.dp,
                                        isDark = effectiveDark,
                                        accent = primaryColor,
                                        secondaryAccent = secondaryColor,
                                        isSelected = true,
                                        softTintWhenSelected = false
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Text(
                                text = AppStrings.get("select_personnel_label", currentLang),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Box(
                                modifier = Modifier.liquidGlassPanel(
                                    shape = RoundedCornerShape(50.dp),
                                    cornerRadius = 50.dp,
                                    isDark = effectiveDark,
                                    accent = primaryColor,
                                    secondaryAccent = secondaryColor,
                                    isSelected = true,
                                    softTintWhenSelected = true
                                )
                            ) {
                                Text(
                                    text = "${filteredPersonnel.size}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = primaryColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Surface(
                            onClick = { onDismiss() },
                            shape = CircleShape,
                            color = Color.Transparent,
                            modifier = Modifier
                                .size(48.dp)
                                .liquidGlassPanel(
                                    shape = CircleShape,
                                    cornerRadius = 24.dp,
                                    isDark = effectiveDark,
                                    accent = primaryColor,
                                    secondaryAccent = secondaryColor
                                )
                                .testTag("add_leave_personnel_picker_close_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = AppStrings.get("close", currentLang),
                                    tint = textSecondary
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = glassDividerColor)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Liquid Glass Search Bar
                    OutlinedTextField(
                        value = personnelSearchQuery,
                        onValueChange = { onSearchQueryChange(it) },
                        placeholder = {
                            Text(
                                AppStrings.get("search_personnel_hint", currentLang),
                                fontSize = 12.5.sp,
                                color = textSecondary
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = primaryColor
                            )
                        },
                        trailingIcon = {
                            if (personnelSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = AppStrings.get("clear_search", currentLang),
                                        tint = textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = inputColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_leave_personnel_search")
                    )

                    // Scrollable Liquid Glass Personnel List
                    if (filteredPersonnel.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .liquidGlassPanel(
                                    shape = RoundedCornerShape(18.dp),
                                    cornerRadius = 18.dp,
                                    isDark = effectiveDark,
                                    accent = primaryColor,
                                    secondaryAccent = secondaryColor
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = primaryColor.copy(alpha = 0.7f),
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = AppStrings.get("no_results", currentLang),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredPersonnel, key = { it.id }) { person ->
                                val isSelected = person.id == selectedPersonnel?.id
                                Surface(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectPersonnelId(person.id)
                                        onDismiss()
                                        onSearchQueryChange("")
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.Transparent,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .liquidGlassPanel(
                                            shape = RoundedCornerShape(16.dp),
                                            cornerRadius = 16.dp,
                                            isDark = effectiveDark,
                                            accent = primaryColor,
                                            secondaryAccent = secondaryColor,
                                            isSelected = isSelected,
                                            softTintWhenSelected = true
                                        )
                                        .testTag("add_leave_personnel_item_${person.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .liquidGlassPanel(
                                                    shape = CircleShape,
                                                    cornerRadius = 18.dp,
                                                    isDark = effectiveDark,
                                                    accent = primaryColor,
                                                    secondaryAccent = secondaryColor,
                                                    isSelected = isSelected,
                                                    softTintWhenSelected = !isSelected
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Person,
                                                contentDescription = null,
                                                tint = if (isSelected) Color.White else primaryColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = person.getLocalizedName(currentLang),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.5.sp,
                                                color = textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${formatRank(person.rank, currentLang)} • ${person.registrationNumber}",
                                                fontSize = 11.sp,
                                                color = textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = primaryColor,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}
}
