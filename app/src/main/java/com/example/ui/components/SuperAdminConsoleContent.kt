package com.example.ui.components

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.cloud.AdminAccessRequest
import com.example.cloud.AdminAccountStatus
import com.example.cloud.AdminActivationCodeEntry
import com.example.cloud.AdminActivationCodec
import com.example.cloud.ApprovedAdminRecord
import com.example.cloud.ErrorReportEntry
import com.example.cloud.ErrorReportStatus
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SyncDialogLiquidGlassWindow
import com.example.ui.theme.liquidGlassDialogShell
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.SyncDialogSecureWindow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SuperAdminConsoleDialog(
    requests: List<AdminAccessRequest>,
    activationCodes: List<AdminActivationCodeEntry>,
    approvedAdmins: List<ApprovedAdminRecord>,
    isConsoleLoading: Boolean,
    isActionLoading: Boolean,
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    isNoScreenshotEnabled: Boolean = false,
    onApproveRequest: (applicantUid: String, onCodeIssued: (AdminActivationCodeEntry) -> Unit) -> Unit,
    onRejectOrDeleteRequest: (applicantUid: String, deleteEntirely: Boolean) -> Unit,
    onIssueManualCode: (targetEmail: String, workspaceTitle: String, onCodeIssued: (AdminActivationCodeEntry) -> Unit) -> Unit,
    onSetSubAdminStatus: (adminUid: String, activationCode: String, status: AdminAccountStatus) -> Unit,
    onRotateCode: (adminUid: String, oldCode: String, targetEmail: String, workspaceTitle: String, onRotated: (AdminActivationCodeEntry) -> Unit) -> Unit,
    errorReports: List<ErrorReportEntry> = emptyList(),
    onSetErrorGroupStatus: (List<String>, ErrorReportStatus) -> Unit = { _, _ -> },
    onDeleteErrorGroup: (List<String>) -> Unit = {},
    onClearResolvedErrors: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val primaryAccent = preset?.primary ?: if (effectiveDark) CyanGlow else RoyalBlueAccent

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SyncDialogSecureWindow(enabled = isNoScreenshotEnabled)
        SyncDialogLiquidGlassWindow()
        CompositionLocalProvider(
            LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .fillMaxHeight(0.88f)
                    .widthIn(max = 620.dp)
                    .liquidGlassDialogShell(
                        shape = RoundedCornerShape(28.dp),
                        cornerRadius = 28.dp,
                        isDark = effectiveDark,
                        elevation = 18.dp,
                        primaryAccent = PurpleAccent,
                        secondaryAccent = primaryAccent
                    )
                    .testTag("super_admin_console_dialog")
            ) {
                SuperAdminConsolePanel(
                    requests = requests,
                    activationCodes = activationCodes,
                    approvedAdmins = approvedAdmins,
                    isConsoleLoading = isConsoleLoading,
                    isActionLoading = isActionLoading,
                    currentLang = currentLang,
                    isDarkMode = isDarkMode,
                    isNoScreenshotEnabled = isNoScreenshotEnabled,
                    showDialogHeader = true,
                    onApproveRequest = onApproveRequest,
                    onRejectOrDeleteRequest = onRejectOrDeleteRequest,
                    onIssueManualCode = onIssueManualCode,
                    onSetSubAdminStatus = onSetSubAdminStatus,
                    onRotateCode = onRotateCode,
                    errorReports = errorReports,
                    onSetErrorGroupStatus = onSetErrorGroupStatus,
                    onDeleteErrorGroup = onDeleteErrorGroup,
                    onClearResolvedErrors = onClearResolvedErrors,
                    onDismiss = onDismiss,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp)
                )
            }
        }
    }
}

