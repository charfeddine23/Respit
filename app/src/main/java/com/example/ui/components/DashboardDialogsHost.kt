package com.example.ui.components

import android.content.Context
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.example.data.LeaveRecord
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.data.isShortLeaveType
import com.example.ui.DashboardStats
import com.example.ui.PersonnelViewModel
import com.example.ui.SortOption
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.RedDanger
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.AppUpdateState

@Composable
fun DashboardDialogsHost(
    context: Context,
    viewModel: PersonnelViewModel,
    isReadOnlyUser: Boolean,
    isDarkMode: Boolean,
    isDynamicAnimationsEnabled: Boolean,
    isNoScreenshotEnabled: Boolean,
    effectiveNoScreenshot: Boolean,
    currentLang: AppLanguage,
    allPersonnelList: List<Personnel>,
    allLeavesList: List<LeaveRecord>,
    trashedPersonnel: List<Personnel>,
    uniqueRanks: List<String>,
    stats: DashboardStats,
    currentSort: SortOption,
    selectedStatus: String,
    selectedRank: String,
    appUpdateState: AppUpdateState,
    showUpdateDialog: Boolean,
    cloudSelectionPersonnel: List<Personnel>,
    isCloudSelectionLoading: Boolean,
    cloudSelectionError: String?,
    selectedUserPersonnelIdState: Long,
    showAddEditDialog: Boolean,
    personnelToEdit: Personnel?,
    onDismissAddEditDialog: () -> Unit,
    showAddLeaveDialog: Boolean,
    quickLeavePersonnelId: Long?,
    onDismissAddLeaveDialog: () -> Unit,
    onOpenAddPersonnelFromLeave: () -> Unit,
    onRequestExtendFromLeave: (Personnel) -> Unit,
    personnelForHistory: Personnel?,
    onDismissHistory: () -> Unit,
    onOpenExtendRecordFromHistory: (Pair<Personnel, LeaveRecord>) -> Unit,
    personnelToExtend: Personnel?,
    onDismissExtendPersonnel: () -> Unit,
    historyRecordToExtend: Pair<Personnel, LeaveRecord>?,
    onDismissExtendHistoryRecord: () -> Unit,
    personnelToDelete: Personnel?,
    onDismissDeletePersonnel: () -> Unit,
    showFilterSortDialog: Boolean,
    onDismissFilterSortDialog: () -> Unit,
    showDeveloperDialog: Boolean,
    onDismissDeveloperDialog: () -> Unit,
    showExportDialog: Boolean,
    onDismissExportDialog: () -> Unit,
    showResetConfirmDialog: Boolean,
    onDismissResetConfirmDialog: () -> Unit,
    showTrashBinDialog: Boolean,
    onDismissTrashBinDialog: () -> Unit,
    showUserPersonaPickerDialog: Boolean,
    onDismissUserPersonaPickerDialog: () -> Unit,
    allPermanenceAssignments: List<PermanenceAssignment> = emptyList(),
    addLeaveInitialFutureMode: Boolean = false,
    showScheduledLeavesDialog: Boolean = false,
    upcomingScheduledLeavesMap: Map<Long, List<LeaveRecord>> = emptyMap(),
    onDismissScheduledLeavesDialog: () -> Unit = {},
    onSelectPersonFromScheduledLeaves: (Long) -> Unit = {},
    onOpenScheduleFutureLeaveFromList: () -> Unit = {},
    showDirectoryCalendarDialog: Boolean = false,
    initialCalendarPersonnel: Personnel? = null,
    dutyThresholdDays: Int = 45,
    todayMillis: Long = System.currentTimeMillis(),
    onDismissDirectoryCalendarDialog: () -> Unit = {},
    onSignOutUser: (() -> Unit)? = null
) {
    if (!isReadOnlyUser && showAddEditDialog) {
        AddEditPersonnelDialog(
            personnelToEdit = personnelToEdit,
            onDismiss = onDismissAddEditDialog,
            onSave = { id, fullName, fullNameLatin, rank, regNumber, startMillis, returnMillis, isDuty, leaveType, wilaya, notes ->
                viewModel.savePersonnel(
                    id = id,
                    fullName = fullName,
                    fullNameLatin = fullNameLatin,
                    rank = rank,
                    registrationNumber = regNumber,
                    startDateMillis = startMillis,
                    returnDateMillis = returnMillis,
                    isReturnedToDuty = isDuty,
                    leaveType = leaveType,
                    wilaya = wilaya,
                    notes = notes
                )
                onDismissAddEditDialog()
                Toast.makeText(
                    context,
                    AppStrings.get("personnel_saved_success", currentLang),
                    Toast.LENGTH_SHORT
                ).show()
            },
            isDarkMode = isDarkMode,
            currentLang = currentLang,
            animationsEnabled = isDynamicAnimationsEnabled,
            isNoScreenshotEnabled = isNoScreenshotEnabled
        )
    }

    if (!isReadOnlyUser && showAddLeaveDialog) {
        AddNewLeaveDialog(
            personnelList = allPersonnelList,
            initialPersonnelId = quickLeavePersonnelId,
            onDismiss = onDismissAddLeaveDialog,
            onOpenAddPersonnel = onOpenAddPersonnelFromLeave,
            onExtendCurrentLeave = onRequestExtendFromLeave,
            onConfirm = { personnelId, leaveType, startMillis, returnMillis ->
                val isFuture = Personnel.toStartOfDay(startMillis) > Personnel.toStartOfDay(System.currentTimeMillis())
                viewModel.grantNewLeaveWithType(
                    personnelId = personnelId,
                    leaveType = leaveType,
                    startDateMillis = startMillis,
                    returnDateMillis = returnMillis
                )
                onDismissAddLeaveDialog()
                Toast.makeText(
                    context,
                    AppStrings.get(
                        when {
                            isFuture -> "leave_scheduled_success"
                            isShortLeaveType(leaveType) -> "short_leave_recorded_success"
                            else -> "leave_added_success"
                        },
                        currentLang
                    ),
                    Toast.LENGTH_SHORT
                ).show()
            },
            isDarkMode = isDarkMode,
            currentLang = currentLang,
            animationsEnabled = isDynamicAnimationsEnabled,
            isNoScreenshotEnabled = isNoScreenshotEnabled,
            permanenceAssignments = allPermanenceAssignments,
            initialFutureMode = addLeaveInitialFutureMode
        )
    }

    if (showScheduledLeavesDialog) {
        ScheduledLeavesDialog(
            allPersonnel = allPersonnelList,
            upcomingScheduledLeavesMap = upcomingScheduledLeavesMap,
            permanenceAssignments = allPermanenceAssignments,
            currentLang = currentLang,
            isDarkMode = isDarkMode,
            isReadOnly = isReadOnlyUser,
            isNoScreenshotEnabled = effectiveNoScreenshot,
            onSelectPerson = { personId ->
                onDismissScheduledLeavesDialog()
                onSelectPersonFromScheduledLeaves(personId)
            },
            onScheduleNewFutureLeave = {
                if (!isReadOnlyUser) {
                    onDismissScheduledLeavesDialog()
                    onOpenScheduleFutureLeaveFromList()
                }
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
            onDeleteScheduledLeave = { leave ->
                if (!isReadOnlyUser) {
                    viewModel.deleteLeaveRecord(leave)
                    Toast.makeText(
                        context,
                        AppStrings.get("scheduled_leaves_delete_confirm", currentLang),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onDismiss = onDismissScheduledLeavesDialog
        )
    }

    personnelForHistory?.let { targetPerson ->
        val liveTargetPerson = allPersonnelList.firstOrNull { it.id == targetPerson.id } ?: targetPerson
        PersonnelLeaveHistoryDialog(
            personnel = liveTargetPerson,
            allLeaves = allLeavesList,
            onDismiss = onDismissHistory,
            isDarkMode = isDarkMode,
            currentLang = currentLang,
            animationsEnabled = isDynamicAnimationsEnabled,
            isNoScreenshotEnabled = effectiveNoScreenshot,
            isReadOnly = isReadOnlyUser,
            onExtendRecord = if (isReadOnlyUser) {
                null
            } else {
                { record ->
                    onOpenExtendRecordFromHistory(liveTargetPerson to record)
                }
            },
            onConfirmScheduledLeave = if (isReadOnlyUser) {
                null
            } else {
                { record ->
                    viewModel.confirmScheduledLeaveAndStartOfficialCount(record)
                    Toast.makeText(
                        context,
                        AppStrings.get("scheduled_leave_confirmed_toast", currentLang),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onDeleteRecord = if (isReadOnlyUser) {
                null
            } else {
                { record ->
                    viewModel.deleteLeaveRecord(record)
                    Toast.makeText(
                        context,
                        AppStrings.get("leave_delete_success", currentLang),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    if (!isReadOnlyUser) {
        personnelToExtend?.let { targetPerson ->
            ExtendLeaveDialog(
                personnel = targetPerson,
                onDismiss = onDismissExtendPersonnel,
                onConfirmExtend = { newReturnMillis, _, reasonNote ->
                    viewModel.extendPersonnelLeave(
                        personnelId = targetPerson.id,
                        newReturnDateMillis = newReturnMillis,
                        reasonNote = reasonNote
                    )
                    onDismissExtendPersonnel()
                    Toast.makeText(
                        context,
                        AppStrings.get("extend_leave_success", currentLang),
                        Toast.LENGTH_SHORT
                    ).show()
                },
                isDarkMode = isDarkMode,
                currentLang = currentLang,
                animationsEnabled = isDynamicAnimationsEnabled,
                isNoScreenshotEnabled = isNoScreenshotEnabled
            )
        }
    }

    if (!isReadOnlyUser) {
        historyRecordToExtend?.let { (targetPerson, targetRecord) ->
            ExtendLeaveDialog(
                personnel = targetPerson,
                targetRecord = targetRecord,
                onDismiss = onDismissExtendHistoryRecord,
                onConfirmExtend = { newReturnMillis, _, reasonNote ->
                    viewModel.extendLeaveRecord(
                        record = targetRecord,
                        newReturnDateMillis = newReturnMillis,
                        reasonNote = reasonNote
                    )
                    onDismissExtendHistoryRecord()
                    Toast.makeText(
                        context,
                        AppStrings.get("extend_leave_success", currentLang),
                        Toast.LENGTH_SHORT
                    ).show()
                },
                isDarkMode = isDarkMode,
                currentLang = currentLang,
                animationsEnabled = isDynamicAnimationsEnabled,
                isNoScreenshotEnabled = isNoScreenshotEnabled
            )
        }
    }

    if (!isReadOnlyUser) {
        personnelToDelete?.let { target ->
            val qMark = if (currentLang == AppLanguage.ARABIC) "؟" else "?"
            LiquidGlassConfirmDialog(
                title = AppStrings.get("confirm_delete_title", currentLang),
                message = "${AppStrings.get("confirm_delete_message", currentLang)} ${formatRank(target.rank, currentLang)} / ${target.getLocalizedName(currentLang)} (${target.registrationNumber})$qMark",
                confirmText = AppStrings.get("delete", currentLang),
                cancelText = AppStrings.get("cancel", currentLang),
                icon = Icons.Default.DeleteForever,
                accentColor = RedDanger,
                secondaryColor = CoralRedAccent,
                isDarkMode = isDarkMode,
                currentLang = currentLang,
                animationsEnabled = isDynamicAnimationsEnabled,
                isNoScreenshotEnabled = isNoScreenshotEnabled,
                dialogTestTag = "delete_personnel_confirm_dialog",
                confirmTestTag = "delete_personnel_confirm_button",
                cancelTestTag = "delete_personnel_cancel_button",
                onConfirm = {
                    viewModel.deletePersonnel(target)
                    onDismissDeletePersonnel()
                    Toast.makeText(context, AppStrings.get("delete_success", currentLang), Toast.LENGTH_SHORT).show()
                },
                onDismiss = onDismissDeletePersonnel
            )
        }
    }

    if (showFilterSortDialog) {
        FilterSortDialog(
            selectedSort = currentSort,
            onSelectSort = { viewModel.sortOption.value = it },
            selectedStatus = selectedStatus,
            onSelectStatus = { viewModel.selectedStatus.value = it },
            selectedRank = selectedRank,
            onSelectRank = { viewModel.selectedRank.value = it },
            uniqueRanks = uniqueRanks,
            stats = stats,
            onResetFilters = {
                viewModel.selectedStatus.value = "ALL"
                viewModel.selectedRank.value = "ALL"
                viewModel.sortOption.value = SortOption.RETURN_SOON
            },
            onDismiss = onDismissFilterSortDialog,
            isDarkMode = isDarkMode,
            animationsEnabled = isDynamicAnimationsEnabled,
            isNoScreenshotEnabled = effectiveNoScreenshot,
            currentLang = currentLang
        )
    }

    if (showDeveloperDialog) {
        DeveloperInfoDialog(
            currentLang = currentLang,
            onDismiss = onDismissDeveloperDialog,
            isDarkMode = isDarkMode,
            animationsEnabled = isDynamicAnimationsEnabled,
            isNoScreenshotEnabled = effectiveNoScreenshot
        )
    }

    if (!isReadOnlyUser && showExportDialog) {
        ExportDialog(
            csvContent = viewModel.generateCsvContent(),
            jsonContent = viewModel.generateJsonContent(),
            onExportPdf = {
                viewModel.exportPdf(context)
            },
            onImportJsonAsync = { jsonStr, replaceAll, onComplete ->
                viewModel.importPersonnelFromJson(jsonStr, replaceAll, onComplete)
            },
            onDismiss = onDismissExportDialog,
            currentLang = currentLang,
            isDarkMode = isDarkMode,
            animationsEnabled = isDynamicAnimationsEnabled,
            isNoScreenshotEnabled = isNoScreenshotEnabled
        )
    }

    if (!isReadOnlyUser && showResetConfirmDialog) {
        LiquidGlassConfirmDialog(
            title = AppStrings.get("reset_sample_dialog_title", currentLang),
            message = AppStrings.get("reset_sample_dialog_desc", currentLang),
            confirmText = AppStrings.get("drawer_reset_title", currentLang),
            cancelText = AppStrings.get("cancel", currentLang),
            icon = Icons.Default.Refresh,
            accentColor = AmberWarning,
            secondaryColor = CoralRedAccent,
            isDarkMode = isDarkMode,
            currentLang = currentLang,
            animationsEnabled = isDynamicAnimationsEnabled,
            isNoScreenshotEnabled = isNoScreenshotEnabled,
            dialogTestTag = "reset_sample_confirm_dialog",
            confirmTestTag = "reset_sample_confirm_button",
            cancelTestTag = "reset_sample_cancel_button",
            onConfirm = {
                viewModel.resetToSampleData()
                onDismissResetConfirmDialog()
                Toast.makeText(context, AppStrings.get("reset_sample_success", currentLang), Toast.LENGTH_SHORT).show()
            },
            onDismiss = onDismissResetConfirmDialog
        )
    }

    if (showUpdateDialog) {
        InAppUpdateDialog(
            updateState = appUpdateState,
            isDarkMode = isDarkMode,
            animationsEnabled = isDynamicAnimationsEnabled,
            currentLang = currentLang,
            onStartDownload = { viewModel.startAppUpdateDownload() },
            onCancelDownload = { viewModel.cancelAppUpdateDownload() },
            onInstallApk = { viewModel.installDownloadedApk() },
            onRetryCheck = { viewModel.checkForAppUpdate(manual = true) },
            onDismiss = { viewModel.dismissUpdateDialog() },
            isNoScreenshotEnabled = isNoScreenshotEnabled
        )
    }

    if (!isReadOnlyUser && showTrashBinDialog) {
        TrashBinDialog(
            trashedPersonnel = trashedPersonnel,
            isDarkMode = isDarkMode,
            currentLang = currentLang,
            onRestore = { person ->
                viewModel.restorePersonnelFromTrash(person)
                Toast.makeText(context, AppStrings.get("trash_restored_toast", currentLang), Toast.LENGTH_SHORT).show()
            },
            onRestoreAll = {
                viewModel.restoreAllFromTrash()
                Toast.makeText(context, AppStrings.get("trash_restored_all_toast", currentLang), Toast.LENGTH_SHORT).show()
            },
            onDeleteForever = { person ->
                viewModel.deletePersonnelPermanently(person)
                Toast.makeText(context, AppStrings.get("delete_success", currentLang), Toast.LENGTH_SHORT).show()
            },
            onEmptyTrash = {
                viewModel.emptyTrash()
                Toast.makeText(context, AppStrings.get("trash_emptied_toast", currentLang), Toast.LENGTH_SHORT).show()
            },
            onDismiss = onDismissTrashBinDialog,
            animationsEnabled = isDynamicAnimationsEnabled,
            isNoScreenshotEnabled = isNoScreenshotEnabled
        )
    }

    val isUserPersonaLockedState by viewModel.isUserPersonaLocked.collectAsStateWithLifecycle()
    val adminOwnPersonnelIdState by viewModel.adminOwnPersonnelId.collectAsStateWithLifecycle()
    val claimedByOtherIds by viewModel.claimedByOtherPersonnelIds.collectAsStateWithLifecycle()
    val isMandatoryUserSelection = isReadOnlyUser &&
        !isUserPersonaLockedState &&
        (
            selectedUserPersonnelIdState <= 0L ||
                (allPersonnelList.isNotEmpty() && allPersonnelList.none { !it.isDeleted && it.id == selectedUserPersonnelIdState })
            )
    if ((showUserPersonaPickerDialog || isMandatoryUserSelection) && (!isReadOnlyUser || !isUserPersonaLockedState)) {
        val dialogCandidates = remember(isReadOnlyUser, cloudSelectionPersonnel, allPersonnelList, claimedByOtherIds) {
            if (isReadOnlyUser) {
                val base = if (cloudSelectionPersonnel.isNotEmpty()) cloudSelectionPersonnel else allPersonnelList
                base.filter { !it.isDeleted && it.id !in claimedByOtherIds }.sortedBy { it.fullName }
            } else {
                allPersonnelList.filter { !it.isDeleted }.sortedBy { it.fullName }
            }
        }
        UserPersonaPickerDialog(
            currentLang = currentLang,
            isDarkMode = isDarkMode,
            animationsEnabled = isDynamicAnimationsEnabled,
            isNoScreenshotEnabled = effectiveNoScreenshot,
            personnelList = dialogCandidates,
            isLoading = isReadOnlyUser && isCloudSelectionLoading,
            errorMessage = if (isReadOnlyUser) {
                cloudSelectionError ?: if (dialogCandidates.isEmpty() && allPersonnelList.any { !it.isDeleted }) {
                    AppStrings.get("user_select_persona_all_claimed", currentLang)
                } else {
                    null
                }
            } else null,
            currentSelectedId = if (isReadOnlyUser) selectedUserPersonnelIdState else adminOwnPersonnelIdState,
            isAdminMode = !isReadOnlyUser,
            isMandatory = isMandatoryUserSelection,
            onRefresh = {
                if (isReadOnlyUser) {
                    viewModel.refreshCloudPersonnelForSelection()
                }
            },
            onConfirmSelection = { chosenId ->
                if (isReadOnlyUser) {
                    viewModel.updateSelectedUserPersonnel(chosenId) { success ->
                        if (success) {
                            onDismissUserPersonaPickerDialog()
                        }
                    }
                } else {
                    viewModel.updateAdminOwnPersonnel(chosenId)
                    Toast.makeText(
                        context,
                        AppStrings.get("admin_linked_persona_toast", currentLang),
                        Toast.LENGTH_SHORT
                    ).show()
                    onDismissUserPersonaPickerDialog()
                }
            },
            onClearSelection = if (!isReadOnlyUser) {
                {
                    viewModel.updateAdminOwnPersonnel(0L)
                    Toast.makeText(
                        context,
                        AppStrings.get("admin_unlinked_persona_toast", currentLang),
                        Toast.LENGTH_SHORT
                    ).show()
                    onDismissUserPersonaPickerDialog()
                }
            } else {
                null
            },
            onSignOut = if (isMandatoryUserSelection) {
                {
                    onDismissUserPersonaPickerDialog()
                    if (onSignOutUser != null) {
                        onSignOutUser()
                    } else {
                        viewModel.leaveCurrentWorkspaceAsUser()
                    }
                }
            } else {
                null
            },
            onDismiss = {
                if (!isMandatoryUserSelection) {
                    onDismissUserPersonaPickerDialog()
                }
            }
        )
    }

    if (showDirectoryCalendarDialog) {
        PersonnelDirectoryCalendarDialog(
            allPersonnel = allPersonnelList.filter { !it.isDeleted },
            allLeaves = allLeavesList,
            initialPersonnel = initialCalendarPersonnel,
            dutyThresholdDays = dutyThresholdDays,
            todayMillis = todayMillis,
            isDarkMode = isDarkMode,
            currentLang = currentLang,
            isReadOnly = isReadOnlyUser,
            isNoScreenshotEnabled = effectiveNoScreenshot,
            onDismiss = onDismissDirectoryCalendarDialog
        )
    }
}
