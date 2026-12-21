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
import androidx.compose.foundation.layout.fillMaxWidth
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

                    // 2 Tabs: Requests | Admins & Codes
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
