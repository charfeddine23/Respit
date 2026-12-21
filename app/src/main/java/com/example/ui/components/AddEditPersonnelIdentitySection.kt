package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.algerianRanks
import com.example.data.formatRank
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddEditIdentitySectionCard(
    fullName: String,
    onFullNameChange: (String) -> Unit,
    fullNameLatin: String,
    onFullNameLatinChange: (String) -> Unit,
    rank: String,
    onRankChange: (String) -> Unit,
    rankDropdownExpanded: Boolean,
    onRankDropdownExpandedChange: (Boolean) -> Unit,
    regNumber: String,
    onRegNumberChange: (String) -> Unit,
    selectedWilayaEntry: WilayaEntry,
    showWilayaPickerDialog: Boolean,
    onOpenWilayaPicker: () -> Unit,
    secondNameFocusRequester: FocusRequester,
    regNumberFocusRequester: FocusRequester,
    focusManager: FocusManager,
    haptic: HapticFeedback,
    primaryColor: Color,
    secondaryColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    effectiveDark: Boolean,
    inputColors: TextFieldColors,
    currentLang: AppLanguage
) {
    DialogSectionCard(
        title = AppStrings.get("dialog_sec_identity", currentLang),
        icon = Icons.Default.Person,
        accentColor = primaryColor,
        secondaryAccent = secondaryColor,
        isDarkMode = effectiveDark
    ) {
        val arabicNameField: @Composable (Boolean) -> Unit = { isFirst ->
            HighlightedFieldWrapper(
                label = AppStrings.get("full_name_ar_label", currentLang),
                accentColor = primaryColor,
                isDarkMode = effectiveDark
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = onFullNameChange,
                    placeholder = { Text(AppStrings.get("full_name_ar_placeholder", currentLang)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = primaryColor,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        if (fullName.isNotEmpty()) {
                            IconButton(
                                onClick = { onFullNameChange("") },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = AppStrings.get("clear_icon_desc", currentLang),
                                    tint = textSecondary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = {
                            if (isFirst) secondNameFocusRequester.requestFocus()
                            else regNumberFocusRequester.requestFocus()
                        }
                    ),
                    singleLine = true,
                    colors = inputColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (!isFirst) Modifier.focusRequester(secondNameFocusRequester) else Modifier)
                        .testTag("full_name_input"),
                    shape = RoundedCornerShape(14.dp)
                )
            }
        }

        val latinNameField: @Composable (Boolean) -> Unit = { isFirst ->
            HighlightedFieldWrapper(
                label = AppStrings.get("full_name_latin_label", currentLang),
                accentColor = primaryColor,
                isDarkMode = effectiveDark
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = fullNameLatin,
                        onValueChange = onFullNameLatinChange,
                        placeholder = { Text(AppStrings.get("full_name_latin_placeholder", currentLang)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Translate,
                                contentDescription = null,
                                tint = primaryColor,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            if (fullNameLatin.isNotEmpty()) {
                                IconButton(
                                    onClick = { onFullNameLatinChange("") },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = AppStrings.get("clear_icon_desc", currentLang),
                                        tint = textSecondary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = {
                                if (isFirst) secondNameFocusRequester.requestFocus()
                                else regNumberFocusRequester.requestFocus()
                            }
                        ),
                        singleLine = true,
                        colors = inputColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (!isFirst) Modifier.focusRequester(secondNameFocusRequester) else Modifier)
                            .testTag("full_name_latin_input"),
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }
        }

        if (currentLang == AppLanguage.ARABIC) {
            arabicNameField(true)
            latinNameField(false)
        } else {
            latinNameField(true)
            arabicNameField(false)
        }

        Text(
            text = AppStrings.get("bilingual_name_hint", currentLang),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.5.sp,
            color = textSecondary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        // Highlighted Military Rank Selector
        HighlightedFieldWrapper(
            label = AppStrings.get("rank_label", currentLang),
            accentColor = primaryColor,
            isDarkMode = effectiveDark
        ) {
            ExposedDropdownMenuBox(
                expanded = rankDropdownExpanded,
                onExpandedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onRankDropdownExpandedChange(!rankDropdownExpanded)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = formatRank(rank, currentLang),
                    onValueChange = {},
                    readOnly = true,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = primaryColor,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = rankDropdownExpanded)
                    },
                    colors = inputColors,
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
                ExposedDropdownMenu(
                    expanded = rankDropdownExpanded,
                    onDismissRequest = { onRankDropdownExpandedChange(false) },
                    modifier = Modifier.heightIn(max = 300.dp)
                ) {
                    algerianRanks.forEach { r ->
                        val selected = r == rank
                        DropdownMenuItem(
                            text = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = formatRank(r, currentLang),
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                        color = if (selected) primaryColor else Color.Unspecified
                                    )
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = primaryColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            },
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRankChange(r)
                                onRankDropdownExpandedChange(false)
                            }
                        )
                    }
                }
            }
        }

        // Highlighted Registration Number
        HighlightedFieldWrapper(
            label = AppStrings.get("reg_number_label", currentLang),
            accentColor = primaryColor,
            isDarkMode = effectiveDark
        ) {
            OutlinedTextField(
                value = regNumber,
                onValueChange = onRegNumberChange,
                placeholder = {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text("1.2026.00000")
                    }
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Badge,
                        contentDescription = null,
                        tint = primaryColor,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    if (regNumber.isNotEmpty()) {
                        IconButton(
                            onClick = { onRegNumberChange("") },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = AppStrings.get("clear_icon_desc", currentLang),
                                tint = textSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { focusManager.clearFocus() }
                ),
                singleLine = true,
                colors = inputColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(regNumberFocusRequester)
                    .testTag("reg_number_input"),
                shape = RoundedCornerShape(14.dp)
            )
        }

        // Highlighted Luxury Wilaya Selector Tile (Opens Dedicated Searchable Glass Picker)
        HighlightedFieldWrapper(
            label = AppStrings.get("wilaya_label", currentLang).replace(":", ""),
            accentColor = primaryColor,
            isDarkMode = effectiveDark
        ) {
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenWilayaPicker()
                },
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .liquidGlassPanel(
                        shape = RoundedCornerShape(16.dp),
                        cornerRadius = 16.dp,
                        isDark = effectiveDark,
                        accent = primaryColor,
                        secondaryAccent = secondaryColor,
                        isSelected = showWilayaPickerDialog,
                        softTintWhenSelected = true
                    )
                    .testTag("wilaya_selector_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .liquidGlassPanel(
                                    shape = RoundedCornerShape(12.dp),
                                    cornerRadius = 12.dp,
                                    isDark = effectiveDark,
                                    accent = primaryColor,
                                    secondaryAccent = secondaryColor,
                                    isSelected = true,
                                    softTintWhenSelected = false
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = selectedWilayaEntry.code.ifBlank { "--" },
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 14.sp
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (currentLang == AppLanguage.ARABIC) {
                                    selectedWilayaEntry.arabicName
                                } else {
                                    selectedWilayaEntry.latinName
                                },
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (currentLang == AppLanguage.ARABIC) {
                                    selectedWilayaEntry.latinName
                                } else {
                                    selectedWilayaEntry.arabicName
                                },
                                fontSize = 11.sp,
                                color = textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .liquidGlassPanel(
                                shape = CircleShape,
                                cornerRadius = 17.dp,
                                isDark = effectiveDark,
                                accent = primaryColor,
                                secondaryAccent = secondaryColor,
                                isSelected = true,
                                softTintWhenSelected = true
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = AppStrings.get("wilaya_picker_title", currentLang),
                            tint = primaryColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
