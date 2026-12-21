package com.example

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.DutyReferenceInfo
import com.example.data.LastShortLeaveInfo
import com.example.data.LeaveRecord
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.ui.PersonnelViewModel
import com.example.ui.screens.PersonnelDetailScreen
import com.example.ui.theme.DynamicAuroraBackground
import com.example.util.AppLanguage
import com.example.util.AppStrings

@Composable
internal fun MainAppDetailScreenBranch(
    context: Context,
    viewModel: PersonnelViewModel,
    selectedDetailPerson: Personnel,
    allLeavesList: List<LeaveRecord>,
    dutyReferenceMap: Map<Long, DutyReferenceInfo>,
    lastShortLeaveMap: Map<Long, LastShortLeaveInfo>,
    upcomingScheduledLeavesMap: Map<Long, List<LeaveRecord>>,
    dutyThreshold: Int,
    isDarkMode: Boolean,
    isDynamicAnimationsEnabled: Boolean,
    isFitToScreenEnabled: Boolean,
    isReadOnlyUser: Boolean,
    currentLang: AppLanguage,
    onBack: () -> Unit,
    onEdit: (Personnel) -> Unit,
    onDelete: (Personnel) -> Unit,
    onViewHistory: (Personnel) -> Unit,
    onExtendLeave: (Personnel) -> Unit,
    onOpenAddLeave: (Long, Boolean) -> Unit
) {
    DynamicAuroraBackground(
        isDark = isDarkMode,
        animationsEnabled = isDynamicAnimationsEnabled
    )
    val detailLeavesCount = remember(
        selectedDetailPerson.id,
        selectedDetailPerson.registrationNumber,
        allLeavesList
    ) {
        Personnel.findLeavesForPersonnel(selectedDetailPerson, allLeavesList).size
    }
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        PersonnelDetailScreen(
            personnel = selectedDetailPerson,
            dutyThresholdDays = dutyThreshold,
            effectiveDaysSinceDuty = dutyReferenceMap[selectedDetailPerson.id]?.daysSinceReference
                ?: selectedDetailPerson.daysSinceDutyReturn,
            lastShortLeaveInfo = lastShortLeaveMap[selectedDetailPerson.id],
            leaveRecordsCount = detailLeavesCount,
            isDarkMode = isDarkMode,
            animationsEnabled = isDynamicAnimationsEnabled,
            currentLang = currentLang,
            isReadOnly = isReadOnlyUser,
            onBack = onBack,
            onConfirmDuty = {
                viewModel.confirmReturnToDuty(selectedDetailPerson.id)
                Toast.makeText(
                    context,
                    "${AppStrings.get("confirm_duty_btn", currentLang)}: ${formatRank(selectedDetailPerson.rank, currentLang)} / ${selectedDetailPerson.getLocalizedName(currentLang)}",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onEdit = { onEdit(selectedDetailPerson) },
            onDelete = { onDelete(selectedDetailPerson) },
            onViewHistory = { onViewHistory(selectedDetailPerson) },
            onExtendLeave = { onExtendLeave(selectedDetailPerson) },
            onQuickAddLeave = {
                if (!isReadOnlyUser) onOpenAddLeave(selectedDetailPerson.id, false)
            },
            upcomingScheduledLeaves = upcomingScheduledLeavesMap[selectedDetailPerson.id].orEmpty(),
            onScheduleFutureLeave = {
                if (!isReadOnlyUser) onOpenAddLeave(selectedDetailPerson.id, true)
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
            topClearance = if (isFitToScreenEnabled) 24.dp else 0.dp
        )
    }
}
