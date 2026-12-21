package com.example.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.widget.Toast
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CloudSyncPhase
import com.example.cloud.CloudSyncStatusSnapshot
import com.example.data.DutyReferenceInfo
import com.example.data.LastShortLeaveInfo
import com.example.data.LeaveRecord
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.example.ui.DashboardStats
import com.example.ui.PersonnelViewModel
import com.example.ui.SortOption
import com.example.ui.components.AppNavPage
import com.example.ui.components.DashboardQuickActionRow
import com.example.ui.components.GenericListSkeleton
import com.example.ui.components.GoogleAccountAvatar
import com.example.ui.components.HomeNextPermanenceCard
import com.example.ui.components.StatisticsSection
import com.example.ui.components.resolveUserNextPermanence
import com.example.ui.components.shouldShowCloudShimmer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LiquidGlassDefaults
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.liquidGlass
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val DirectoryLavenderTint = Color(0xFF6F63C8)

@Composable
fun DashboardListPane(
    modifier: Modifier = Modifier,
    context: Context,
    viewModel: PersonnelViewModel,
    listState: LazyListState,
    contentPadding: PaddingValues,
    bottomSpacerHeight: Dp,
    personnelList: List<Personnel>,
    allPersonnelList: List<Personnel>,
    allLeavesList: List<LeaveRecord>,
    allPermanenceAssignments: List<PermanenceAssignment> = emptyList(),
    dutyReferenceMap: Map<Long, DutyReferenceInfo>,
    lastShortLeaveMap: Map<Long, LastShortLeaveInfo>,
    upcomingScheduledLeavesMap: Map<Long, List<LeaveRecord>> = emptyMap(),
    stats: DashboardStats,
    notificationsCount: Int = 0,
    searchQuery: String,
    recentSearches: List<String>,
    selectedRank: String,
    selectedStatus: String,
    currentSort: SortOption,
    dutyThreshold: Int,
    todayMillis: Long,
    resumeRefreshCount: Int,
    cloudSyncState: CloudSyncStatusSnapshot,
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    isDynamicAnimationsEnabled: Boolean,
    isReadOnlyUser: Boolean,
    greetingUserName: String = "",
    accountPhotoUrl: String? = null,
    resolvedUserPersonnel: Personnel? = null,
    canChangeLinkedPersonnel: Boolean = false,
    onSelectLinkedPersonnel: () -> Unit = {},
    onOpenAccountProfile: () -> Unit = {},
    onNavigatePage: (AppNavPage) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAddPersonnel: () -> Unit,
    onOpenAddLeave: () -> Unit = {},
    onOpenScheduledLeaves: () -> Unit = {},
    onOpenDirectoryCalendar: () -> Unit = {},
    onOpenFilterDialog: () -> Unit,
    onSelectPersonDetail: (Long) -> Unit,
    onSwipeDeleted: (Personnel) -> Unit
) {
    val activeThemePreset = LocalThemePreset.current
    val effectiveDark = activeThemePreset?.isDark ?: isDarkMode
    val textPrimary = activeThemePreset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = activeThemePreset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
    val directoryLavender = activeThemePreset?.primary ?: if (effectiveDark) Color(0xFFA5B4FC) else DirectoryLavenderTint
    val lavenderSoftBg = if (effectiveDark) Color(0xFF272B54) else Color(0xFFF0EEFE)

    val customOrderIds by viewModel.permanenceCustomOrderIds.collectAsStateWithLifecycle()
    val nextPermanenceStatus = remember(
        resolvedUserPersonnel,
        allPersonnelList,
        allLeavesList,
        allPermanenceAssignments,
        customOrderIds,
        todayMillis
    ) {
        resolveUserNextPermanence(
            targetPersonnel = resolvedUserPersonnel,
            allPersonnel = allPersonnelList,
            allLeaves = allLeavesList,
            allPermanenceAssignments = allPermanenceAssignments,
            customOrderIds = customOrderIds,
            todayMillis = todayMillis
        )
    }

    val scheduledLeavesCount = remember(upcomingScheduledLeavesMap) {
        upcomingScheduledLeavesMap.values.sumOf { it.size }
    }

    var liveClockMillis by remember(todayMillis, resumeRefreshCount) {
        mutableLongStateOf(System.currentTimeMillis())
    }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                liveClockMillis = System.currentTimeMillis()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        runCatching { context.registerReceiver(receiver, filter) }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    val effectiveHeaderTimeMillis = remember(todayMillis, liveClockMillis) {
        if (Personnel.toStartOfDay(todayMillis) != Personnel.toStartOfDay(System.currentTimeMillis())) {
            todayMillis
        } else {
            liveClockMillis
        }
    }
    val greetingHour = remember(effectiveHeaderTimeMillis) {
        Calendar.getInstance().apply { timeInMillis = effectiveHeaderTimeMillis }.get(Calendar.HOUR_OF_DAY)
    }
    val greetingKey = when {
        greetingHour in 5..11 -> "greeting_morning"
        greetingHour in 12..17 -> "greeting_afternoon"
        else -> "greeting_evening"
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_lazy_column"),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Greeting & Account Profile Card styled strictly with Personnel Directory white + lavender palette
        item {
            val cleanUser = greetingUserName.trim().ifEmpty {
                AppStrings.get(
                    if (isReadOnlyUser) "role_user_badge" else "greeting_admin_label",
                    currentLang
                )
            }
            val dateLocale = remember(currentLang) {
                when (currentLang) {
                    AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
                    AppLanguage.FRENCH -> Locale.FRENCH
                    AppLanguage.TAMAZIGHT -> Locale.FRENCH
                    AppLanguage.ENGLISH -> Locale.ENGLISH
                }
            }
            val formattedToday = remember(dateLocale, effectiveHeaderTimeMillis) {
                SimpleDateFormat("EEE, d MMM", dateLocale).format(Date(effectiveHeaderTimeMillis))
            }
            val hasCloudBadge = cloudSyncState.phase != CloudSyncPhase.LOCAL_ONLY_GUEST

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(lavenderSoftBg)
                        .clickable(onClick = onOpenAccountProfile)
                        .testTag("home_account_avatar_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    GoogleAccountAvatar(
                        photoUrl = accountPhotoUrl,
                        contentDescription = AppStrings.get("account_profile_title", currentLang),
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(16.dp),
                        fallbackIconSize = 34.dp,
                        backgroundColor = directoryLavender
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = AppStrings.get("greeting_hi_there", currentLang),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("dashboard_greeting_text")
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = cleanUser,
                            fontSize = 18.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .testTag("dashboard_user_name_text")
                        )

                        if (hasCloudBadge) {
                            val syncTint = when (cloudSyncState.phase) {
                                CloudSyncPhase.SYNCED -> EmeraldSuccess
                                CloudSyncPhase.SYNCING -> directoryLavender
                                CloudSyncPhase.OFFLINE_PENDING -> AmberWarning
                                CloudSyncPhase.ERROR -> RedDanger
                                CloudSyncPhase.IDLE,
                                CloudSyncPhase.LOCAL_ONLY_GUEST -> textSecondary
                            }
                            val syncIcon = when (cloudSyncState.phase) {
                                CloudSyncPhase.SYNCED -> Icons.Default.CloudDone
                                CloudSyncPhase.SYNCING -> Icons.Default.CloudSync
                                CloudSyncPhase.OFFLINE_PENDING,
                                CloudSyncPhase.ERROR,
                                CloudSyncPhase.IDLE,
                                CloudSyncPhase.LOCAL_ONLY_GUEST -> Icons.Default.CloudOff
                            }
                            Surface(
                                onClick = {
                                    viewModel.triggerManualCloudSync()
                                    Toast.makeText(
                                        context,
                                        AppStrings.get("cloud_sync_syncing", currentLang),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                shape = CircleShape,
                                color = syncTint.copy(alpha = if (effectiveDark) 0.18f else 0.12f),
                                border = BorderStroke(1.dp, syncTint.copy(alpha = 0.35f)),
                                modifier = Modifier.testTag("dashboard_cloud_sync_pill")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = syncIcon,
                                        contentDescription = AppStrings.get("cloud_sync_title", currentLang),
                                        tint = syncTint,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "${AppStrings.get(greetingKey, currentLang)}! • $formattedToday",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = textSecondary.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 2. Cloud sync shimmer state when no personnel data is available yet
        if (shouldShowCloudShimmer(isDataEmpty = stats.total == 0, cloudSyncState = cloudSyncState)) {
            item {
                GenericListSkeleton(
                    count = 2,
                    isDark = effectiveDark,
                    showStatusBanner = true,
                    cloudSyncState = cloudSyncState,
                    currentLang = currentLang,
                    animationsEnabled = isDynamicAnimationsEnabled,
                    onRetry = { viewModel.triggerManualCloudSync() },
                    testTag = "dashboard_shimmer_skeleton"
                )
            }
        }

        // 2b. Next Permanence Duty Card for the active user (directly above Quick Actions)
        item {
            HomeNextPermanenceCard(
                status = nextPermanenceStatus,
                currentLang = currentLang,
                isDarkMode = isDarkMode,
                canChangeLinkedPersonnel = canChangeLinkedPersonnel,
                onOpenPermanence = { onNavigatePage(AppNavPage.PERMANENCE) },
                onSelectLinkedPersonnel = onSelectLinkedPersonnel
            )
        }

        // 3. Quick Actions Row (Admin vs View-Only User, unified with Personnel Directory white + lavender cards)
        item {
            DashboardQuickActionRow(
                urgentCount = stats.returningToday + stats.overdue,
                scheduledLeavesCount = scheduledLeavesCount,
                currentLang = currentLang,
                isDarkMode = isDarkMode,
                isReadOnly = isReadOnlyUser,
                onAddPersonnel = onOpenAddPersonnel,
                onOpenUrgentAlerts = onOpenNotifications,
                onAddLeave = onOpenAddLeave,
                onOpenScheduledLeaves = onOpenScheduledLeaves,
                onOpenDatabase = { onNavigatePage(AppNavPage.DATABASE) },
                onOpenCalendar = onOpenDirectoryCalendar
            )
        }

        // 4. Overview Tabs & Interactive Carousel (harmonized with Personnel Directory palette)
        item {
            StatisticsSection(
                stats = stats,
                currentLang = currentLang,
                selectedStatus = selectedStatus,
                onSelectStatus = {
                    viewModel.selectedStatus.value = it
                    onNavigatePage(AppNavPage.RECORDS)
                },
                onOpenEligible = { onNavigatePage(AppNavPage.ELIGIBLE) },
                onOpenAnalytics = { onNavigatePage(AppNavPage.ANALYTICS) },
                onOpenFilterDialog = onOpenFilterDialog,
                onOpenPermanence = { onNavigatePage(AppNavPage.PERMANENCE) },
                isDarkMode = isDarkMode,
                animationsEnabled = isDynamicAnimationsEnabled
            )
        }

        item {
            Spacer(modifier = Modifier.height(bottomSpacerHeight))
        }
    }
}

@Composable
fun DashboardDetailPlaceholderCard(
    isDarkMode: Boolean,
    currentLang: AppLanguage,
    modifier: Modifier = Modifier
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val accent = preset?.primary ?: if (effectiveDark) CyanGlow else DirectoryLavenderTint
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary

    Box(
        modifier = modifier
            .fillMaxSize()
            .liquidGlass(
                shape = LiquidGlassDefaults.CardShape,
                elevation = 5.dp,
                isDark = effectiveDark
            )
            .padding(28.dp)
            .testTag("dashboard_detail_placeholder"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(accent.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PersonSearch,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(32.dp)
                )
            }
            Text(
                text = AppStrings.get("select_person_detail_hint", currentLang),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = AppStrings.get("personnel_overview_title", currentLang),
                style = MaterialTheme.typography.bodySmall,
                color = textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
