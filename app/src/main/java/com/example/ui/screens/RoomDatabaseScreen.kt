package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LeaveRecord
import com.example.data.Personnel
import com.example.data.formatLeaveType
import com.example.data.formatRank
import com.example.ui.PersonnelViewModel
import com.example.ui.components.DatabaseLeavesSkeletonList
import com.example.ui.components.LiquidGlassConfirmDialog
import com.example.ui.components.PersonnelCardSkeletonList
import com.example.ui.components.shouldShowCloudShimmer
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppStrings
import com.example.util.ExcelXlsxExporter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomDatabaseScreen(
    viewModel: PersonnelViewModel,
    onBack: () -> Unit,
    isReadOnly: Boolean = false,
    topBarClearance: Dp = 0.dp,
    bottomDockClearance: Dp = 0.dp
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val currentLang by viewModel.currentLanguage.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val activePreset = LocalThemePreset.current
    val effectiveDark = activePreset?.isDark ?: isDarkMode
    val primaryAccent = activePreset?.primary ?: if (effectiveDark) CyanGlow else RoyalBlueAccent
    val secondaryAccent = activePreset?.secondary ?: VibrantCyan

    val personnelList by viewModel.allPersonnel.collectAsStateWithLifecycle()
    val leavesList by viewModel.allLeaves.collectAsStateWithLifecycle()
    val personnelCount by viewModel.personnelCount.collectAsStateWithLifecycle()
    val leavesCount by viewModel.leavesCount.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }
    var leaveToDelete by remember { mutableStateOf<LeaveRecord?>(null) }

    val textPrimary = activePreset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = activePreset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary
    val isDynamicAnimationsEnabled by viewModel.isDynamicAnimationsEnabled.collectAsStateWithLifecycle()
    val isNoScreenshotEnabled by viewModel.isNoScreenshotEnabled.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()
    val excelExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        ExcelXlsxExporter.writeWorkbookToUri(
                            context = context,
                            uri = uri,
                            personnelList = personnelList,
                            leaveRecords = leavesList,
                            lang = currentLang
                        )
                    }
                }
                if (result.isSuccess) {
                    Toast.makeText(
                        context,
                        AppStrings.get("excel_export_success", currentLang),
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    Toast.makeText(
                        context,
                        "${AppStrings.get("excel_export_failed", currentLang)}: ${result.exceptionOrNull()?.localizedMessage.orEmpty()}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
    ) {
        Box(modifier = Modifier.fillMaxSize().testTag("room_database_screen")) {
            Column(modifier = Modifier.fillMaxSize()) {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                        .align(Alignment.TopCenter)

                    val filteredPersonnel = remember(personnelList, searchQuery, currentLang) {
                        if (searchQuery.isBlank()) {
                            personnelList
                        } else {
                            val q = searchQuery.trim().lowercase(Locale.getDefault())
                            personnelList.filter {
                                it.fullName.lowercase(Locale.getDefault()).contains(q) ||
                                        it.fullNameLatin.lowercase(Locale.getDefault()).contains(q) ||
                                        it.registrationNumber.lowercase(Locale.getDefault()).contains(q) ||
                                        it.rank.lowercase(Locale.getDefault()).contains(q) ||
                                        formatRank(it.rank, currentLang).lowercase(Locale.getDefault()).contains(q)
                            }
                        }
                    }

                    val filteredLeaves = remember(leavesList, searchQuery, currentLang) {
                        if (searchQuery.isBlank()) {
                            leavesList
                        } else {
                            val q = searchQuery.trim().lowercase(Locale.getDefault())
                            leavesList.filter {
                                it.personnelName.lowercase(Locale.getDefault()).contains(q) ||
                                        it.registrationNumber.lowercase(Locale.getDefault()).contains(q) ||
                                        it.leaveType.lowercase(Locale.getDefault()).contains(q) ||
                                        formatLeaveType(it.leaveType, currentLang).lowercase(Locale.getDefault()).contains(q) ||
                                        it.rank.lowercase(Locale.getDefault()).contains(q) ||
                                        formatRank(it.rank, currentLang).lowercase(Locale.getDefault()).contains(q)
                            }
                        }
                    }

                    LazyColumn(
                        modifier = contentModifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(
                            top = topBarClearance + 10.dp,
                            bottom = maxOf(bottomDockClearance + 24.dp, 116.dp)
                        )
                    ) {
                        // 1. Room Header Info Card
                        item {
                            RoomDatabaseHeaderCard(
                                isDarkMode = effectiveDark,
                                currentLang = currentLang,
                                personnelCount = personnelCount,
                                leavesCount = leavesCount,
                                isReadOnly = isReadOnly,
                                onClearData = {
                                    if (!isReadOnly) showClearDialog = true
                                },
                                onExportExcel = {
                                    excelExportLauncher.launch(ExcelXlsxExporter.defaultFileName())
                                }
                            )
                        }

                        // 2. Liquid Glass 3-Pill Segmented Navigation Selector
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidGlassPanel(
                                        shape = RoundedCornerShape(20.dp),
                                        cornerRadius = 20.dp,
                                        isDark = effectiveDark,
                                        accent = primaryAccent,
                                        secondaryAccent = secondaryAccent
                                    )
                                    .padding(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val tabs = listOf(
                                        Triple(
                                            0,
                                            "${AppStrings.get("room_tab_personnel", currentLang)} ($personnelCount)",
                                            "room_tab_personnel"
                                        ),
                                        Triple(
                                            1,
                                            "${AppStrings.get("room_tab_leaves", currentLang)} ($leavesCount)",
                                            "room_tab_leaves"
                                        ),
                                        Triple(
                                            2,
                                            AppStrings.get("room_tab_diagnostics", currentLang),
                                            "room_tab_diagnostics"
                                        )
                                    )
                                    tabs.forEach { (index, label, tag) ->
                                        val selected = selectedTab == index
                                        Surface(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                selectedTab = index
                                            },
                                            shape = RoundedCornerShape(15.dp),
                                            color = Color.Transparent,
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 48.dp)
                                                .liquidGlassPanel(
                                                    shape = RoundedCornerShape(15.dp),
                                                    cornerRadius = 15.dp,
                                                    isDark = effectiveDark,
                                                    accent = primaryAccent,
                                                    secondaryAccent = secondaryAccent,
                                                    isSelected = selected,
                                                    softTintWhenSelected = false
                                                )
                                                .testTag(tag)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                                            ) {
                                                Text(
                                                    text = label,
                                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                    fontSize = 11.sp,
                                                    lineHeight = 13.sp,
                                                    color = if (selected) Color.White else textSecondary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 3. Tab Contents
                        when (selectedTab) {
                            0 -> {
                                item {
                                    SearchBox(
                                        query = searchQuery,
                                        onQueryChange = { searchQuery = it },
                                        placeholder = AppStrings.get("search_placeholder", currentLang),
                                        isDarkMode = effectiveDark,
                                        clearDesc = AppStrings.get("clear_icon_desc", currentLang)
                                    )
                                }

                                if (filteredPersonnel.isEmpty()) {
                                    item {
                                        if (shouldShowCloudShimmer(
                                                isDataEmpty = personnelList.isEmpty(),
                                                cloudSyncState = cloudSyncState
                                            )
                                        ) {
                                            PersonnelCardSkeletonList(
                                                count = 4,
                                                isDark = effectiveDark,
                                                cloudSyncState = cloudSyncState,
                                                currentLang = currentLang,
                                                onRetry = { viewModel.triggerManualCloudSync() },
                                                testTag = "database_personnel_shimmer"
                                            )
                                        } else {
                                            EmptyDatabaseState(
                                                isDarkMode = effectiveDark,
                                                title = AppStrings.get("no_results", currentLang),
                                                description = AppStrings.get("no_results_desc", currentLang)
                                            )
                                        }
                                    }
                                } else {
                                    items(filteredPersonnel, key = { it.id }) { person ->
                                        RoomPersonnelRowCard(
                                            personnel = person,
                                            isDarkMode = effectiveDark,
                                            currentLang = currentLang,
                                            isReadOnly = isReadOnly,
                                            onDelete = {
                                                if (!isReadOnly) {
                                                    viewModel.deletePersonnelFromRoom(person)
                                                    Toast.makeText(context, AppStrings.get("delete_success", currentLang), Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                            1 -> {
                                item {
                                    SearchBox(
                                        query = searchQuery,
                                        onQueryChange = { searchQuery = it },
                                        placeholder = AppStrings.get("room_search_leaves", currentLang),
                                        isDarkMode = effectiveDark,
                                        clearDesc = AppStrings.get("clear_icon_desc", currentLang)
                                    )
                                }

                                if (filteredLeaves.isEmpty()) {
                                    item {
                                        if (shouldShowCloudShimmer(
                                                isDataEmpty = leavesList.isEmpty(),
                                                cloudSyncState = cloudSyncState
                                            )
                                        ) {
                                            DatabaseLeavesSkeletonList(
                                                count = 4,
                                                isDark = effectiveDark,
                                                cloudSyncState = cloudSyncState,
                                                currentLang = currentLang,
                                                onRetry = { viewModel.triggerManualCloudSync() }
                                            )
                                        } else {
                                            EmptyDatabaseState(
                                                isDarkMode = effectiveDark,
                                                title = AppStrings.get("room_no_leaves", currentLang),
                                                description = AppStrings.get("room_no_leaves_desc", currentLang)
                                            )
                                        }
                                    }
                                } else {
                                    items(filteredLeaves, key = { it.id }) { leave ->
                                        RoomLeaveRecordRowCard(
                                            leave = leave,
                                            isDarkMode = effectiveDark,
                                            currentLang = currentLang,
                                            isReadOnly = isReadOnly,
                                            onDelete = {
                                                if (!isReadOnly) {
                                                    leaveToDelete = leave
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                            2 -> {
                                item {
                                    RoomDiagnosticsCard(
                                        isDarkMode = effectiveDark,
                                        currentLang = currentLang,
                                        personnelCount = personnelCount,
                                        leavesCount = leavesCount,
                                        cloudSyncState = cloudSyncState
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Luxurious Biometric-Protected Clear Confirmation Dialog
            if (showClearDialog) {
                ClearPersonnelConfirmationDialog(
                    isDarkMode = isDarkMode,
                    animationsEnabled = isDynamicAnimationsEnabled,
                    isNoScreenshotEnabled = isNoScreenshotEnabled,
                    currentLang = currentLang,
                    onDismiss = { showClearDialog = false },
                    onConfirmedWithBiometric = {
                        viewModel.clearAllRoomData()
                        showClearDialog = false
                        Toast.makeText(
                            context,
                            AppStrings.get("room_clear_success", currentLang),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
            }

            if (!isReadOnly) {
                leaveToDelete?.let { targetLeave ->
                    val personDisplay = Personnel.resolveLocalizedName(
                        targetLeave.personnelName,
                        targetLeave.personnelNameLatin,
                        currentLang
                    )
                    LiquidGlassConfirmDialog(
                        title = AppStrings.get("confirm_delete_leave_title", currentLang),
                        message = "${AppStrings.get("confirm_delete_leave_message", currentLang)}\n$personDisplay • ${formatLeaveType(targetLeave.leaveType, currentLang)} (${targetLeave.formattedStartDate} → ${targetLeave.formattedReturnDate})",
                        confirmText = AppStrings.get("delete", currentLang),
                        cancelText = AppStrings.get("cancel", currentLang),
                        icon = Icons.Default.DeleteOutline,
                        accentColor = RedDanger,
                        secondaryColor = CoralRedAccent,
                        isDarkMode = isDarkMode,
                        currentLang = currentLang,
                        animationsEnabled = isDynamicAnimationsEnabled,
                        isNoScreenshotEnabled = isNoScreenshotEnabled,
                        dialogTestTag = "delete_leave_confirm_dialog",
                        confirmTestTag = "delete_leave_confirm_button",
                        cancelTestTag = "delete_leave_cancel_button",
                        onConfirm = {
                            viewModel.deleteLeaveRecord(targetLeave)
                            leaveToDelete = null
                            Toast.makeText(
                                context,
                                AppStrings.get("leave_delete_success", currentLang),
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onDismiss = { leaveToDelete = null }
                    )
                }
            }
        }
    }
}
