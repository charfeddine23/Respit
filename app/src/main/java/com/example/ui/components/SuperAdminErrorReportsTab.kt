package com.example.ui.components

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.ErrorReportEntry
import com.example.cloud.ErrorReportSeverity
import com.example.cloud.ErrorReportStatus
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RedDanger
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal enum class ErrorReportFilter(val tag: String, val labelKey: String) {
    ALL("all", "super_admin_error_filter_all"),
    OPEN("open", "super_admin_error_filter_open"),
    FATAL("fatal", "super_admin_error_filter_fatal"),
    RESOLVED("resolved", "super_admin_error_filter_resolved")
}

internal data class ErrorReportGroup(
    val fingerprint: String,
    val docIds: List<String>,
    val latest: ErrorReportEntry,
    val highestSeverity: ErrorReportSeverity,
    val totalOccurrences: Int,
    val distinctDevicesCount: Int,
    val hasOpen: Boolean
)

internal fun groupErrorReports(entries: List<ErrorReportEntry>): List<ErrorReportGroup> {
    if (entries.isEmpty()) return emptyList()
    return entries
        .groupBy { it.fingerprint.ifBlank { it.docId } }
        .map { (fingerprint, groupEntries) ->
            val latest = groupEntries.maxByOrNull { it.timestampMillis } ?: groupEntries.first()
            val highestSeverity = when {
                groupEntries.any { it.severity == ErrorReportSeverity.FATAL } -> ErrorReportSeverity.FATAL
                groupEntries.any { it.severity == ErrorReportSeverity.ERROR } -> ErrorReportSeverity.ERROR
                else -> ErrorReportSeverity.WARNING
            }
            val totalOccurrences = groupEntries.sumOf { it.occurrenceCount.coerceAtLeast(1) }
            val distinctDevices = groupEntries
                .map { it.deviceModel.trim().ifBlank { "Android" } }
                .toSet()
                .size
                .coerceAtLeast(1)
            val hasOpen = groupEntries.any { it.status == ErrorReportStatus.OPEN }
            ErrorReportGroup(
                fingerprint = fingerprint,
                docIds = groupEntries.map { it.docId }.distinct(),
                latest = latest,
                highestSeverity = highestSeverity,
                totalOccurrences = totalOccurrences,
                distinctDevicesCount = distinctDevices,
                hasOpen = hasOpen
            )
        }
        .sortedWith(
            compareByDescending<ErrorReportGroup> { it.hasOpen }
                .thenByDescending { severityRank(it.highestSeverity) }
                .thenByDescending { it.latest.timestampMillis }
        )
}

private fun severityRank(severity: ErrorReportSeverity): Int = when (severity) {
    ErrorReportSeverity.FATAL -> 3
    ErrorReportSeverity.ERROR -> 2
    ErrorReportSeverity.WARNING -> 1
}

