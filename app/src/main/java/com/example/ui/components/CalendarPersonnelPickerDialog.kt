package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.data.LeaveRecord
import com.example.data.Personnel
import com.example.data.PersonnelCalendarCalculator
import com.example.data.formatRank
import com.example.data.formatWilaya
import com.example.ui.theme.CalendarLeaveGreen
import com.example.ui.theme.CalendarLeaveGreenDeep
import com.example.ui.theme.CalendarLeaveGreenLight
import com.example.ui.theme.EligibleDeepRed
import com.example.ui.theme.EligibleDeepRedDark
import com.example.ui.theme.SyncDialogLiquidGlassWindow
import com.example.ui.theme.liquidGlassDialogShell
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.SyncDialogSecureWindow
import java.util.Locale

private data class CalendarPickerRowSummary(
    val daysOnDuty: Long,
    val isOnLeave: Boolean,
    val isEligible: Boolean
)

@Composable
internal fun CalendarPersonnelPickerDialog(
    allPersonnel: List<Personnel>,
    allLeaves: List<LeaveRecord>,
    selectedPersonnelId: Long,
    dutyThresholdDays: Int,
    todayStartMillis: Long,
    effectiveDark: Boolean,
    accent: Color,
    accentDeep: Color,
    textPrimary: Color,
    textSecondary: Color,
    borderColor: Color,
    currentLang: AppLanguage,
    isNoScreenshotEnabled: Boolean,
    onSelectPersonnel: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val layoutDir = if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val dividerColor = if (effectiveDark) Color(0x28475569) else Color(0x30CBD5E1)
    val rowSurface = if (effectiveDark) Color(0x99162238) else Color(0xF5FFFFFF)
    val fieldBg = if (effectiveDark) Color(0x661E293B) else Color(0xFFF6F7FC)

    var searchQuery by remember { mutableStateOf("") }

    val rowSummaries = remember(allPersonnel, allLeaves, dutyThresholdDays, todayStartMillis) {
        val leavesByPerson = allLeaves.groupBy { it.personnelId }
        allPersonnel.associate { person ->
            val personLeaves = leavesByPerson[person.id].orEmpty()
            val intervals = PersonnelCalendarCalculator.buildLeaveIntervals(person, personLeaves)
            val eval = PersonnelCalendarCalculator.evaluateDay(
                person = person,
                intervals = intervals,
                targetDayMillis = todayStartMillis,
                thresholdDays = dutyThresholdDays,
                todayMillis = todayStartMillis
            )
            person.id to CalendarPickerRowSummary(
                daysOnDuty = eval.daysOnDutyAtTarget,
                isOnLeave = eval.isOnRegularLeaveOnDate,
                isEligible = eval.isEligibleOnDate
            )
        }
    }

    val filteredPersonnel = remember(allPersonnel, searchQuery, currentLang) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        if (q.isEmpty()) {
            allPersonnel
        } else {
            allPersonnel.filter { p ->
                p.fullName.lowercase(Locale.getDefault()).contains(q) ||
                    p.fullNameLatin.lowercase(Locale.getDefault()).contains(q) ||
                    p.registrationNumber.lowercase(Locale.getDefault()).contains(q) ||
                    formatRank(p.rank, currentLang).lowercase(Locale.getDefault()).contains(q) ||
                    formatWilaya(p.wilaya, currentLang, includeCode = false).lowercase(Locale.getDefault()).contains(q)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SyncDialogSecureWindow(enabled = isNoScreenshotEnabled)
        SyncDialogLiquidGlassWindow()
        CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.93f)
                    .widthIn(max = 480.dp)
                    .heightIn(max = 580.dp)
                    .liquidGlassDialogShell(
                        shape = RoundedCornerShape(28.dp),
                        cornerRadius = 28.dp,
                        isDark = effectiveDark,
                        primaryAccent = accent,
                        secondaryAccent = CalendarLeaveGreen,
                        minOpacity = 0.97f
                    )
                    .clip(RoundedCornerShape(28.dp))
                    .testTag("calendar_person_picker_dialog")
            ) {
                // Subtle executive top halo
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    accent.copy(alpha = if (effectiveDark) 0.18f else 0.11f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                Column(modifier = Modifier.fillMaxWidth()) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(Brush.linearGradient(listOf(accent, accentDeep)))
                                .border(
                                    0.8.dp,
                                    Color.White.copy(alpha = 0.28f),
                                    RoundedCornerShape(13.dp)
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

                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = AppStrings.get("select_personnel_label", currentLang),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                shape = CircleShape,
                                color = accent.copy(alpha = if (effectiveDark) 0.22f else 0.12f)
                            ) {
                                Text(
                                    text = "${filteredPersonnel.size}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("calendar_person_picker_close")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (effectiveDark) Color(0x33FFFFFF) else Color(0x140F172A)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = AppStrings.get("close", currentLang),
                                    tint = textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = dividerColor, thickness = 0.8.dp)

                    // Search + Personnel List
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = AppStrings.get("search_personnel_hint", currentLang),
                                    fontSize = 12.5.sp,
                                    color = textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(19.dp)
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = AppStrings.get("clear_search", currentLang),
                                            tint = textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accent,
                                unfocusedBorderColor = borderColor,
                                focusedContainerColor = fieldBg,
                                unfocusedContainerColor = fieldBg,
                                focusedTextColor = textPrimary,
                                unfocusedTextColor = textPrimary,
                                cursorColor = accent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("calendar_person_picker_search")
                        )

                        if (filteredPersonnel.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = if (effectiveDark) 0.16f else 0.10f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SearchOff,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Text(
                                    text = AppStrings.get("no_results", currentLang),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false)
                                    .heightIn(min = 120.dp, max = 380.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp),
                                contentPadding = PaddingValues(vertical = 2.dp)
                            ) {
                                items(filteredPersonnel, key = { it.id }) { person ->
                                    val isCurrent = person.id == selectedPersonnelId
                                    val summary = rowSummaries[person.id]
                                    val statusColor = when {
                                        summary?.isOnLeave == true -> CalendarLeaveGreen
                                        summary?.isEligible == true -> if (effectiveDark) EligibleDeepRedDark else EligibleDeepRed
                                        else -> accent
                                    }
                                    val badgeTextColor = when {
                                        summary?.isOnLeave == true -> if (effectiveDark) CalendarLeaveGreenLight else CalendarLeaveGreenDeep
                                        summary?.isEligible == true -> if (effectiveDark) Color(0xFFFCA5A5) else EligibleDeepRed
                                        else -> accent
                                    }
                                    val localizedName = person.getLocalizedName(currentLang)
                                    val monogram = remember(localizedName) {
                                        localizedName
                                            .trim()
                                            .split(Regex("\\s+"))
                                            .filter { it.isNotBlank() }
                                            .take(2)
                                            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                                            .joinToString("")
                                            .ifBlank { "?" }
                                    }
                                    val metaLine = remember(person, currentLang) {
                                        buildList {
                                            formatRank(person.rank, currentLang).takeIf { it.isNotBlank() }?.let(::add)
                                            formatWilaya(person.wilaya, currentLang, includeCode = false).takeIf { it.isNotBlank() }?.let(::add)
                                        }.joinToString(" • ")
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (isCurrent) accent.copy(alpha = if (effectiveDark) 0.20f else 0.10f) else rowSurface,
                                        border = BorderStroke(
                                            width = if (isCurrent) 1.3.dp else 0.9.dp,
                                            color = if (isCurrent) accent else borderColor
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 58.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                onSelectPersonnel(person.id)
                                                onDismiss()
                                            }
                                            .testTag("calendar_person_option_${person.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(
                                                        statusColor.copy(alpha = if (effectiveDark) 0.22f else 0.13f)
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = monogram,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = badgeTextColor
                                                )
                                            }

                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = localizedName,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                    color = textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (metaLine.isNotBlank()) {
                                                    Text(
                                                        text = metaLine,
                                                        fontSize = 11.sp,
                                                        color = textSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }

                                            if (summary != null) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = statusColor.copy(alpha = if (effectiveDark) 0.22f else 0.12f)
                                                ) {
                                                    Text(
                                                        text = "${summary.daysOnDuty}/$dutyThresholdDays",
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = badgeTextColor,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }

                                            if (isCurrent) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = null,
                                                    tint = accent,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }
            }
        }
    }
}
