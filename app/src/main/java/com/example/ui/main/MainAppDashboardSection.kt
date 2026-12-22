package com.example

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.auth.UserAuthHelper
import com.example.cloud.CloudSyncStatusSnapshot
import com.example.cloud.WorkspaceMember
import com.example.data.DutyReferenceInfo
import com.example.data.LastShortLeaveInfo
import com.example.data.LeaveRecord
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.ui.DashboardStats
import com.example.ui.PersonnelViewModel
import com.example.ui.SortOption
import com.example.ui.components.AppNavPage
import com.example.ui.screens.DashboardDetailPlaceholderCard
import com.example.ui.screens.DashboardListPane
import com.example.ui.screens.PersonnelDetailScreen
import com.example.util.AppLanguage
import com.example.util.AppStrings

@Composable
internal fun MainAppDashboardSection(
    context: Context,
    viewModel: PersonnelViewModel,
    dashboardListState: LazyListState,
    sheetContentPadding: PaddingValues,
    contentMaxWidth: Dp,
    horizontalPadding: Dp,
    topBarClearance: Dp,
    bottomListSpacer: Dp,
    isExpandedListDetail: Boolean,
    isReadOnlyUser: Boolean,
    isUserPersonaLockedState: Boolean,
    isDarkMode: Boolean,
    isDynamicAnimationsEnabled: Boolean,
    currentLang: AppLanguage,
    firebaseUserEmail: String?,
    firebaseUserPhotoUrl: String?,
    signedInUserEmail: String?,
    selectedUserPersonnel: Personnel?,
    adminOwnPersonnel: Personnel?,
    selectedDetailPerson: Personnel?,
    workspaceMembers: List<WorkspaceMember>,
    personnelList: List<Personnel>,
    allPersonnelList: List<Personnel>,
    allLeavesList: List<LeaveRecord>,
    allPermanenceAssignments: List<PermanenceAssignment>,
    dutyReferenceMap: Map<Long, DutyReferenceInfo>,
    lastShortLeaveMap: Map<Long, LastShortLeaveInfo>,
    upcomingScheduledLeavesMap: Map<Long, List<LeaveRecord>>,
    stats: DashboardStats,
    notificationsCount: Int,
    searchQuery: String,
    recentSearches: List<String>,
    selectedRank: String,
    selectedStatus: String,
    currentSort: SortOption,
    dutyThreshold: Int,
    todayMillis: Long,
    resumeRefreshCount: Int,
    cloudSyncState: CloudSyncStatusSnapshot,
    onOpenPersonaPicker: () -> Unit,
    onOpenAccountProfile: () -> Unit,
    onNavigatePage: (AppNavPage) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAddPersonnel: () -> Unit,
    onOpenAddLeave: (Long?, Boolean) -> Unit,
    onOpenScheduledLeaves: () -> Unit,
    onOpenDirectoryCalendar: () -> Unit,
    onOpenFilterDialog: () -> Unit,
    onSelectPersonDetail: (Long?) -> Unit,
    onEditPersonnel: (Personnel) -> Unit,
    onDeletePersonnel: (Personnel) -> Unit,
    onViewHistory: (Personnel) -> Unit,
    onExtendLeave: (Personnel) -> Unit,
    onSwipeDeleted: (Personnel) -> Unit
) {
    val dashboardGreetingName = if (isReadOnlyUser) {
        selectedUserPersonnel?.getLocalizedName(currentLang).orEmpty()
    } else {
        UserAuthHelper.currentSignedInDisplayName()
            ?: AppStrings.get("greeting_admin_label", currentLang)
    }
    val activeSignedInEmail = (firebaseUserEmail ?: signedInUserEmail).orEmpty().trim()
    val signedInDisplayNameRaw = UserAuthHelper.currentSignedInDisplayName().orEmpty().trim()
    val homeUserPersonnel = remember(
        isReadOnlyUser,
        selectedUserPersonnel,
        adminOwnPersonnel,
        workspaceMembers,
        activeSignedInEmail,
        signedInDisplayNameRaw,
        allPersonnelList,
        currentLang
    ) {
        if (isReadOnlyUser) {
            selectedUserPersonnel
        } else {
            adminOwnPersonnel
                ?: workspaceMembers.firstOrNull { member ->
                    activeSignedInEmail.isNotBlank() &&
                        member.email.equals(activeSignedInEmail, ignoreCase = true) &&
                        member.boundPersonnelId > 0L
                }?.let { matchedMember ->
                    allPersonnelList.firstOrNull { it.id == matchedMember.boundPersonnelId && !it.isDeleted }
                }
                ?: if (signedInDisplayNameRaw.isNotBlank()) {
                    allPersonnelList.firstOrNull { p ->
                        !p.isDeleted && (
                            p.fullName.equals(signedInDisplayNameRaw, ignoreCase = true) ||
                                p.fullNameLatin.equals(signedInDisplayNameRaw, ignoreCase = true) ||
                                p.getLocalizedName(currentLang).equals(signedInDisplayNameRaw, ignoreCase = true)
                            )
                    }
                } else {
                    null
                }
        }
    }
    val canChangeHomeLinkedPersonnel = !isReadOnlyUser || !isUserPersonaLockedState

    val dashboardContentPadding = remember(sheetContentPadding, horizontalPadding, topBarClearance) {
        PaddingValues(
            start = horizontalPadding,
            end = horizontalPadding,
            top = (topBarClearance + 2.dp).coerceAtLeast(0.dp),
            bottom = sheetContentPadding.calculateBottomPadding()
        )
    }

    val renderListPane: @Composable (Modifier) -> Unit = { paneModifier ->
        DashboardListPane(
            modifier = paneModifier,
            context = context,
            viewModel = viewModel,
            listState = dashboardListState,
            contentPadding = dashboardContentPadding,
            bottomSpacerHeight = bottomListSpacer,
            personnelList = personnelList,
            allPersonnelList = allPersonnelList,
            allLeavesList = allLeavesList,
            allPermanenceAssignments = allPermanenceAssignments,
            dutyReferenceMap = dutyReferenceMap,
            lastShortLeaveMap = lastShortLeaveMap,
            upcomingScheduledLeavesMap = upcomingScheduledLeavesMap,
            stats = stats,
            notificationsCount = notificationsCount,
            searchQuery = searchQuery,
            recentSearches = recentSearches,
            selectedRank = selectedRank,
            selectedStatus = selectedStatus,
            currentSort = currentSort,
            dutyThreshold = dutyThreshold,
            todayMillis = todayMillis,
            resumeRefreshCount = resumeRefreshCount,
            cloudSyncState = cloudSyncState,
            currentLang = currentLang,
            isDarkMode = isDarkMode,
            isDynamicAnimationsEnabled = isDynamicAnimationsEnabled,
            isReadOnlyUser = isReadOnlyUser,
            greetingUserName = dashboardGreetingName,
            accountPhotoUrl = firebaseUserPhotoUrl,
            resolvedUserPersonnel = homeUserPersonnel,
            canChangeLinkedPersonnel = canChangeHomeLinkedPersonnel,
            onSelectLinkedPersonnel = onOpenPersonaPicker,
            onOpenAccountProfile = onOpenAccountProfile,
            onNavigatePage = onNavigatePage,
            onOpenNotifications = onOpenNotifications,
            onOpenAddPersonnel = onOpenAddPersonnel,
            onOpenAddLeave = { onOpenAddLeave(null, false) },
            onOpenScheduledLeaves = onOpenScheduledLeaves,
            onOpenDirectoryCalendar = onOpenDirectoryCalendar,
            onOpenFilterDialog = onOpenFilterDialog,
            onSelectPersonDetail = { onSelectPersonDetail(it) },
            onSwipeDeleted = onSwipeDeleted
        )
    }

    if (isExpandedListDetail) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = contentMaxWidth),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            renderListPane(Modifier.weight(0.54f))

            Box(
                modifier = Modifier
                    .weight(0.46f)
                    .fillMaxHeight()
                    .padding(
                        top = topBarClearance + 12.dp,
                        bottom = 16.dp,
                        end = horizontalPadding
                    )
                    .testTag("dashboard_detail_pane")
            ) {
                val panePerson = selectedDetailPerson
                if (panePerson != null) {
                    val detailLeavesCount = remember(
                        panePerson.id,
                        panePerson.registrationNumber,
                        allLeavesList
                    ) {
                        Personnel.findLeavesForPersonnel(panePerson, allLeavesList).size
                    }
                    PersonnelDetailScreen(
                        personnel = panePerson,
                        dutyThresholdDays = dutyThreshold,
                        effectiveDaysSinceDuty = dutyReferenceMap[panePerson.id]?.daysSinceReference
                            ?: panePerson.daysSinceDutyReturn,
                        lastShortLeaveInfo = lastShortLeaveMap[panePerson.id],
                        leaveRecordsCount = detailLeavesCount,
                        isDarkMode = isDarkMode,
                        animationsEnabled = isDynamicAnimationsEnabled,
                        currentLang = currentLang,
                        isReadOnly = isReadOnlyUser,
                        onBack = { onSelectPersonDetail(null) },
                        onConfirmDuty = {
                            viewModel.confirmReturnToDuty(panePerson.id)
                            Toast.makeText(
                                context,
                                "${AppStrings.get("confirm_duty_btn", currentLang)}: ${formatRank(panePerson.rank, currentLang)} / ${panePerson.getLocalizedName(currentLang)}",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onEdit = { onEditPersonnel(panePerson) },
                        onDelete = { onDeletePersonnel(panePerson) },
                        onViewHistory = { onViewHistory(panePerson) },
                        onExtendLeave = { onExtendLeave(panePerson) },
                        onQuickAddLeave = {
                            if (!isReadOnlyUser) onOpenAddLeave(panePerson.id, false)
                        },
                        upcomingScheduledLeaves = upcomingScheduledLeavesMap[panePerson.id].orEmpty(),
                        onScheduleFutureLeave = {
                            if (!isReadOnlyUser) onOpenAddLeave(panePerson.id, true)
                        },
                        onConfirmScheduledLeave = { leave ->
                            if (!isReadOnlyUser) {
                                viewModel.confirmScheduledLeaveAndStartOfficialCount(leave)
                                Toast.makeText(
                                    context,
                                    AppStrings.get("scheduled_leave_confirmed_toast", currentLang),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        topClearance = 0.dp,
                        bottomClearance = 16.dp,
                        respectStatusBarInset = false,
                        isSplitPane = true
                    )
                } else {
                    DashboardDetailPlaceholderCard(
                        isDarkMode = isDarkMode,
                        currentLang = currentLang
                    )
                }
            }
        }
    } else {
        renderListPane(Modifier.widthIn(max = contentMaxWidth))
    }
}
