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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.ui.components.LiquidGlassActionButton
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LiquidGlassDefaults
import com.example.ui.theme.LocalAnimationsEnabled
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.RedDanger
import com.example.ui.theme.SkyLeaveBlue
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlass
import com.example.ui.theme.liquidGlassPanel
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

    data class DetailStatusVisual(
        val color: Color,
        val bgTint: Color,
        val icon: ImageVector,
        val badgeKey: String
    )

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
            color = AmberWarning,
            bgTint = if (effectiveDark) Color(0x29D97706) else Color(0xFFFEF3C7),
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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(
                            shape = LiquidGlassDefaults.CardShape,
                            elevation = 4.dp,
                            isDark = effectiveDark,
                            cornerRadius = 22.dp
                        )
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                        SectionHeaderRow(
                            icon = Icons.Default.EventAvailable,
                            title = AppStrings.get("personnel_leave_section_title", currentLang),
                            accent = visual.color,
                            textPrimary = textPrimary
                        )
                        HorizontalDivider(thickness = 1.dp, color = dividerColor)

                        if (personnel.startDateMillis > 0L && personnel.returnDateMillis > 0L) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(primaryAccent.copy(alpha = if (effectiveDark) 0.16f else 0.10f))
                                ) {
                                    Text(
                                        text = localizedLeaveType,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = primaryAccent,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }

                                Text(
                                    text = "${AppStrings.get("leave_duration", currentLang)} ${personnel.totalLeaveDays} ${AppStrings.get("days", currentLang)}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = innerSurface,
                                    border = BorderStroke(1.dp, innerBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CalendarMonth,
                                            contentDescription = null,
                                            tint = primaryAccent,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = AppStrings.get("benefit_date", currentLang),
                                                fontSize = 10.sp,
                                                color = textSecondary,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = personnel.formattedStartDate,
                                                fontSize = 11.5.sp,
                                                color = textPrimary,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (personnel.isOverdue) {
                                        RedDanger.copy(alpha = if (effectiveDark) 0.16f else 0.08f)
                                    } else {
                                        innerSurface
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (personnel.isOverdue) RedDanger.copy(alpha = 0.45f) else innerBorder
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                                    ) {
                                        Text(
                                            text = AppStrings.get("return_date", currentLang),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (personnel.isOverdue) RedDanger.copy(alpha = 0.85f) else textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = personnel.formattedReturnDate,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (personnel.isOverdue) RedDanger else textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = AppStrings.get("no_leave_recorded_short", currentLang),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textSecondary
                            )
                        }

                        if (!personnel.isReturnedToDuty) {
                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50.dp)),
                                color = visual.color,
                                trackColor = if (effectiveDark) Color(0xFF283548) else Color(0xFFE2E8F0)
                            )

                            Text(
                                text = personnel.getCountdownText(currentLang),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = visual.color
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${AppStrings.get("days_served", currentLang)}: $effectiveDaysSinceDuty ${AppStrings.get("days", currentLang)}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldSuccess
                                )
                                if (isEligible) {
                                    Text(
                                        text = AppStrings.get("status_eligible", currentLang),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AmberWarning
                                    )
                                }
                            }
                        }

                        if (lastShortLeaveInfo != null) {
                            val shortAccent = when {
                                lastShortLeaveInfo.isCurrentlyOnShortLeave -> if (effectiveDark) CyanGlow else SkyLeaveBlue
                                lastShortLeaveInfo.isReturningToday -> AmberWarning
                                else -> primaryAccent
                            }
                            val shortCounterDisplay = if (lastShortLeaveInfo.daysCounter < 0L) {
                                "\u200E${lastShortLeaveInfo.daysCounter}\u200E"
                            } else {
                                "${lastShortLeaveInfo.daysCounter}"
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = innerSurface,
                                border = BorderStroke(
                                    1.dp,
                                    shortAccent.copy(alpha = if (effectiveDark) 0.35f else 0.25f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("personnel_short_leave_detail_${personnel.id}")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = AppStrings.get("last_short_leave_counter", currentLang),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = shortAccent
                                        )
                                        Text(
                                            text = shortCounterDisplay,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = shortAccent
                                        )
                                    }
                                    Text(
                                        text = lastShortLeaveInfo.getCounterStatusText(currentLang),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = textPrimary
                                    )
                                    Text(
                                        text = "${lastShortLeaveInfo.record.formattedStartDate} → ${lastShortLeaveInfo.record.formattedReturnDate}",
                                        fontSize = 10.5.sp,
                                        color = textSecondary
                                    )
                                }
                            }
                        }

                        if (upcomingScheduledLeaves.isNotEmpty()) {
                            val todayStart = remember { Personnel.toStartOfDay(System.currentTimeMillis()) }
                            val upcomingAccent = PurpleAccent
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = upcomingAccent.copy(alpha = if (effectiveDark) 0.14f else 0.07f),
                                border = BorderStroke(
                                    1.dp,
                                    upcomingAccent.copy(alpha = if (effectiveDark) 0.42f else 0.28f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("personnel_upcoming_leaves_card_${personnel.id}")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Schedule,
                                                contentDescription = null,
                                                tint = upcomingAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = AppStrings.get("upcoming_scheduled_leaves_title", currentLang),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = upcomingAccent
                                            )
                                        }
                                        Surface(
                                            shape = CircleShape,
                                            color = upcomingAccent.copy(alpha = if (effectiveDark) 0.28f else 0.14f)
                                        ) {
                                            Text(
                                                text = "${upcomingScheduledLeaves.size}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = upcomingAccent,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    upcomingScheduledLeaves.forEach { rec ->
                                        val daysUntil = Personnel.signedDaysBetween(
                                            todayStart,
                                            Personnel.toStartOfDay(rec.startDateMillis)
                                        ).coerceAtLeast(1L)
                                        val dur = Personnel.inclusiveLeaveDays(rec.startDateMillis, rec.returnDateMillis)
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                                ) {
                                                    Text(
                                                        text = "${formatLeaveType(rec.leaveType, currentLang)} • $dur ${AppStrings.get("days", currentLang)}",
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = textPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "\u200E${rec.formattedStartDate} → ${rec.formattedReturnDate}\u200E",
                                                        fontSize = 10.5.sp,
                                                        color = textSecondary
                                                    )
                                                }
                                                Text(
                                                    text = "${AppStrings.get("future_leave_starts_in_days", currentLang)} $daysUntil ${AppStrings.get("days", currentLang)}",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = upcomingAccent
                                                )
                                            }
                                            if (!isReadOnly && onConfirmScheduledLeave != null) {
                                                Surface(
                                                    onClick = { onConfirmScheduledLeave(rec) },
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = EmeraldSuccess.copy(alpha = if (effectiveDark) 0.18f else 0.11f),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .defaultMinSize(minHeight = 48.dp)
                                                        .testTag("personnel_upcoming_confirm_${rec.id}")
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                                        horizontalArrangement = Arrangement.Center,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.CheckCircle,
                                                            contentDescription = null,
                                                            tint = EmeraldSuccess,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            text = AppStrings.get("confirm_scheduled_leave_start_btn", currentLang),
                                                            fontSize = 11.5.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = EmeraldSuccess,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (!isReadOnly && personnel.notes.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = innerSurface,
                                border = BorderStroke(1.dp, innerBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = AppStrings.get("notes_label", currentLang).removeSuffix(":").trim(),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textSecondary
                                    )
                                    Text(
                                        text = personnel.notes,
                                        fontSize = 12.5.sp,
                                        color = textPrimary,
                                        lineHeight = 18.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Complete Actions Section Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(
                            shape = LiquidGlassDefaults.CardShape,
                            elevation = 4.dp,
                            isDark = effectiveDark,
                            cornerRadius = 22.dp
                        )
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = AppStrings.get("personnel_actions_section_title", currentLang),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary
                        )

                        if (!isReadOnly) {
                            if (!personnel.isReturnedToDuty) {
                                val extendCallback = onExtendLeave
                                val canExtendActiveLeave = extendCallback != null &&
                                    personnel.startDateMillis > 0L &&
                                    personnel.returnDateMillis > 0L
                                if (canExtendActiveLeave) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        LiquidGlassActionButton(
                                            text = AppStrings.get("confirm_duty_btn", currentLang),
                                            icon = Icons.Default.Check,
                                            onClick = onConfirmDuty,
                                            isDark = effectiveDark,
                                            primaryAccent = EmeraldSuccess,
                                            isPrimary = true,
                                            modifier = Modifier
                                                .weight(1.1f)
                                                .testTag("personnel_quick_action_${personnel.id}")
                                        )
                                        Surface(
                                            onClick = extendCallback,
                                            shape = RoundedCornerShape(14.dp),
                                            color = primaryAccent.copy(alpha = if (effectiveDark) 0.16f else 0.10f),
                                            border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.38f)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("personnel_extend_btn_${personnel.id}")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 12.dp),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.MoreTime,
                                                    contentDescription = AppStrings.get("extend_leave_btn", currentLang),
                                                    tint = primaryAccent,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                                Spacer(modifier = Modifier.width(5.dp))
                                                Text(
                                                    text = AppStrings.get("extend_leave_btn", currentLang),
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = primaryAccent,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    LiquidGlassActionButton(
                                        text = AppStrings.get("confirm_duty_btn", currentLang),
                                        icon = Icons.Default.Check,
                                        onClick = onConfirmDuty,
                                        isDark = effectiveDark,
                                        primaryAccent = EmeraldSuccess,
                                        isPrimary = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("personnel_quick_action_${personnel.id}")
                                    )
                                }
                            } else {
                                LiquidGlassActionButton(
                                    text = AppStrings.get("add_leave_vacation_btn", currentLang),
                                    icon = Icons.Default.Add,
                                    onClick = { (onQuickAddLeave ?: onEdit).invoke() },
                                    isDark = effectiveDark,
                                    primaryAccent = primaryAccent,
                                    isPrimary = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("personnel_quick_action_${personnel.id}")
                                )
                            }

                            if (onScheduleFutureLeave != null) {
                                Surface(
                                    onClick = onScheduleFutureLeave,
                                    shape = RoundedCornerShape(14.dp),
                                    color = PurpleAccent.copy(alpha = if (effectiveDark) 0.18f else 0.10f),
                                    border = BorderStroke(1.dp, PurpleAccent.copy(alpha = 0.42f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("personnel_schedule_future_btn_${personnel.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Schedule,
                                            contentDescription = AppStrings.get("schedule_future_leave_btn", currentLang),
                                            tint = PurpleAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = AppStrings.get("schedule_future_leave_btn", currentLang),
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = PurpleAccent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = onViewHistory,
                                shape = RoundedCornerShape(13.dp),
                                color = innerSurface,
                                border = BorderStroke(1.dp, innerBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("personnel_history_btn_${personnel.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = AppStrings.get("history_btn", currentLang),
                                        tint = textPrimary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = AppStrings.get("history_btn", currentLang),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (!isReadOnly) {
                                Surface(
                                    onClick = onEdit,
                                    shape = RoundedCornerShape(13.dp),
                                    color = primaryAccent.copy(alpha = if (effectiveDark) 0.16f else 0.10f),
                                    border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("personnel_detail_edit_btn_${personnel.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = AppStrings.get("edit", currentLang),
                                            tint = primaryAccent,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = AppStrings.get("edit", currentLang),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = primaryAccent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Surface(
                                    onClick = onDelete,
                                    shape = RoundedCornerShape(13.dp),
                                    color = RedDanger.copy(alpha = if (effectiveDark) 0.16f else 0.08f),
                                    border = BorderStroke(1.dp, RedDanger.copy(alpha = 0.32f)),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("personnel_detail_delete_btn_${personnel.id}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = AppStrings.get("delete", currentLang),
                                            tint = RedDanger,
                                            modifier = Modifier.size(19.dp)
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

@Composable
private fun SectionHeaderRow(
    icon: ImageVector,
    title: String,
    accent: Color,
    textPrimary: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = textPrimary
        )
    }
}

@Composable
private fun DetailPillChip(
    icon: ImageVector,
    text: String,
    tint: Color,
    bg: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    iconTint: Color = tint
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = bg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = text,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DetailInfoRow(
    label: String,
    value: String,
    textPrimary: Color,
    textSecondary: Color,
    bg: Color,
    borderColor: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = textSecondary,
                modifier = Modifier.padding(end = 10.dp)
            )
            Text(
                text = value,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProfilePastelStatCard(
    icon: ImageVector,
    glowColor: Color,
    value: String,
    label: String,
    effectiveDark: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .liquidGlass(
                shape = cardShape,
                elevation = 4.dp,
                isDark = effectiveDark,
                cornerRadius = 22.dp
            )
            .padding(horizontal = 12.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                glowColor.copy(alpha = if (effectiveDark) 0.34f else 0.22f),
                                glowColor.copy(alpha = if (effectiveDark) 0.12f else 0.06f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = glowColor,
                    modifier = Modifier.size(21.dp)
                )
            }

            Box(
                modifier = Modifier
                    .width(22.dp)
                    .height(2.5.dp)
                    .clip(CircleShape)
                    .background(glowColor.copy(alpha = 0.25f))
            )

            Text(
                text = value,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            Text(
                text = label,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
                color = textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

