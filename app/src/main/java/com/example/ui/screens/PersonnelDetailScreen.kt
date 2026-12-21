package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LastShortLeaveInfo
import com.example.data.LeaveRecord
import com.example.data.LeaveStatus
import com.example.data.Personnel
import com.example.data.formatLeaveType
import com.example.data.formatRank
import com.example.data.formatWilaya
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EligibleDeepRed
import com.example.ui.theme.EligibleDeepRedContainer
import com.example.ui.theme.EligibleDeepRedContainerDark
import com.example.ui.theme.EligibleDeepRedDark
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalAnimationsEnabled
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.SkyLeaveBlue
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlass
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)

@Composable
fun PersonnelDetailScreen(
    personnel: Personnel,
    dutyThresholdDays: Int,
    effectiveDaysSinceDuty: Long,
    lastShortLeaveInfo: LastShortLeaveInfo?,
    leaveRecordsCount: Int,
    isDarkMode: Boolean,
    animationsEnabled: Boolean = LocalAnimationsEnabled.current,
    currentLang: AppLanguage,
    isReadOnly: Boolean,
    onBack: () -> Unit,
    onConfirmDuty: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onViewHistory: () -> Unit,
    onExtendLeave: (() -> Unit)? = null,
    onQuickAddLeave: (() -> Unit)? = null,
    upcomingScheduledLeaves: List<LeaveRecord> = emptyList(),
    onScheduleFutureLeave: (() -> Unit)? = null,
    onConfirmScheduledLeave: ((LeaveRecord) -> Unit)? = null,
    topClearance: Dp = 0.dp,
    bottomClearance: Dp = 0.dp,
    respectStatusBarInset: Boolean = true,
    isSplitPane: Boolean = false
) {
    BackHandler { onBack() }

    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
    val primaryAccent = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan

    val density = LocalDensity.current
    val statusTopDp = if (respectStatusBarInset) with(density) { WindowInsets.statusBars.getTop(density).toDp() } else 0.dp
    val navBottomDp = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    val resolvedTopPadding = maxOf(topClearance, statusTopDp) + 12.dp
    val resolvedBottomPadding = maxOf(bottomClearance, navBottomDp) + 28.dp

    val status = personnel.status
    val isEligible = personnel.isReturnedToDuty && effectiveDaysSinceDuty >= dutyThresholdDays
    val progress = personnel.leaveProgressFraction
    val animatedProgress = if (animationsEnabled && !personnel.isReturnedToDuty) {
        animateFloatAsState(
            targetValue = progress,
            animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
            label = "detailLeaveProgress"
        ).value
    } else progress


    val visual = when {
        status == LeaveStatus.AT_HOME -> {
            val atHomeAccent = if (effectiveDark) Color(0xFF38BDF8) else SkyLeaveBlue
            DetailStatusVisual(
                color = atHomeAccent,
                bgTint = atHomeAccent.copy(alpha = if (effectiveDark) 0.16f else 0.12f),
                icon = Icons.Default.Home,
                badgeKey = "badge_at_home"
            )
        }
        status == LeaveStatus.RETURNING_TODAY -> DetailStatusVisual(
            color = AmberWarning,
            bgTint = if (effectiveDark) Color(0x29D97706) else Color(0xFFFEF3C7),
            icon = Icons.Default.NotificationsActive,
            badgeKey = "badge_returning_today"
        )
        status == LeaveStatus.OVERDUE -> DetailStatusVisual(
            color = RedDanger,
            bgTint = if (effectiveDark) Color(0x29DC2626) else Color(0xFFFEE2E2),
            icon = Icons.Default.Warning,
            badgeKey = "badge_overdue"
        )
        status == LeaveStatus.ON_DUTY && isEligible -> DetailStatusVisual(
            color = if (effectiveDark) EligibleDeepRedDark else EligibleDeepRed,
            bgTint = if (effectiveDark) EligibleDeepRedContainerDark else EligibleDeepRedContainer,
            icon = Icons.Default.Star,
            badgeKey = "badge_eligible"
        )
        status == LeaveStatus.ON_DUTY -> DetailStatusVisual(
            color = EmeraldSuccess,
            bgTint = if (effectiveDark) Color(0x29059669) else Color(0xFFE6F7F0),
            icon = Icons.Default.Shield,
            badgeKey = "badge_on_duty"
        )
        else -> DetailStatusVisual(
            color = if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary,
            bgTint = if (effectiveDark) Color(0x2464748B) else Color(0xFFF1F5F9),
            icon = Icons.Default.Schedule,
            badgeKey = "badge_upcoming"
        )
    }

    val localizedName = personnel.getLocalizedName(currentLang)
    val secondaryName = remember(personnel.fullName, personnel.fullNameLatin, localizedName) {
        val candidate = if (currentLang == AppLanguage.ARABIC) {
            personnel.fullNameLatin.trim()
        } else {
            personnel.fullName.trim()
        }
        if (candidate.isNotBlank() && !candidate.equals(localizedName.trim(), ignoreCase = true)) {
            candidate
        } else {
            ""
        }
    }
    val localizedRank = formatRank(personnel.rank, currentLang)
    val localizedWilaya = formatWilaya(personnel.wilaya, currentLang, includeCode = true)
    val localizedLeaveType = formatLeaveType(personnel.leaveType, currentLang)
    val daysBadgeText = remember(effectiveDaysSinceDuty) {
        if (effectiveDaysSinceDuty < 0L) "\u200E$effectiveDaysSinceDuty\u200E" else "$effectiveDaysSinceDuty"
    }
    val formattedAddedDate = remember(personnel.addedAtMillis) {
        if (personnel.addedAtMillis > 0L) {
            "\u200E${SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(personnel.addedAtMillis))}\u200E"
        } else {
            "-"
        }
    }

    val innerSurface = if (effectiveDark) Color(0xFF1A253A) else Color(0xFFF6F7FB)
    val innerBorder = if (effectiveDark) Color(0xFF283854) else Color(0xFFE7ECF5)
    val dividerColor = if (effectiveDark) Color(0xFF223048) else Color(0xFFEDF1F7)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("personnel_detail_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            if (isSplitPane) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = if (resolvedTopPadding > 12.dp) resolvedTopPadding - 4.dp else 4.dp,
                            bottom = 6.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .liquidGlass(
                                shape = RoundedCornerShape(16.dp),
                                elevation = 3.dp,
                                isDark = effectiveDark,
                                cornerRadius = 16.dp
                            )
                            .clickable(onClick = onBack)
                            .testTag("personnel_detail_back_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = AppStrings.get("personnel_detail_back_desc", currentLang),
                            tint = textPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    if (!isReadOnly) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .liquidGlass(
                                    shape = RoundedCornerShape(16.dp),
                                    elevation = 3.dp,
                                    isDark = effectiveDark,
                                    cornerRadius = 16.dp
                                )
                                .clickable(onClick = onEdit)
                                .testTag("personnel_detail_top_edit_btn_${personnel.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = AppStrings.get("edit", currentLang),
                                tint = textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.size(48.dp))
                    }
                }
            } else {
                // 1. Minimalist Profile Top Bar (Mockup Screen 2: Back / Centered Profile / Edit Pencil)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = resolvedTopPadding,
                            bottom = 10.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .liquidGlass(
                                shape = RoundedCornerShape(16.dp),
                                elevation = 3.dp,
                                isDark = effectiveDark,
                                cornerRadius = 16.dp
                            )
                            .clickable(onClick = onBack)
                            .testTag("personnel_detail_back_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = AppStrings.get("personnel_detail_back_desc", currentLang),
                            tint = textPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = AppStrings.get("page_profile_title", currentLang),
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!isReadOnly) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .liquidGlass(
                                    shape = RoundedCornerShape(16.dp),
                                    elevation = 3.dp,
                                    isDark = effectiveDark,
                                    cornerRadius = 16.dp
                                )
                                .clickable(onClick = onEdit)
                                .testTag("personnel_detail_top_edit_btn_${personnel.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = AppStrings.get("edit", currentLang),
                                tint = textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.size(48.dp))
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("personnel_detail_scroll"),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = resolvedBottomPadding
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 2. Centered Elevated White Profile Hero Sheet (Mockup Screen 2)
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(
                                shape = RoundedCornerShape(28.dp),
                                elevation = 6.dp,
                                isDark = effectiveDark,
                                cornerRadius = 28.dp
                            )
                            .padding(horizontal = 20.dp, vertical = 22.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Centered Circular Portrait / Days Counter Avatar with soft status halo
                            Box(
                                contentAlignment = Alignment.BottomEnd
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.radialGradient(
                                                listOf(
                                                    visual.color.copy(alpha = if (effectiveDark) 0.28f else 0.16f),
                                                    visual.color.copy(alpha = if (effectiveDark) 0.12f else 0.06f)
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (effectiveDark) Color(0xFF192439) else Color.White,
                                        border = BorderStroke(2.dp, visual.color.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .size(68.dp)
                                            .testTag("personnel_detail_days_counter_${personnel.id}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = daysBadgeText,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = when {
                                                    daysBadgeText.length >= 4 -> 16.sp
                                                    daysBadgeText.length == 3 -> 19.sp
                                                    else -> 23.sp
                                                },
                                                color = visual.color,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    shape = CircleShape,
                                    color = visual.color,
                                    border = BorderStroke(2.dp, if (effectiveDark) Color(0xFF151E30) else Color.White),
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = visual.icon,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = localizedName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = textPrimary,
                                    fontSize = 21.sp,
                                    lineHeight = 26.sp,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                                if (secondaryName.isNotBlank()) {
                                    Text(
                                        text = secondaryName,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = textSecondary,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                                Text(
                                    text = "$localizedRank  •  ${personnel.registrationNumber}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textSecondary,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }

                            if (personnel.isPinned) {
                                Surface(
                                    shape = CircleShape,
                                    color = AmberWarning.copy(alpha = if (effectiveDark) 0.16f else 0.10f),
                                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.35f)),
                                    modifier = Modifier.testTag("personnel_detail_pinned_status_${personnel.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PushPin,
                                            contentDescription = null,
                                            tint = AmberWarning,
                                            modifier = Modifier
                                                .size(13.dp)
                                                .rotate(30f)
                                        )
                                        Text(
                                            text = AppStrings.get("pinned_status_label", currentLang),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = AmberWarning
                                        )
                                    }
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = visual.bgTint,
                                    border = BorderStroke(1.dp, visual.color.copy(alpha = if (effectiveDark) 0.35f else 0.22f))
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(visual.color)
                                        )
                                        Text(
                                            text = AppStrings.get(visual.badgeKey, currentLang),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = visual.color
                                        )
                                    }
                                }
                                if (localizedWilaya.isNotBlank()) {
                                    DetailPillChip(
                                        icon = Icons.Default.LocationOn,
                                        text = localizedWilaya,
                                        tint = textPrimary,
                                        bg = innerSurface,
                                        borderColor = innerBorder,
                                        iconTint = CoralRedAccent,
                                        modifier = Modifier.testTag("personnel_wilaya_${personnel.id}")
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Mockup Screen 2 "Statistics >" 2x2 Elevated White Metric Grid
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = primaryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = AppStrings.get("section_statistics", currentLang),
                                    fontSize = 16.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = textPrimary
                                )
                            }
                            Text(
                                text = AppStrings.get("personnel_info_section_title", currentLang),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = textSecondary
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ProfilePastelStatCard(
                                icon = visual.icon,
                                glowColor = AmberWarning,
                                value = "$daysBadgeText ${AppStrings.get("days", currentLang)}",
                                label = AppStrings.get("days_since_duty_short", currentLang),
                                effectiveDark = effectiveDark,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            ProfilePastelStatCard(
                                icon = Icons.Default.History,
                                glowColor = Color(0xFFD946EF),
                                value = "$leaveRecordsCount",
                                label = AppStrings.get("total_leaves_short", currentLang),
                                effectiveDark = effectiveDark,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ProfilePastelStatCard(
                                icon = Icons.Default.Star,
                                glowColor = primaryAccent,
                                value = "$dutyThresholdDays ${AppStrings.get("days", currentLang)}",
                                label = AppStrings.get("eligibility_target_short", currentLang),
                                effectiveDark = effectiveDark,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            ProfilePastelStatCard(
                                icon = Icons.Default.CalendarMonth,
                                glowColor = EmeraldSuccess,
                                value = formattedAddedDate,
                                label = AppStrings.get("personnel_added_date_label", currentLang),
                                effectiveDark = effectiveDark,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }

                        if (personnel.fullNameLatin.isNotBlank() && secondaryName.isBlank()) {
                            DetailInfoRow(
                                label = AppStrings.get("personnel_latin_name_label", currentLang),
                                value = personnel.fullNameLatin,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                bg = if (effectiveDark) Color(0xFF151E30) else Color.White,
                                borderColor = innerBorder
                            )
                        }
                    }
                }


            // 4. Leave & Duty Status Section Card
            item {
                PersonnelDetailStatusCard(
                    personnel = personnel,
                    visual = visual,
                    effectiveDaysSinceDuty = effectiveDaysSinceDuty,
                    isEligible = isEligible,
                    progress = progress,
                    animatedProgress = animatedProgress,
                    localizedLeaveType = localizedLeaveType,
                    lastShortLeaveInfo = lastShortLeaveInfo,
                    upcomingScheduledLeaves = upcomingScheduledLeaves,
                    isReadOnly = isReadOnly,
                    effectiveDark = effectiveDark,
                    primaryAccent = primaryAccent,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    innerSurface = innerSurface,
                    innerBorder = innerBorder,
                    dividerColor = dividerColor,
                    currentLang = currentLang,
                    onConfirmScheduledLeave = onConfirmScheduledLeave
                )
            }

            // 5. Complete Actions Section Card
            item {
                PersonnelDetailActionsCard(
                    personnel = personnel,
                    isReadOnly = isReadOnly,
                    effectiveDark = effectiveDark,
                    primaryAccent = primaryAccent,
                    textPrimary = textPrimary,
                    innerSurface = innerSurface,
                    innerBorder = innerBorder,
                    currentLang = currentLang,
                    onConfirmDuty = onConfirmDuty,
                    onEdit = onEdit,
                    onDelete = onDelete,
                    onViewHistory = onViewHistory,
                    onExtendLeave = onExtendLeave,
                    onQuickAddLeave = onQuickAddLeave,
                    onScheduleFutureLeave = onScheduleFutureLeave
                )
            }
        }
        }
    }
}
