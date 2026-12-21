package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DutyReferenceInfo
import com.example.data.LastShortLeaveInfo
import com.example.data.LeaveRecord
import com.example.data.LeaveStatus
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.data.formatWilaya
import com.example.ui.components.PersonnelCard
import com.example.ui.theme.EligibleDeepRed
import com.example.ui.theme.EligibleDeepRedDark
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.liquidGlass
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.util.Locale

@Composable
fun EligiblePersonnelScreen(
    allPersonnel: List<Personnel>,
    allLeaves: List<LeaveRecord>,
    dutyReferenceMap: Map<Long, DutyReferenceInfo>,
    lastShortLeaveMap: Map<Long, LastShortLeaveInfo>,
    upcomingScheduledLeavesMap: Map<Long, List<LeaveRecord>>,
    dutyThresholdDays: Int,
    todayMillis: Long,
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    animationsEnabled: Boolean,
    isReadOnly: Boolean,
    onBack: () -> Unit,
    onSelectPersonnel: (Long) -> Unit,
    onTogglePin: (Personnel) -> Unit,
    onSwipeDelete: (Personnel) -> Unit,
    topBarClearance: Dp = 0.dp,
    bottomDockClearance: Dp = 0.dp
) {
    BackHandler(onBack = onBack)

    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
    val eligibleAccent = if (effectiveDark) EligibleDeepRedDark else EligibleDeepRed
    val borderColor = if (effectiveDark) Color(0xFF2B3548) else Color(0xFFE5E9F2)
    val fieldBg = if (effectiveDark) Color(0x661E293B) else Color(0xFFF8FAFC)

    val dayStart = remember(todayMillis) { Personnel.toStartOfDay(todayMillis) }
    var searchQuery by remember { mutableStateOf("") }

    val eligiblePersonnel = remember(allPersonnel, allLeaves, dutyReferenceMap, dutyThresholdDays, dayStart) {
        allPersonnel
            .filter { person ->
                person.effectiveStatus(allLeaves, dayStart) == LeaveStatus.ON_DUTY &&
                    person.isEligibleForLeave(dutyThresholdDays, allLeaves, dayStart)
            }
            .sortedByDescending { person ->
                dutyReferenceMap[person.id]?.daysSinceReference ?: person.daysSinceDutyReturn
            }
    }

    val filteredEligible = remember(eligiblePersonnel, searchQuery, currentLang) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        if (q.isEmpty()) {
            eligiblePersonnel
        } else {
            eligiblePersonnel.filter { p ->
                p.fullName.lowercase(Locale.getDefault()).contains(q) ||
                    p.fullNameLatin.lowercase(Locale.getDefault()).contains(q) ||
                    p.registrationNumber.lowercase(Locale.getDefault()).contains(q) ||
                    formatRank(p.rank, currentLang).lowercase(Locale.getDefault()).contains(q) ||
                    formatWilaya(p.wilaya, currentLang, includeCode = false).lowercase(Locale.getDefault()).contains(q)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("eligible_personnel_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (topBarClearance > 0.dp) {
            Spacer(modifier = Modifier.height(topBarClearance))
        } else {
            Spacer(
                modifier = Modifier
                    .statusBarsPadding()
                    .height(10.dp)
            )
        }

        // Executive Crimson Glass Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .align(Alignment.CenterHorizontally)
                .liquidGlass(
                    shape = RoundedCornerShape(22.dp),
                    elevation = 6.dp,
                    isDark = effectiveDark,
                    cornerRadius = 22.dp
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                eligibleAccent.copy(alpha = if (effectiveDark) 0.18f else 0.09f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("eligible_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = AppStrings.get("back", currentLang),
                        tint = textPrimary
                    )
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Brush.linearGradient(listOf(eligibleAccent, Color(0xFF7F1D1D))))
                        .border(0.8.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = AppStrings.get("page_eligible_title", currentLang),
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${eligiblePersonnel.size} ${AppStrings.get("unit_personnel_count", currentLang)} • $dutyThresholdDays+ ${AppStrings.get("days", currentLang)}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = eligibleAccent.copy(alpha = if (effectiveDark) 0.24f else 0.13f),
                    border = BorderStroke(0.9.dp, eligibleAccent.copy(alpha = 0.35f)),
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    Text(
                        text = "${filteredEligible.size}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (effectiveDark) Color(0xFFFCA5A5) else EligibleDeepRed,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // Search inside Eligible list (shown only when there are eligible people)
        if (eligiblePersonnel.isNotEmpty()) {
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
                        tint = eligibleAccent,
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
                    focusedBorderColor = eligibleAccent,
                    unfocusedBorderColor = borderColor,
                    focusedContainerColor = fieldBg,
                    unfocusedContainerColor = fieldBg,
                    focusedTextColor = textPrimary,
                    unfocusedTextColor = textPrimary,
                    cursorColor = eligibleAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .align(Alignment.CenterHorizontally)
                    .testTag("eligible_search_field")
            )
        }

        if (filteredEligible.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(bottom = maxOf(bottomDockClearance, 72.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 24.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(eligibleAccent.copy(alpha = if (effectiveDark) 0.16f else 0.10f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = eligibleAccent,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = if (eligiblePersonnel.isEmpty()) {
                            AppStrings.get("eligible_empty_title", currentLang)
                        } else {
                            AppStrings.get("no_results", currentLang)
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        textAlign = TextAlign.Center
                    )
                    if (eligiblePersonnel.isEmpty()) {
                        Text(
                            text = AppStrings.get("eligible_empty_sub", currentLang),
                            fontSize = 12.5.sp,
                            color = textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .widthIn(max = 720.dp)
                    .align(Alignment.CenterHorizontally)
                    .testTag("eligible_personnel_list"),
                contentPadding = PaddingValues(
                    top = 2.dp,
                    bottom = maxOf(bottomDockClearance + 20.dp, 96.dp)
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredEligible, key = { it.id }) { person ->
                    val effectiveDays = dutyReferenceMap[person.id]?.daysSinceReference ?: person.daysSinceDutyReturn
                    PersonnelCard(
                        personnel = person,
                        dutyThresholdDays = dutyThresholdDays,
                        onOpenDetails = { onSelectPersonnel(person.id) },
                        isDarkMode = effectiveDark,
                        animationsEnabled = animationsEnabled,
                        currentLang = currentLang,
                        effectiveDaysSinceDuty = effectiveDays,
                        lastShortLeaveInfo = lastShortLeaveMap[person.id],
                        upcomingScheduledLeaves = upcomingScheduledLeavesMap[person.id].orEmpty(),
                        onTogglePin = { onTogglePin(person) },
                        onSwipeDelete = { onSwipeDelete(person) },
                        isReadOnly = isReadOnly,
                        modifier = Modifier.testTag("eligible_person_card_${person.id}")
                    )
                }
            }
        }
    }
}