@Composable
fun SuperAdminConsolePanel(
    requests: List<AdminAccessRequest>,
    activationCodes: List<AdminActivationCodeEntry>,
    approvedAdmins: List<ApprovedAdminRecord>,
    isConsoleLoading: Boolean,
    isActionLoading: Boolean,
    currentLang: AppLanguage,
    isDarkMode: Boolean,
    isNoScreenshotEnabled: Boolean = false,
    showDialogHeader: Boolean = false,
    bottomClearance: Dp = 0.dp,
    onApproveRequest: (applicantUid: String, onCodeIssued: (AdminActivationCodeEntry) -> Unit) -> Unit,
    onRejectOrDeleteRequest: (applicantUid: String, deleteEntirely: Boolean) -> Unit,
    onIssueManualCode: (targetEmail: String, workspaceTitle: String, onCodeIssued: (AdminActivationCodeEntry) -> Unit) -> Unit,
    onSetSubAdminStatus: (adminUid: String, activationCode: String, status: AdminAccountStatus) -> Unit,
    onRotateCode: (adminUid: String, oldCode: String, targetEmail: String, workspaceTitle: String, onRotated: (AdminActivationCodeEntry) -> Unit) -> Unit,
    errorReports: List<ErrorReportEntry> = emptyList(),
    onSetErrorGroupStatus: (List<String>, ErrorReportStatus) -> Unit = { _, _ -> },
    onDeleteErrorGroup: (List<String>) -> Unit = {},
    onClearResolvedErrors: () -> Unit = {},
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val primaryAccent = preset?.primary ?: if (effectiveDark) CyanGlow else RoyalBlueAccent
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary

    var selectedTab by remember { mutableIntStateOf(0) }
    var showIssueForm by remember { mutableStateOf(false) }
    var manualEmail by remember { mutableStateOf("") }
    var manualWorkspaceTitle by remember { mutableStateOf("") }
    var showcaseCodeEntry by remember { mutableStateOf<AdminActivationCodeEntry?>(null) }

    val pendingCount = remember(requests) { requests.count { it.status == AdminAccountStatus.PENDING } }
    val openErrorsCount = remember(errorReports) {
        errorReports.filter { it.status == ErrorReportStatus.OPEN }
            .map { it.fingerprint.ifBlank { it.docId } }
            .toSet()
            .size
    }
    val unclaimedCodes = remember(activationCodes, approvedAdmins) {
        val claimedCodes = approvedAdmins.map { it.activationCode }.toSet()
        activationCodes.filter { it.code !in claimedCodes }
    }
    val dateFormatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    val copyCode: (String) -> Unit = { code ->
        clipboardManager.setText(AnnotatedString(code))
        Toast.makeText(context, "${AppStrings.get("super_admin_copy_code", currentLang)}: $code", Toast.LENGTH_SHORT).show()
    }

    val shareCode: (String, String) -> Unit = { label, code ->
        val shareText = String.format(
            Locale.getDefault(),
            AppStrings.get("super_admin_share_code_fmt", currentLang),
            label.ifBlank { "Respite" },
            code
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        runCatching {
            context.startActivity(Intent.createChooser(sendIntent, AppStrings.get("super_admin_share_code", currentLang)))
        }
    }

    Column(
        modifier = modifier.testTag("super_admin_console_panel"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showDialogHeader) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Brush.linearGradient(listOf(PurpleAccent, RoyalBlueAccent))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = PurpleAccent.copy(alpha = if (effectiveDark) 0.24f else 0.14f)
                                ) {
                                    Text(
                                        text = AppStrings.get("super_admin_badge", currentLang),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (effectiveDark) Color(0xFFD8B4FE) else PurpleAccent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = AppStrings.get("super_admin_console_title", currentLang),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = AppStrings.get("super_admin_console_sub", currentLang),
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (onDismiss != null) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("super_admin_close_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = AppStrings.get("close", currentLang),
                                    tint = textSecondary
                                )
                            }
                        }
                    }
        } else {
            // Compact Super Admin Banner inside Access Role Hub
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = PurpleAccent.copy(alpha = if (effectiveDark) 0.14f else 0.08f),
                border = BorderStroke(1.dp, PurpleAccent.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.linearGradient(listOf(PurpleAccent, RoyalBlueAccent))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AdminPanelSettings,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = AppStrings.get("super_admin_console_title", currentLang),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = AppStrings.get("super_admin_console_sub", currentLang),
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

                    // Quick Issue Button + Expandable Form (hidden on Errors tab for extra reading space)
                    if (selectedTab != 2) Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = (if (effectiveDark) Color.White else RoyalBlueAccent).copy(alpha = if (effectiveDark) 0.06f else 0.06f),
                        border = BorderStroke(1.dp, primaryAccent.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 40.dp)
                                    .clickable(role = Role.Button) { showIssueForm = !showIssueForm }
                                    .testTag("super_admin_toggle_issue_form_btn"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Key,
                                        contentDescription = null,
                                        tint = primaryAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = AppStrings.get("super_admin_issue_manual_btn", currentLang),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary
                                    )
                                }
                                Icon(
                                    imageVector = if (showIssueForm) Icons.Default.Close else Icons.Default.Add,
                                    contentDescription = null,
                                    tint = primaryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            AnimatedVisibility(visible = showIssueForm) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = manualEmail,
                                        onValueChange = { manualEmail = it },
                                        singleLine = true,
                                        leadingIcon = {
                                            Icon(Icons.Default.Email, contentDescription = null, tint = primaryAccent)
                                        },
                                        placeholder = {
                                            Text(AppStrings.get("super_admin_target_email_hint", currentLang), fontSize = 12.5.sp)
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("super_admin_manual_email_field")
                                    )
                                    OutlinedTextField(
                                        value = manualWorkspaceTitle,
                                        onValueChange = { manualWorkspaceTitle = it },
                                        singleLine = true,
                                        placeholder = {
                                            Text(AppStrings.get("super_admin_workspace_title_hint", currentLang), fontSize = 12.5.sp)
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("super_admin_manual_workspace_field")
                                    )
                                    val canSubmit = manualEmail.trim().contains("@") && !isActionLoading
                                    Button(
                                        onClick = {
                                            val email = manualEmail.trim()
                                            val title = manualWorkspaceTitle.trim()
                                            onIssueManualCode(email, title) { issued ->
                                                manualEmail = ""
                                                manualWorkspaceTitle = ""
                                                showIssueForm = false
                                                showcaseCodeEntry = issued
                                            }
                                        },
                                        enabled = canSubmit,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("super_admin_issue_submit_btn")
                                    ) {
                                        if (isActionLoading) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = Color.White
                                            )
                                        } else {
                                            Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(17.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = AppStrings.get("super_admin_issue_manual_btn", currentLang),
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3 Tabs: Requests | Admins & Codes | Errors
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ConsoleTabChip(
                            label = AppStrings.get("super_admin_requests_tab", currentLang),
                            badgeCount = pendingCount,
                            badgeColor = AmberWarning,
                            selected = selectedTab == 0,
                            effectiveDark = effectiveDark,
                            accent = primaryAccent,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            onClick = { selectedTab = 0 },
                            modifier = Modifier.testTag("super_admin_tab_requests")
                        )
                        ConsoleTabChip(
                            label = AppStrings.get("super_admin_admins_tab", currentLang),
                            badgeCount = approvedAdmins.size + unclaimedCodes.size,
                            badgeColor = EmeraldSuccess,
                            selected = selectedTab == 1,
                            effectiveDark = effectiveDark,
                            accent = EmeraldSuccess,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            onClick = { selectedTab = 1 },
                            modifier = Modifier.testTag("super_admin_tab_admins")
                        )
                        ConsoleTabChip(
                            label = AppStrings.get("super_admin_errors_tab", currentLang),
                            badgeCount = openErrorsCount,
                            badgeColor = RedDanger,
                            selected = selectedTab == 2,
                            effectiveDark = effectiveDark,
                            accent = RedDanger,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            onClick = { selectedTab = 2 },
                            modifier = Modifier.testTag("super_admin_tab_errors")
                        )
                    }

                    if (isConsoleLoading) {
                        GenericListSkeleton(
                            count = 4,
                            isDark = effectiveDark,
                            testTag = "super_admin_shimmer",
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(top = 4.dp)
                        )
                    } else if (selectedTab == 2) {
                        SuperAdminErrorReportsTabContent(
                            errorReports = errorReports,
                            isActionLoading = isActionLoading,
                            currentLang = currentLang,
                            effectiveDark = effectiveDark,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            bottomClearance = bottomClearance,
                            onSetGroupStatus = onSetErrorGroupStatus,
                            onDeleteGroup = onDeleteErrorGroup,
                            onClearResolved = onClearResolvedErrors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    } else if (selectedTab == 0) {
                        if (requests.isEmpty()) {
                            EmptyConsolePlaceholder(
                                icon = Icons.Default.VerifiedUser,
                                message = AppStrings.get("super_admin_requests_empty", currentLang),
                                textSecondary = textSecondary,
                                effectiveDark = effectiveDark,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .testTag("super_admin_requests_empty")
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentPadding = PaddingValues(top = 4.dp, bottom = 4.dp + bottomClearance),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(requests, key = { it.applicantUid }) { req ->
                                    AdminRequestCard(
                                        request = req,
                                        dateText = if (req.requestedAtMillis > 0L) dateFormatter.format(Date(req.requestedAtMillis)) else "",
                                        isActionLoading = isActionLoading,
                                        currentLang = currentLang,
                                        effectiveDark = effectiveDark,
                                        textPrimary = textPrimary,
                                        textSecondary = textSecondary,
                                        onApprove = {
                                            onApproveRequest(req.applicantUid) { issued ->
                                                showcaseCodeEntry = issued
                                            }
                                        },
                                        onReject = { onRejectOrDeleteRequest(req.applicantUid, false) },
                                        onDelete = { onRejectOrDeleteRequest(req.applicantUid, true) },
                                        onCopyCode = copyCode,
                                        onShareCode = { shareCode(req.workspaceTitle.ifBlank { req.email }, req.assignedCode) },
                                        onShowQr = {
                                            showcaseCodeEntry = AdminActivationCodeEntry(
                                                code = req.assignedCode,
                                                targetEmail = req.email,
                                                assignedAdminUid = req.applicantUid,
                                                workspaceTitle = req.workspaceTitle
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        if (approvedAdmins.isEmpty() && unclaimedCodes.isEmpty()) {
                            EmptyConsolePlaceholder(
                                icon = Icons.Default.AdminPanelSettings,
                                message = AppStrings.get("super_admin_admins_empty", currentLang),
                                textSecondary = textSecondary,
                                effectiveDark = effectiveDark,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .testTag("super_admin_admins_empty")
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentPadding = PaddingValues(top = 4.dp, bottom = 4.dp + bottomClearance),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(approvedAdmins, key = { it.adminUid }) { record ->
                                    ApprovedAdminCard(
                                        record = record,
                                        isActionLoading = isActionLoading,
                                        currentLang = currentLang,
                                        effectiveDark = effectiveDark,
                                        textPrimary = textPrimary,
                                        textSecondary = textSecondary,
                                        onPauseToggle = {
                                            val next = if (record.status == AdminAccountStatus.PAUSED) {
                                                AdminAccountStatus.ACTIVE
                                            } else {
                                                AdminAccountStatus.PAUSED
                                            }
                                            onSetSubAdminStatus(record.adminUid, record.activationCode, next)
                                        },
                                        onRevokeToggle = {
                                            val next = if (record.status == AdminAccountStatus.REVOKED) {
                                                AdminAccountStatus.ACTIVE
                                            } else {
                                                AdminAccountStatus.REVOKED
                                            }
                                            onSetSubAdminStatus(record.adminUid, record.activationCode, next)
                                        },
                                        onRotateCode = {
                                            onRotateCode(
                                                record.adminUid,
                                                record.activationCode,
                                                record.email,
                                                record.workspaceTitle
                                            ) { rotated ->
                                                showcaseCodeEntry = rotated
                                            }
                                        },
                                        onCopyCode = copyCode,
                                        onShareCode = { shareCode(record.workspaceTitle.ifBlank { record.email }, record.activationCode) },
                                        onShowQr = {
                                            showcaseCodeEntry = AdminActivationCodeEntry(
                                                code = record.activationCode,
                                                targetEmail = record.email,
                                                assignedAdminUid = record.adminUid,
                                                workspaceTitle = record.workspaceTitle
                                            )
                                        }
                                    )
                                }

                                if (unclaimedCodes.isNotEmpty()) {
                                    item(key = "issued_codes_header") {
                                        Text(
                                            text = AppStrings.get("super_admin_issued_codes_section", currentLang),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = textSecondary,
                                            modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp)
                                        )
                                    }
                                    items(unclaimedCodes, key = { it.code }) { entry ->
                                        UnclaimedCodeCard(
                                            entry = entry,
                                            currentLang = currentLang,
                                            effectiveDark = effectiveDark,
                                            textPrimary = textPrimary,
                                            textSecondary = textSecondary,
                                            onCopyCode = { copyCode(entry.code) },
                                            onShareCode = { shareCode(entry.workspaceTitle.ifBlank { entry.targetEmail }, entry.code) },
                                            onShowQr = { showcaseCodeEntry = entry }
                                        )
                                    }
                                }
                            }
                        }
                    }
    }

    showcaseCodeEntry?.let { entry ->
        IssuedAdminCodeShowcaseDialog(
            entry = entry,
            currentLang = currentLang,
            effectiveDark = effectiveDark,
            isNoScreenshotEnabled = isNoScreenshotEnabled,
            onCopy = { copyCode(entry.code) },
            onShare = { shareCode(entry.workspaceTitle.ifBlank { entry.targetEmail }, entry.code) },
            onDismiss = { showcaseCodeEntry = null }
        )
    }
}

@Composable
private fun ConsoleTabChip(
    label: String,
    badgeCount: Int,
    badgeColor: Color,
    selected: Boolean,
    effectiveDark: Boolean,
    accent: Color,
    textPrimary: Color,
    textSecondary: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .liquidGlassPanel(
                shape = RoundedCornerShape(14.dp),
                cornerRadius = 14.dp,
                isDark = effectiveDark,
                accent = accent,
                isSelected = selected,
                softTintWhenSelected = true
            )
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (selected) textPrimary else textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (badgeCount > 0) {
            Spacer(modifier = Modifier.width(6.dp))
            Surface(shape = CircleShape, color = badgeColor) {
                Text(
                    text = if (badgeCount > 99) "99+" else "$badgeCount",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyConsolePlaceholder(
    icon: ImageVector,
    message: String,
    textSecondary: Color,
    effectiveDark: Boolean,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background((if (effectiveDark) Color.White else RoyalBlueAccent).copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = textSecondary, modifier = Modifier.size(28.dp))
            }
            Text(
                text = message,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun AdminRequestCard(
    request: AdminAccessRequest,
    dateText: String,
    isActionLoading: Boolean,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onDelete: () -> Unit,
    onCopyCode: (String) -> Unit,
    onShareCode: () -> Unit,
    onShowQr: () -> Unit
) {
    val (statusLabel, statusColor) = adminStatusBadge(request.status, currentLang)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = (if (effectiveDark) Color.White else SlateTextPrimary).copy(alpha = if (effectiveDark) 0.05f else 0.04f),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.28f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("super_admin_request_${request.applicantUid}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = request.displayName.ifBlank { request.email },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = request.email,
                        fontSize = 12.sp,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusBadgePill(label = statusLabel, color = statusColor, effectiveDark = effectiveDark)
            }

            if (request.workspaceTitle.isNotBlank()) {
                Text(
                    text = request.workspaceTitle,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RoyalBlueAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (request.deviceInfo.isNotBlank() || dateText.isNotBlank()) {
                Text(
                    text = listOf(request.deviceInfo, dateText).filter { it.isNotBlank() }.joinToString(" • "),
                    fontSize = 11.sp,
                    color = textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (request.assignedCode.isNotBlank()) {
                CodeActionsRow(
                    code = request.assignedCode,
                    currentLang = currentLang,
                    effectiveDark = effectiveDark,
                    accent = EmeraldSuccess,
                    onCopy = { onCopyCode(request.assignedCode) },
                    onShare = onShareCode,
                    onShowQr = onShowQr
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (request.status != AdminAccountStatus.APPROVED && request.status != AdminAccountStatus.ACTIVE) {
                    Button(
                        onClick = onApprove,
                        enabled = !isActionLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("super_admin_approve_${request.applicantUid}")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = AppStrings.get("super_admin_approve_issue_btn", currentLang),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (request.status == AdminAccountStatus.PENDING) {
                    OutlinedButton(
                        onClick = onReject,
                        enabled = !isActionLoading,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("super_admin_reject_${request.applicantUid}")
                    ) {
                        Text(
                            text = AppStrings.get("super_admin_reject_btn", currentLang),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = AmberWarning
                        )
                    }
                }
                IconButton(
                    onClick = onDelete,
                    enabled = !isActionLoading,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("super_admin_delete_req_${request.applicantUid}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = AppStrings.get("super_admin_delete_req_btn", currentLang),
                        tint = RedDanger
                    )
                }
            }
        }
    }
}

@Composable
private fun ApprovedAdminCard(
    record: ApprovedAdminRecord,
    isActionLoading: Boolean,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    onPauseToggle: () -> Unit,
    onRevokeToggle: () -> Unit,
    onRotateCode: () -> Unit,
    onCopyCode: (String) -> Unit,
    onShareCode: () -> Unit,
    onShowQr: () -> Unit
) {
    val (statusLabel, statusColor) = adminStatusBadge(record.status, currentLang)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = (if (effectiveDark) Color.White else SlateTextPrimary).copy(alpha = if (effectiveDark) 0.05f else 0.04f),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.30f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("super_admin_record_${record.adminUid}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.workspaceTitle.ifBlank { record.displayName.ifBlank { record.email } },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = String.format(
                            Locale.getDefault(),
                            AppStrings.get("super_admin_bound_email_fmt", currentLang),
                            record.email
                        ),
                        fontSize = 11.5.sp,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusBadgePill(label = statusLabel, color = statusColor, effectiveDark = effectiveDark)
            }

            CodeActionsRow(
                code = record.activationCode,
                currentLang = currentLang,
                effectiveDark = effectiveDark,
                accent = statusColor,
                onCopy = { onCopyCode(record.activationCode) },
                onShare = onShareCode,
                onShowQr = onShowQr
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val isPaused = record.status == AdminAccountStatus.PAUSED
                val isRevoked = record.status == AdminAccountStatus.REVOKED
                OutlinedButton(
                    onClick = onPauseToggle,
                    enabled = !isActionLoading && !isRevoked,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("super_admin_pause_${record.adminUid}")
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Default.PlayCircle else Icons.Default.PauseCircle,
                        contentDescription = null,
                        tint = if (isPaused) EmeraldSuccess else AmberWarning,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = AppStrings.get(if (isPaused) "super_admin_resume_btn" else "super_admin_pause_btn", currentLang),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isPaused) EmeraldSuccess else AmberWarning,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onRevokeToggle,
                    enabled = !isActionLoading,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("super_admin_revoke_${record.adminUid}")
                ) {
                    Icon(
                        imageVector = if (isRevoked) Icons.Default.CheckCircle else Icons.Default.Block,
                        contentDescription = null,
                        tint = if (isRevoked) EmeraldSuccess else RedDanger,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = AppStrings.get(if (isRevoked) "super_admin_reactivate_btn" else "super_admin_revoke_btn", currentLang),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isRevoked) EmeraldSuccess else RedDanger,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onRotateCode,
                    enabled = !isActionLoading,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("super_admin_rotate_${record.adminUid}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = AppStrings.get("super_admin_rotate_code_btn", currentLang),
                        tint = RoyalBlueAccent
                    )
                }
            }
        }
    }
}

@Composable
private fun UnclaimedCodeCard(
    entry: AdminActivationCodeEntry,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    onCopyCode: () -> Unit,
    onShareCode: () -> Unit,
    onShowQr: () -> Unit
) {
    val badgeColor = when {
        entry.revoked -> RedDanger
        entry.paused -> AmberWarning
        else -> RoyalBlueAccent
    }
    val badgeText = when {
        entry.revoked -> AppStrings.get("super_admin_status_revoked", currentLang)
        entry.paused -> AppStrings.get("super_admin_status_paused", currentLang)
        else -> AppStrings.get("super_admin_status_unclaimed", currentLang)
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = (if (effectiveDark) Color.White else RoyalBlueAccent).copy(alpha = if (effectiveDark) 0.05f else 0.04f),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (entry.workspaceTitle.isNotBlank()) {
                        Text(
                            text = entry.workspaceTitle,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = String.format(
                            Locale.getDefault(),
                            AppStrings.get("super_admin_bound_email_fmt", currentLang),
                            entry.targetEmail
                        ),
                        fontSize = 11.5.sp,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusBadgePill(label = badgeText, color = badgeColor, effectiveDark = effectiveDark)
            }
            CodeActionsRow(
                code = entry.code,
                currentLang = currentLang,
                effectiveDark = effectiveDark,
                accent = badgeColor,
                onCopy = onCopyCode,
                onShare = onShareCode,
                onShowQr = onShowQr
            )
        }
    }
}

@Composable
private fun CodeActionsRow(
    code: String,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    accent: Color,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onShowQr: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = if (effectiveDark) 0.14f else 0.09f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
                text = code,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onCopy,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = AppStrings.get("super_admin_copy_code", currentLang),
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onShare,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = AppStrings.get("super_admin_share_code", currentLang),
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onShowQr,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Default.QrCode2,
                    contentDescription = AppStrings.get("super_admin_show_qr_btn", currentLang),
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun StatusBadgePill(label: String, color: Color, effectiveDark: Boolean) {
    Surface(
        shape = CircleShape,
        color = color.copy(alpha = if (effectiveDark) 0.22f else 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}

private fun adminStatusBadge(status: AdminAccountStatus, lang: AppLanguage): Pair<String, Color> = when (status) {
    AdminAccountStatus.ACTIVE -> AppStrings.get("super_admin_status_active", lang) to EmeraldSuccess
    AdminAccountStatus.APPROVED -> AppStrings.get("super_admin_status_approved", lang) to RoyalBlueAccent
    AdminAccountStatus.PAUSED -> AppStrings.get("super_admin_status_paused", lang) to AmberWarning
    AdminAccountStatus.REVOKED -> AppStrings.get("super_admin_status_revoked", lang) to RedDanger
    AdminAccountStatus.PENDING -> AppStrings.get("super_admin_status_pending", lang) to AmberWarning
}

@Composable
private fun IssuedAdminCodeShowcaseDialog(
    entry: AdminActivationCodeEntry,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    isNoScreenshotEnabled: Boolean,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    val preset = LocalThemePreset.current
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else SlateTextPrimary
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFF94A3B8) else SlateTextSecondary

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SyncDialogSecureWindow(enabled = isNoScreenshotEnabled)
        SyncDialogLiquidGlassWindow()
        CompositionLocalProvider(
            LocalLayoutDirection provides (if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.90f)
                    .widthIn(max = 420.dp)
                    .liquidGlassDialogShell(
                        shape = RoundedCornerShape(26.dp),
                        cornerRadius = 26.dp,
                        isDark = effectiveDark,
                        elevation = 16.dp,
                        primaryAccent = EmeraldSuccess,
                        secondaryAccent = RoyalBlueAccent
                    )
                    .testTag("super_admin_issued_code_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = AppStrings.get("super_admin_issued_code_dialog_title", currentLang),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary,
                        textAlign = TextAlign.Center
                    )

                    ActivationQrCodeImage(
                        keyCode = entry.code,
                        size = 185.dp,
                        contentDescription = entry.code,
                        qrUri = AdminActivationCodec.toQrUri(entry.code)
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = EmeraldSuccess.copy(alpha = if (effectiveDark) 0.16f else 0.10f),
                        border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.40f))
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = entry.code,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp,
                                color = EmeraldSuccess,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }

                    if (entry.workspaceTitle.isNotBlank()) {
                        Text(
                            text = entry.workspaceTitle,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary,
                            textAlign = TextAlign.Center
                        )
                    }

                    Text(
                        text = String.format(
                            Locale.getDefault(),
                            AppStrings.get("super_admin_bound_email_fmt", currentLang),
                            entry.targetEmail
                        ),
                        fontSize = 12.sp,
                        color = textSecondary,
                        textAlign = TextAlign.Center
                    )

                    HorizontalDivider(color = (if (effectiveDark) Color.White else SlateTextPrimary).copy(alpha = 0.08f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onCopy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("super_admin_showcase_copy_btn")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(AppStrings.get("super_admin_copy_code", currentLang), fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = onShare,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("super_admin_showcase_share_btn")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(AppStrings.get("super_admin_share_code", currentLang), fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("super_admin_showcase_close_btn")
                    ) {
                        Text(AppStrings.get("close", currentLang), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