@Composable
internal fun SuperAdminErrorReportsTabContent(
    errorReports: List<ErrorReportEntry>,
    isActionLoading: Boolean,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    bottomClearance: Dp,
    onSetGroupStatus: (List<String>, ErrorReportStatus) -> Unit,
    onDeleteGroup: (List<String>) -> Unit,
    onClearResolved: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val dateFormatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    var selectedFilter by remember { mutableStateOf(ErrorReportFilter.OPEN) }
    val allGroups = remember(errorReports) { groupErrorReports(errorReports) }
    val hasResolved = remember(allGroups) { allGroups.any { !it.hasOpen } }

    val filteredGroups = remember(allGroups, selectedFilter) {
        when (selectedFilter) {
            ErrorReportFilter.ALL -> allGroups
            ErrorReportFilter.OPEN -> allGroups.filter { it.hasOpen }
            ErrorReportFilter.FATAL -> allGroups.filter { it.highestSeverity == ErrorReportSeverity.FATAL }
            ErrorReportFilter.RESOLVED -> allGroups.filter { !it.hasOpen }
        }
    }

    val copyTrace: (ErrorReportGroup) -> Unit = { group ->
        val latest = group.latest
        val payload = buildString {
            appendLine("[${group.highestSeverity.code}] ${latest.errorType}")
            appendLine("Occurrences: ${group.totalOccurrences} | Devices: ${group.distinctDevicesCount}")
            appendLine("Screen: ${latest.screen}")
            if (latest.operation.isNotBlank()) appendLine("Operation: ${latest.operation}")
            appendLine("App: ${latest.appVersion} | ${latest.deviceModel} | ${latest.androidVersion}")
            appendLine("Message: ${latest.message}")
            if (latest.stackTrace.isNotBlank()) {
                appendLine("---")
                appendLine(latest.stackTrace)
            }
        }
        clipboardManager.setText(AnnotatedString(payload))
        Toast.makeText(
            context,
            AppStrings.get("super_admin_error_copied_toast", currentLang),
            Toast.LENGTH_SHORT
        ).show()
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Privacy assurance pill
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = EmeraldSuccess.copy(alpha = if (effectiveDark) 0.14f else 0.09f),
            border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.28f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = EmeraldSuccess,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = AppStrings.get("super_admin_error_privacy_note", currentLang),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (effectiveDark) Color(0xFFA7F3D0) else EmeraldSuccess,
                    lineHeight = 15.sp
                )
            }
        }

        // Filter chips row + Clear resolved button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ErrorReportFilter.entries.forEach { filter ->
                val count = when (filter) {
                    ErrorReportFilter.ALL -> allGroups.size
                    ErrorReportFilter.OPEN -> allGroups.count { it.hasOpen }
                    ErrorReportFilter.FATAL -> allGroups.count { it.highestSeverity == ErrorReportSeverity.FATAL }
                    ErrorReportFilter.RESOLVED -> allGroups.count { !it.hasOpen }
                }
                val isSelected = selectedFilter == filter
                val accent = when (filter) {
                    ErrorReportFilter.FATAL -> RedDanger
                    ErrorReportFilter.OPEN -> AmberWarning
                    ErrorReportFilter.RESOLVED -> EmeraldSuccess
                    ErrorReportFilter.ALL -> CyanGlow
                }
                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .liquidGlassPanel(
                            shape = RoundedCornerShape(12.dp),
                            cornerRadius = 12.dp,
                            isDark = effectiveDark,
                            accent = accent,
                            isSelected = isSelected,
                            softTintWhenSelected = true
                        )
                        .clickable(role = Role.Tab) { selectedFilter = filter }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("super_admin_errors_filter_${filter.tag}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = AppStrings.get(filter.labelKey, currentLang),
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (isSelected) textPrimary else textSecondary,
                        maxLines = 1
                    )
                    if (count > 0) {
                        Surface(shape = CircleShape, color = accent.copy(alpha = if (isSelected) 0.9f else 0.22f)) {
                            Text(
                                text = if (count > 99) "99+" else "$count",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isSelected) Color.White else accent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            if (hasResolved) {
                OutlinedButton(
                    onClick = onClearResolved,
                    enabled = !isActionLoading,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, RedDanger.copy(alpha = 0.45f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RedDanger),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("super_admin_errors_clear_resolved_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = AppStrings.get("super_admin_error_clear_resolved_btn", currentLang),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        if (filteredGroups.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("super_admin_errors_empty"),
                contentAlignment = Alignment.Center
            ) {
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
                        Icon(
                            imageVector = Icons.Default.BugReport,
                            contentDescription = null,
                            tint = textSecondary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Text(
                        text = AppStrings.get("super_admin_errors_empty", currentLang),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(top = 4.dp, bottom = 4.dp + bottomClearance),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredGroups, key = { it.fingerprint }) { group ->
                    ErrorReportGroupCard(
                        group = group,
                        dateText = if (group.latest.timestampMillis > 0L) {
                            dateFormatter.format(Date(group.latest.timestampMillis))
                        } else "",
                        isActionLoading = isActionLoading,
                        currentLang = currentLang,
                        effectiveDark = effectiveDark,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        onCopyTrace = { copyTrace(group) },
                        onToggleResolved = {
                            val nextStatus = if (group.hasOpen) {
                                ErrorReportStatus.RESOLVED
                            } else {
                                ErrorReportStatus.OPEN
                            }
                            onSetGroupStatus(group.docIds, nextStatus)
                        },
                        onDelete = { onDeleteGroup(group.docIds) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ErrorReportGroupCard(
    group: ErrorReportGroup,
    dateText: String,
    isActionLoading: Boolean,
    currentLang: AppLanguage,
    effectiveDark: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    onCopyTrace: () -> Unit,
    onToggleResolved: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember(group.fingerprint) { mutableStateOf(false) }
    val latest = group.latest
    val (severityLabel, severityColor, severityIcon) = when (group.highestSeverity) {
        ErrorReportSeverity.FATAL -> Triple(
            AppStrings.get("super_admin_error_severity_fatal", currentLang),
            RedDanger,
            Icons.Default.ErrorOutline
        )
        ErrorReportSeverity.ERROR -> Triple(
            AppStrings.get("super_admin_error_severity_error", currentLang),
            AmberWarning,
            Icons.Default.BugReport
        )
        ErrorReportSeverity.WARNING -> Triple(
            AppStrings.get("super_admin_error_severity_warning", currentLang),
            CyanGlow,
            Icons.Default.WarningAmber
        )
    }
    val borderColor = if (group.hasOpen) severityColor.copy(alpha = 0.35f) else EmeraldSuccess.copy(alpha = 0.25f)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = (if (effectiveDark) Color.White else SlateTextPrimary).copy(alpha = if (effectiveDark) 0.05f else 0.04f),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("super_admin_error_card_${group.fingerprint}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top badges row: severity + occurrences + devices
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = (if (group.hasOpen) severityColor else EmeraldSuccess).copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (group.hasOpen) severityIcon else Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = if (group.hasOpen) severityColor else EmeraldSuccess,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (group.hasOpen) severityLabel else AppStrings.get("super_admin_error_filter_resolved", currentLang),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (group.hasOpen) severityColor else EmeraldSuccess,
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = textPrimary.copy(alpha = 0.10f)
                    ) {
                        Text(
                            text = "x${group.totalOccurrences}",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            color = textPrimary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = RoyalBlueAccent.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = String.format(
                                Locale.getDefault(),
                                AppStrings.get("super_admin_error_devices_fmt", currentLang),
                                group.distinctDevicesCount
                            ),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (effectiveDark) Color(0xFF93C5FD) else RoyalBlueAccent,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Error type & message
            Text(
                text = latest.errorType,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (latest.message.isNotBlank()) {
                Text(
                    text = latest.message,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = textSecondary,
                    maxLines = if (expanded) 10 else 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Meta line: screen / operation / timestamp
            val metaParts = buildList {
                if (latest.screen.isNotBlank()) add(latest.screen)
                if (latest.operation.isNotBlank()) add(latest.operation)
                if (dateText.isNotBlank()) add(dateText)
            }
            if (metaParts.isNotEmpty()) {
                Text(
                    text = metaParts.joinToString(" • "),
                    fontSize = 11.sp,
                    color = textSecondary.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val envParts = buildList {
                if (latest.appVersion.isNotBlank()) add("v${latest.appVersion}")
                if (latest.deviceModel.isNotBlank()) add(latest.deviceModel)
                if (latest.androidVersion.isNotBlank()) add(latest.androidVersion)
            }
            if (envParts.isNotEmpty()) {
                Text(
                    text = envParts.joinToString(" • "),
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = textSecondary.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Expandable sanitized stack trace
            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = textSecondary.copy(alpha = 0.16f))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = (if (effectiveDark) Color.Black else SlateTextPrimary).copy(alpha = if (effectiveDark) 0.38f else 0.06f),
                        border = BorderStroke(1.dp, textSecondary.copy(alpha = 0.2f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Stack trace (${group.fingerprint.take(8)})",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = textSecondary
                                )
                                IconButton(
                                    onClick = onCopyTrace,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("super_admin_error_copy_${group.fingerprint}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = AppStrings.get("super_admin_error_copy_trace", currentLang),
                                        tint = CyanGlow,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = latest.stackTrace.ifBlank { latest.message },
                                fontSize = 10.5.sp,
                                lineHeight = 14.sp,
                                fontFamily = FontFamily.Monospace,
                                color = textPrimary.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Actions row (all >= 48.dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { expanded = !expanded },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("super_admin_error_expand_${group.fingerprint}")
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = AppStrings.get(
                            if (expanded) "super_admin_error_details_hide" else "super_admin_error_details_show",
                            currentLang
                        ),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onToggleResolved,
                    enabled = !isActionLoading,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, (if (group.hasOpen) EmeraldSuccess else AmberWarning).copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (group.hasOpen) EmeraldSuccess else AmberWarning
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("super_admin_error_resolve_${group.fingerprint}")
                ) {
                    Icon(
                        imageVector = if (group.hasOpen) Icons.Default.CheckCircle else Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = AppStrings.get(
                            if (group.hasOpen) "super_admin_error_resolve_btn" else "super_admin_error_reopen_btn",
                            currentLang
                        ),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                IconButton(
                    onClick = onDelete,
                    enabled = !isActionLoading,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("super_admin_error_delete_${group.fingerprint}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = AppStrings.get("delete", currentLang),
                        tint = RedDanger,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
