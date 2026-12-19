package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.WorkspaceMember
import com.example.cloud.WorkspaceMemberStatus
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralRedAccent
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RedDanger
import com.example.ui.theme.liquidGlass
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Date

internal enum class MemberFilterOption {
    ALL,
    APPROVED,
    REVOKED
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WorkspaceMembersListPage(
    managedMembers: List<WorkspaceMember>,
    allPersonnel: List<Personnel>,
    isLoading: Boolean,
    currentLang: AppLanguage,
    isDark: Boolean,
    accentCyan: Color,
    textPrimary: Color,
    textSecondary: Color,
    dateFormatter: SimpleDateFormat,
    onBack: () -> Unit,
    onApproveMember: (String) -> Unit,
    onRevokeMember: (String) -> Unit,
    onOpenBindPersonnel: (WorkspaceMember) -> Unit,
    onRequestDeleteMember: (WorkspaceMember) -> Unit
) {
    var memberSearchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(MemberFilterOption.ALL) }

    val hasRevokedMembers = remember(managedMembers) {
        managedMembers.any { it.status == WorkspaceMemberStatus.REVOKED }
    }
    val hasApprovedMembers = remember(managedMembers) {
        managedMembers.any { it.status == WorkspaceMemberStatus.APPROVED }
    }
    val filteredManagedMembers = remember(managedMembers, memberSearchQuery, selectedFilter) {
        val query = memberSearchQuery.trim()
        managedMembers.filter { member ->
            val matchesFilter = when (selectedFilter) {
                MemberFilterOption.ALL -> true
                MemberFilterOption.APPROVED -> member.status == WorkspaceMemberStatus.APPROVED
                MemberFilterOption.REVOKED -> member.status == WorkspaceMemberStatus.REVOKED
            }
            val matchesQuery = query.isEmpty() ||
                member.displayName.contains(query, ignoreCase = true) ||
                member.email.contains(query, ignoreCase = true) ||
                member.deviceInfo.contains(query, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("workspace_subpage_members"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        WorkspaceSubPageTopBar(
            title = AppStrings.get("workspace_members_section", currentLang),
            icon = Icons.Default.Group,
            accentColor = EmeraldSuccess,
            isDark = isDark,
            textPrimary = textPrimary,
            currentLang = currentLang,
            badgeText = "${managedMembers.size}",
            badgeColor = EmeraldSuccess,
            onBack = onBack
        )

        if (managedMembers.isNotEmpty()) {
            OutlinedTextField(
                value = memberSearchQuery,
                onValueChange = { memberSearchQuery = it },
                placeholder = {
                    Text(
                        text = AppStrings.get("workspace_members_search_hint", currentLang),
                        fontSize = 12.5.sp,
                        color = textSecondary
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = if (memberSearchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { memberSearchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = AppStrings.get("cancel", currentLang),
                                tint = textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentCyan.copy(alpha = 0.65f),
                    unfocusedBorderColor = textSecondary.copy(alpha = 0.22f),
                    focusedTextColor = textPrimary,
                    unfocusedTextColor = textPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("workspace_members_search_field")
            )
        }

        if (hasApprovedMembers && hasRevokedMembers) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val filterOptions = listOf(
                    Triple(MemberFilterOption.ALL, "workspace_filter_all", "workspace_filter_all"),
                    Triple(MemberFilterOption.APPROVED, "workspace_member_status_approved", "workspace_filter_approved"),
                    Triple(MemberFilterOption.REVOKED, "workspace_member_status_revoked", "workspace_filter_revoked")
                )
                filterOptions.forEach { (option, stringKey, tag) ->
                    val isSelected = selectedFilter == option
                    val tint = when (option) {
                        MemberFilterOption.ALL -> accentCyan
                        MemberFilterOption.APPROVED -> EmeraldSuccess
                        MemberFilterOption.REVOKED -> RedDanger
                    }
                    Surface(
                        onClick = { selectedFilter = option },
                        shape = CircleShape,
                        color = if (isSelected) tint.copy(alpha = 0.18f) else textSecondary.copy(alpha = 0.08f),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag(tag)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = AppStrings.get(stringKey, currentLang),
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) tint else textSecondary
                            )
                        }
                    }
                }
            }
        }

        if (managedMembers.isEmpty()) {
            WorkspaceEmptyGlassCard(
                message = AppStrings.get("workspace_members_empty", currentLang),
                isDark = isDark,
                textSecondary = textSecondary,
                testTag = "workspace_members_empty"
            )
        } else if (filteredManagedMembers.isEmpty()) {
            WorkspaceEmptyGlassCard(
                message = AppStrings.get("workspace_no_matching_members", currentLang),
                isDark = isDark,
                textSecondary = textSecondary,
                testTag = "workspace_members_no_match"
            )
        } else {
            filteredManagedMembers.forEach { member ->
                WorkspaceMemberLuxuryCard(
                    member = member,
                    allPersonnel = allPersonnel,
                    isLoading = isLoading,
                    currentLang = currentLang,
                    isDark = isDark,
                    accentColor = accentCyan,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    dateFormatter = dateFormatter,
                    onApprove = { onApproveMember(member.memberUid) },
                    onToggleRevoke = {
                        if (member.status == WorkspaceMemberStatus.REVOKED) {
                            onApproveMember(member.memberUid)
                        } else {
                            onRevokeMember(member.memberUid)
                        }
                    },
                    onAssignPersonnel = { onOpenBindPersonnel(member) },
                    onDelete = { onRequestDeleteMember(member) }
                )
            }
        }
    }
}

@Composable
internal fun WorkspacePendingRequestsPage(
    pendingMembers: List<WorkspaceMember>,
    allPersonnel: List<Personnel>,
    isLoading: Boolean,
    currentLang: AppLanguage,
    isDark: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    dateFormatter: SimpleDateFormat,
    onBack: () -> Unit,
    onApproveMember: (String) -> Unit,
    onRevokeMember: (String) -> Unit,
    onOpenBindPersonnel: (WorkspaceMember) -> Unit,
    onRequestDeleteMember: (WorkspaceMember) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("workspace_subpage_pending"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        WorkspaceSubPageTopBar(
            title = AppStrings.get("workspace_pending_section", currentLang),
            icon = Icons.Default.HourglassTop,
            accentColor = AmberWarning,
            isDark = isDark,
            textPrimary = textPrimary,
            currentLang = currentLang,
            badgeText = if (pendingMembers.isNotEmpty()) "${pendingMembers.size}" else null,
            badgeColor = AmberWarning,
            onBack = onBack
        )

        if (pendingMembers.isEmpty()) {
            WorkspaceEmptyGlassCard(
                message = AppStrings.get("workspace_pending_empty", currentLang),
                isDark = isDark,
                textSecondary = textSecondary,
                testTag = "workspace_pending_empty",
                icon = Icons.Default.HourglassTop,
                iconTint = AmberWarning
            )
        } else {
            pendingMembers.forEach { member ->
                WorkspaceMemberLuxuryCard(
                    member = member,
                    allPersonnel = allPersonnel,
                    isLoading = isLoading,
                    currentLang = currentLang,
                    isDark = isDark,
                    accentColor = AmberWarning,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    dateFormatter = dateFormatter,
                    onApprove = { onApproveMember(member.memberUid) },
                    onToggleRevoke = { onRevokeMember(member.memberUid) },
                    onAssignPersonnel = { onOpenBindPersonnel(member) },
                    onDelete = { onRequestDeleteMember(member) }
                )
            }
        }
    }
}

@Composable
internal fun WorkspaceBindPersonnelPage(
    member: WorkspaceMember,
    allPersonnel: List<Personnel>,
    excludedPersonnelIds: Set<Long> = emptySet(),
    currentLang: AppLanguage,
    isDark: Boolean,
    accentCyan: Color,
    textPrimary: Color,
    textSecondary: Color,
    onBack: () -> Unit,
    onSelectPersonnel: (Long) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val activePersonnel = remember(allPersonnel, excludedPersonnelIds, searchQuery) {
        val q = searchQuery.trim()
        allPersonnel
            .filter { !it.isDeleted && it.id !in excludedPersonnelIds }
            .sortedBy { it.fullName }
            .filter { person ->
                q.isEmpty() ||
                    person.fullName.contains(q, ignoreCase = true) ||
                    person.getLocalizedName(currentLang).contains(q, ignoreCase = true) ||
                    person.registrationNumber.contains(q, ignoreCase = true) ||
                    formatRank(person.rank, currentLang).contains(q, ignoreCase = true)
            }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("workspace_subpage_bind_persona"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        WorkspaceSubPageTopBar(
            title = AppStrings.get("workspace_assign_dialog_title", currentLang),
            icon = Icons.Default.Person,
            accentColor = accentCyan,
            isDark = isDark,
            textPrimary = textPrimary,
            currentLang = currentLang,
            onBack = onBack
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(
                    shape = RoundedCornerShape(18.dp),
                    elevation = 4.dp,
                    isDark = isDark,
                    cornerRadius = 18.dp
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(accentCyan.copy(alpha = if (isDark) 0.20f else 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = accentCyan,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = member.displayName.ifBlank { member.email.substringBefore('@') },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (member.email.isNotBlank()) {
                        Text(
                            text = member.email,
                            fontSize = 11.5.sp,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (member.boundPersonnelId > 0L) {
            Surface(
                onClick = { onSelectPersonnel(0L) },
                shape = RoundedCornerShape(16.dp),
                color = AmberWarning.copy(alpha = if (isDark) 0.14f else 0.08f),
                border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 50.dp)
                    .testTag("workspace_unbind_persona_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.LinkOff,
                        contentDescription = null,
                        tint = AmberWarning,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = AppStrings.get("workspace_unbind_persona_btn", currentLang),
                        color = AmberWarning,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(
                    text = AppStrings.get("workspace_bind_search_hint", currentLang),
                    fontSize = 12.5.sp,
                    color = textSecondary
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            },
            trailingIcon = if (searchQuery.isNotEmpty()) {
                {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = AppStrings.get("cancel", currentLang),
                            tint = textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accentCyan.copy(alpha = 0.65f),
                unfocusedBorderColor = textSecondary.copy(alpha = 0.22f),
                focusedTextColor = textPrimary,
                unfocusedTextColor = textPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("workspace_bind_search_field")
        )

        activePersonnel.forEach { person ->
            val selected = member.boundPersonnelId == person.id
            Surface(
                onClick = { onSelectPersonnel(person.id) },
                shape = RoundedCornerShape(16.dp),
                color = if (selected) accentCyan.copy(alpha = 0.16f) else accentCyan.copy(alpha = 0.05f),
                border = BorderStroke(
                    1.dp,
                    if (selected) accentCyan else textSecondary.copy(alpha = 0.22f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .testTag("workspace_bind_option_${person.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = person.getLocalizedName(currentLang),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = textPrimary
                        )
                        Text(
                            text = "${formatRank(person.rank, currentLang)} • ${person.registrationNumber}",
                            fontSize = 11.5.sp,
                            color = textSecondary
                        )
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = EmeraldSuccess
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkspaceEmptyGlassCard(
    message: String,
    isDark: Boolean,
    textSecondary: Color,
    testTag: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    iconTint: Color = textSecondary
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = RoundedCornerShape(22.dp),
                elevation = 4.dp,
                isDark = isDark,
                cornerRadius = 22.dp
            )
            .padding(24.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(iconTint.copy(alpha = if (isDark) 0.18f else 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Text(
                text = message,
                fontSize = 13.sp,
                color = textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
internal fun WorkspaceMemberLuxuryCard(
    member: WorkspaceMember,
    allPersonnel: List<Personnel>,
    isLoading: Boolean,
    currentLang: AppLanguage,
    isDark: Boolean,
    accentColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    dateFormatter: SimpleDateFormat,
    onApprove: () -> Unit,
    onToggleRevoke: () -> Unit,
    onAssignPersonnel: () -> Unit,
    onDelete: () -> Unit
) {
    val statusTint = when (member.status) {
        WorkspaceMemberStatus.APPROVED -> EmeraldSuccess
        WorkspaceMemberStatus.PENDING -> AmberWarning
        WorkspaceMemberStatus.REVOKED -> RedDanger
    }
    val statusText = AppStrings.get(
        when (member.status) {
            WorkspaceMemberStatus.APPROVED -> "workspace_member_status_approved"
            WorkspaceMemberStatus.PENDING -> "workspace_member_status_pending"
            WorkspaceMemberStatus.REVOKED -> "workspace_member_status_revoked"
        },
        currentLang
    )
    val boundPerson = remember(member.boundPersonnelId, allPersonnel) {
        if (member.boundPersonnelId > 0L) {
            allPersonnel.firstOrNull { it.id == member.boundPersonnelId }
        } else null
    }
    val displayTitle = member.displayName.ifBlank { member.email.substringBefore('@') }
    val initials = remember(displayTitle) {
        val parts = displayTitle.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        when {
            parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
            parts.isNotEmpty() -> parts[0].take(2).uppercase()
            else -> "?"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(
                shape = RoundedCornerShape(22.dp),
                elevation = 4.dp,
                isDark = isDark,
                cornerRadius = 22.dp
            )
            .testTag("workspace_member_card_${member.memberUid}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(statusTint.copy(alpha = if (isDark) 0.20f else 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials,
                            color = statusTint,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayTitle,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = member.email.ifBlank { member.memberUid },
                            fontSize = 11.5.sp,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = statusTint.copy(alpha = if (isDark) 0.20f else 0.12f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(statusTint)
                        )
                        Text(
                            text = statusText,
                            color = statusTint,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (member.deviceInfo.isNotBlank() || member.lastActiveAtMillis > 0L) {
                val metaParts = buildList {
                    if (member.deviceInfo.isNotBlank()) add(member.deviceInfo)
                    if (member.lastActiveAtMillis > 0L) {
                        add("${AppStrings.get("workspace_last_active", currentLang)} ${dateFormatter.format(Date(member.lastActiveAtMillis))}")
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Devices,
                        contentDescription = null,
                        tint = textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = metaParts.joinToString("  •  "),
                        fontSize = 11.sp,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                onClick = { if (!isLoading) onAssignPersonnel() },
                shape = RoundedCornerShape(14.dp),
                color = accentColor.copy(alpha = if (isDark) 0.12f else 0.08f),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("workspace_bind_persona_${member.memberUid}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (boundPerson != null) Icons.Default.Lock else Icons.Default.Person,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = if (boundPerson != null) {
                            "${formatRank(boundPerson.rank, currentLang)} / ${boundPerson.getLocalizedName(currentLang)}"
                        } else {
                            AppStrings.get("workspace_member_unbound_label", currentLang)
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (boundPerson != null) textPrimary else textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = AppStrings.get("workspace_assign_btn", currentLang),
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (member.status == WorkspaceMemberStatus.PENDING) {
                    Button(
                        onClick = onApprove,
                        enabled = !isLoading,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("workspace_approve_member_${member.memberUid}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = contrastOnAccent(EmeraldSuccess),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = AppStrings.get("workspace_approve_btn", currentLang),
                            color = contrastOnAccent(EmeraldSuccess),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        onClick = { if (!isLoading) onToggleRevoke() },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(14.dp),
                        color = RedDanger.copy(alpha = if (isDark) 0.16f else 0.10f),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("workspace_reject_member_${member.memberUid}")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = null,
                                tint = RedDanger,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = AppStrings.get("workspace_revoke_btn", currentLang),
                                color = RedDanger,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else {
                    val isRevoked = member.status == WorkspaceMemberStatus.REVOKED
                    val actionTint = if (isRevoked) EmeraldSuccess else CoralRedAccent
                    Surface(
                        onClick = { if (!isLoading) onToggleRevoke() },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(14.dp),
                        color = actionTint.copy(alpha = if (isDark) 0.14f else 0.09f),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("workspace_toggle_revoke_${member.memberUid}")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Icon(
                                imageVector = if (isRevoked) Icons.Default.Check else Icons.Default.Block,
                                contentDescription = null,
                                tint = actionTint,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = AppStrings.get(
                                    if (isRevoked) "workspace_restore_btn" else "workspace_revoke_btn",
                                    currentLang
                                ),
                                color = actionTint,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Surface(
                        onClick = { if (!isLoading) onDelete() },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(14.dp),
                        color = CoralRedAccent.copy(alpha = if (isDark) 0.14f else 0.09f),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("workspace_delete_member_${member.memberUid}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = AppStrings.get("delete", currentLang),
                                tint = CoralRedAccent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
