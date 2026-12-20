package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.algerianWilayas
import com.example.data.normalizeWilaya
import com.example.ui.theme.SyncDialogLiquidGlassWindow
import com.example.ui.theme.liquidGlassDialogShell
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.SyncDialogSecureWindow
import java.text.Normalizer
import java.util.Locale

internal data class WilayaEntry(
    val canonical: String,
    val code: String,
    val arabicName: String,
    val latinName: String,
    val normalizedLatin: String
)

internal fun foldLatinAccents(input: String): String {
    val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
    return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").lowercase(Locale.US)
}

internal fun parseWilayaEntry(raw: String): WilayaEntry {
    val canonical = normalizeWilaya(raw)
    val parts = canonical.split(" - ").map { it.trim() }
    val code = parts.getOrNull(0).orEmpty()
    val ar = parts.getOrNull(1).orEmpty().ifBlank { canonical }
    val latin = parts.getOrNull(2).orEmpty().ifBlank { ar }
    return WilayaEntry(
        canonical = canonical,
        code = code,
        arabicName = ar,
        latinName = latin,
        normalizedLatin = foldLatinAccents(latin)
    )
}


@Composable
internal fun LuxuryWilayaPickerDialog(
    selectedWilaya: String,
    onSelectWilaya: (String) -> Unit,
    onDismiss: () -> Unit,
    effectiveDark: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    inputColors: androidx.compose.material3.TextFieldColors,
    currentLang: AppLanguage,
    animationsEnabled: Boolean,
    isNoScreenshotEnabled: Boolean
) {
    val haptic = LocalHapticFeedback.current
    var searchQuery by remember { mutableStateOf("") }
    val allEntries = remember { algerianWilayas.map { parseWilayaEntry(it) } }
    val selectedCanonical = remember(selectedWilaya) { normalizeWilaya(selectedWilaya) }

    val filteredEntries = remember(searchQuery, allEntries) {
        val rawQ = searchQuery.trim()
        if (rawQ.isEmpty()) {
            allEntries
        } else {
            val foldedQ = foldLatinAccents(rawQ)
            val paddedDigits = rawQ.takeIf { it.all { ch -> ch.isDigit() } }?.padStart(2, '0')
            allEntries.filter { entry ->
                entry.code.contains(rawQ, ignoreCase = true) ||
                    (paddedDigits != null && entry.code == paddedDigits) ||
                    entry.arabicName.contains(rawQ, ignoreCase = true) ||
                    entry.latinName.contains(rawQ, ignoreCase = true) ||
                    entry.normalizedLatin.contains(foldedQ) ||
                    entry.canonical.contains(rawQ, ignoreCase = true)
            }.sortedWith(
                compareByDescending<WilayaEntry> {
                    paddedDigits != null && it.code == paddedDigits
                }.thenByDescending {
                    it.code.startsWith(rawQ)
                }
            )
        }
    }

    val dialogLayoutDir = if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val glassDividerColor = if (effectiveDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.65f)
    val entranceState = remember { MutableTransitionState(!animationsEnabled).apply { targetState = true } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SyncDialogSecureWindow(enabled = isNoScreenshotEnabled)
        SyncDialogLiquidGlassWindow()

        CompositionLocalProvider(LocalLayoutDirection provides dialogLayoutDir) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .imePadding(),
                contentAlignment = Alignment.Center
            ) {
                AnimatedVisibility(
                    visibleState = entranceState,
                    enter = if (animationsEnabled) {
                        fadeIn(tween(180)) + scaleIn(initialScale = 0.94f)
                    } else EnterTransition.None,
                    exit = if (animationsEnabled) {
                        fadeOut(tween(120)) + scaleOut(targetScale = 0.96f)
                    } else ExitTransition.None
                ) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = Color.Transparent,
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .heightIn(max = 600.dp)
                            .liquidGlassDialogShell(
                                shape = RoundedCornerShape(28.dp),
                                cornerRadius = 28.dp,
                                isDark = effectiveDark,
                                primaryAccent = primaryColor,
                                secondaryAccent = secondaryColor,
                                minOpacity = 0.96f
                            )
                            .testTag("luxury_wilaya_picker_dialog")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Header
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                primaryColor.copy(alpha = if (effectiveDark) 0.24f else 0.14f),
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
                                                .size(42.dp)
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
                                                imageVector = Icons.Default.LocationOn,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }

                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = AppStrings.get("wilaya_picker_title", currentLang),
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
                                                        text = "${filteredEntries.size}",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Black,
                                                        color = primaryColor,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = AppStrings.get("wilaya_picker_sub", currentLang),
                                                fontSize = 10.5.sp,
                                                color = textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Surface(
                                        onClick = onDismiss,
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
                                            .testTag("wilaya_picker_close_btn")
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
                                // Luxury Search Box (Number or Name)
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = {
                                        Text(
                                            AppStrings.get("wilaya_search_placeholder", currentLang),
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
                                        if (searchQuery.isNotEmpty()) {
                                            IconButton(onClick = { searchQuery = "" }) {
                                                Icon(
                                                    imageVector = Icons.Default.Clear,
                                                    contentDescription = AppStrings.get("clear_icon_desc", currentLang),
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
                                        .testTag("wilaya_dropdown_search_input")
                                )

                                if (filteredEntries.isEmpty()) {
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
                                                imageVector = Icons.Default.LocationOn,
                                                contentDescription = null,
                                                tint = primaryColor.copy(alpha = 0.7f),
                                                modifier = Modifier.size(32.dp)
                                            )
                                            Text(
                                                text = AppStrings.get("wilaya_not_found", currentLang),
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
                                            .heightIn(min = 120.dp, max = 380.dp)
                                            .testTag("wilaya_picker_list"),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(filteredEntries, key = { it.canonical }) { entry ->
                                            val isSelected = entry.canonical == selectedCanonical
                                            Surface(
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onSelectWilaya(entry.canonical)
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
                                                    .testTag("wilaya_item_${entry.code}")
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    // Glowing 2-Digit Wilaya Code Badge
                                                    Box(
                                                        modifier = Modifier
                                                            .size(40.dp)
                                                            .liquidGlassPanel(
                                                                shape = RoundedCornerShape(12.dp),
                                                                cornerRadius = 12.dp,
                                                                isDark = effectiveDark,
                                                                accent = primaryColor,
                                                                secondaryAccent = secondaryColor,
                                                                isSelected = isSelected,
                                                                softTintWhenSelected = !isSelected
                                                            ),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = entry.code,
                                                            fontFamily = FontFamily.Monospace,
                                                            fontWeight = FontWeight.Black,
                                                            fontSize = 14.sp,
                                                            color = if (isSelected) Color.White else primaryColor
                                                        )
                                                    }

                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = if (currentLang == AppLanguage.ARABIC) {
                                                                entry.arabicName
                                                            } else {
                                                                entry.latinName
                                                            },
                                                            fontWeight = if (isSelected) FontWeight.Black else FontWeight.Bold,
                                                            fontSize = 14.sp,
                                                            color = if (isSelected) primaryColor else textPrimary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = if (currentLang == AppLanguage.ARABIC) {
                                                                entry.latinName
                                                            } else {
                                                                entry.arabicName
                                                            },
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
}
