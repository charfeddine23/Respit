package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Personnel
import com.example.data.algerianLeaveTypes
import com.example.data.algerianRanks
import com.example.data.formatLeaveType
import com.example.data.formatRank
import com.example.data.normalizeRank
import com.example.data.normalizeWilaya
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalThemePreset
import com.example.ui.theme.RoyalBlueAccent
import com.example.ui.theme.SyncDialogLiquidGlassWindow
import com.example.ui.theme.VibrantCyan
import com.example.ui.theme.liquidGlassDialogShell
import com.example.ui.theme.liquidGlassPanel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.SyncDialogSecureWindow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditPersonnelDialog(
    personnelToEdit: Personnel?,
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        fullName: String,
        fullNameLatin: String,
        rank: String,
        registrationNumber: String,
        startDateMillis: Long,
        returnDateMillis: Long,
        isReturnedToDuty: Boolean,
        leaveType: String,
        wilaya: String,
        notes: String
    ) -> Unit,
    isDarkMode: Boolean = false,
    currentLang: AppLanguage = AppLanguage.ARABIC,
    animationsEnabled: Boolean = true,
    isNoScreenshotEnabled: Boolean = false
) {
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val secondNameFocusRequester = remember { FocusRequester() }
    val regNumberFocusRequester = remember { FocusRequester() }
    val isEdit = personnelToEdit != null

    val now = remember { System.currentTimeMillis() }
    fun getOffsetMillis(baseMillis: Long, days: Int): Long {
        val c = Calendar.getInstance().apply {
            timeInMillis = baseMillis
            add(Calendar.DAY_OF_YEAR, days)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return c.timeInMillis
    }

    val hasInitialLeave = personnelToEdit != null &&
        personnelToEdit.startDateMillis > 0L &&
        personnelToEdit.returnDateMillis > 0L

    var fullName by remember { mutableStateOf(personnelToEdit?.fullName ?: "") }
    var fullNameLatin by remember { mutableStateOf(personnelToEdit?.fullNameLatin ?: "") }
    var rank by remember { mutableStateOf(personnelToEdit?.rank?.let { normalizeRank(it) } ?: algerianRanks.first()) }
    var wilaya by remember { mutableStateOf(personnelToEdit?.wilaya?.let { normalizeWilaya(it) } ?: "16 - الجزائر - Alger") }
    var regNumber by remember { mutableStateOf(personnelToEdit?.registrationNumber ?: "") }

    // Optional leave details (not forced during initial personnel creation)
    var hasLeaveDetails by remember(personnelToEdit?.id) { mutableStateOf(hasInitialLeave) }
    var startDateMillis by remember(personnelToEdit?.id) {
        mutableLongStateOf(
            if (hasInitialLeave) personnelToEdit.startDateMillis else Personnel.toStartOfDay(now)
        )
    }
    var returnDateMillis by remember(personnelToEdit?.id) {
        mutableLongStateOf(
            if (hasInitialLeave) personnelToEdit.returnDateMillis else getOffsetMillis(Personnel.toStartOfDay(now), 9)
        )
    }
    var leaveType by remember(personnelToEdit?.id) {
        mutableStateOf(
            personnelToEdit?.leaveType?.takeIf { it.isNotBlank() } ?: algerianLeaveTypes.first()
        )
    }
    var isReturnedToDuty by remember(personnelToEdit?.id) {
        mutableStateOf(personnelToEdit?.isReturnedToDuty ?: true)
    }
    var notes by remember(personnelToEdit?.id) { mutableStateOf(personnelToEdit?.notes ?: "") }

    var rankDropdownExpanded by remember { mutableStateOf(false) }
    var showWilayaPickerDialog by remember { mutableStateOf(false) }
    var showOptionalLeaveDialog by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val sdf = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val selectedWilayaEntry = remember(wilaya) { parseWilayaEntry(wilaya) }
    val totalDays = remember(startDateMillis, returnDateMillis, hasLeaveDetails) {
        if (hasLeaveDetails) Personnel.inclusiveLeaveDays(startDateMillis, returnDateMillis) else 0L
    }

    // Liquid Glass Theme Tokens (5% transparency via liquidGlassDialogShell)
    val preset = LocalThemePreset.current
    val effectiveDark = preset?.isDark ?: isDarkMode
    val primaryColor = preset?.primary ?: if (effectiveDark) CyanGlow else VibrantCyan
    val secondaryColor = preset?.secondary ?: RoyalBlueAccent
    val textPrimary = preset?.textPrimary ?: if (effectiveDark) Color.White else Color(0xFF0F172A)
    val textSecondary = preset?.textSecondary ?: if (effectiveDark) Color(0xFFCBD5E1) else Color(0xFF475569)
    val glassDividerColor = if (effectiveDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.65f)

    // Highlighted field colors
    val inputColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = textPrimary,
        unfocusedTextColor = textPrimary,
        focusedContainerColor = if (effectiveDark) Color(0xFF172736).copy(alpha = 0.96f) else Color.White.copy(alpha = 0.96f),
        unfocusedContainerColor = if (effectiveDark) Color(0xFF13222F).copy(alpha = 0.95f) else Color.White.copy(alpha = 0.95f),
        focusedBorderColor = primaryColor,
        unfocusedBorderColor = primaryColor.copy(alpha = if (effectiveDark) 0.42f else 0.34f),
        focusedLabelColor = primaryColor,
        unfocusedLabelColor = primaryColor.copy(alpha = if (effectiveDark) 0.92f else 0.88f),
        focusedPlaceholderColor = textSecondary.copy(alpha = 0.65f),
        unfocusedPlaceholderColor = textSecondary.copy(alpha = 0.65f),
        cursorColor = primaryColor
    )

    val entranceState = remember { MutableTransitionState(!animationsEnabled).apply { targetState = true } }
    val dialogLayoutDir = if (currentLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SyncDialogSecureWindow(enabled = isNoScreenshotEnabled)
        SyncDialogLiquidGlassWindow()

        CompositionLocalProvider(LocalLayoutDirection provides dialogLayoutDir) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .imePadding(),
                contentAlignment = Alignment.Center
            ) {
                AnimatedVisibility(
                    visibleState = entranceState,
                    enter = if (animationsEnabled) {
                        fadeIn(tween(200, easing = FastOutSlowInEasing)) + scaleIn(
                            initialScale = 0.93f,
                            animationSpec = spring(
                                dampingRatio = 0.78f,
                                stiffness = Spring.StiffnessMedium
                            )
                        )
                    } else EnterTransition.None,
                    exit = if (animationsEnabled) {
                        fadeOut(tween(140)) + scaleOut(targetScale = 0.95f)
                    } else ExitTransition.None
                ) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = Color.Transparent,
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .heightIn(max = 680.dp)
                            .liquidGlassDialogShell(
                                shape = RoundedCornerShape(28.dp),
                                cornerRadius = 28.dp,
                                isDark = effectiveDark,
                                primaryAccent = primaryColor,
                                secondaryAccent = secondaryColor,
                                minOpacity = 0.96f
                            )
                            .testTag("add_edit_personnel_dialog")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // 1) STICKY LIQUID GLASS HEADER
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                primaryColor.copy(alpha = if (effectiveDark) 0.22f else 0.13f),
                                                secondaryColor.copy(alpha = if (effectiveDark) 0.12f else 0.06f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                                    .padding(horizontal = 18.dp, vertical = 14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .liquidGlassPanel(
                                                    shape = RoundedCornerShape(14.dp),
                                                    cornerRadius = 14.dp,
                                                    isDark = effectiveDark,
                                                    accent = primaryColor,
                                                    secondaryAccent = secondaryColor,
                                                    isSelected = true,
                                                    softTintWhenSelected = false
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (isEdit) Icons.Default.Edit else Icons.Default.PersonAdd,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = AppStrings.get(
                                                    if (isEdit) "edit_personnel_title" else "add_personnel_title",
                                                    currentLang
                                                ),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Black,
                                                color = textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = AppStrings.get(
                                                    if (isEdit) "edit_personnel_sub" else "add_personnel_sub",
                                                    currentLang
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 11.sp,
                                                color = textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Surface(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onDismiss()
                                        },
                                        shape = CircleShape,
                                        color = Color.Transparent,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .liquidGlassPanel(
                                                shape = CircleShape,
                                                cornerRadius = 24.dp,
                                                isDark = effectiveDark,
                                                accent = primaryColor,
                                                secondaryAccent = secondaryColor
                                            )
                                            .testTag("add_edit_close_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = AppStrings.get("cancel", currentLang),
                                                tint = textSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = glassDividerColor, thickness = 1.dp)

                            // 2) SCROLLABLE STRUCTURED FORM CONTENT
                            Column(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .testTag("dialog_form_scroll")
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                // Animated Validation Error Banner
                                AnimatedVisibility(
                                    visible = errorMessage != null,
                                    enter = if (animationsEnabled) {
                                        expandVertically(
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = 380f,
                                                visibilityThreshold = IntSize.VisibilityThreshold
                                            )
                                        ) + fadeIn(tween(200))
                                    } else EnterTransition.None,
                                    exit = if (animationsEnabled) {
                                        shrinkVertically(
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = 440f,
                                                visibilityThreshold = IntSize.VisibilityThreshold
                                            )
                                        ) + fadeOut(tween(140))
                                    } else ExitTransition.None
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ErrorOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = errorMessage.orEmpty(),
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                // SECTION CARD 1: Identity & Military Profile
                                AddEditIdentitySectionCard(
                                    fullName = fullName,
                                    onFullNameChange = {
                                        fullName = it
                                        errorMessage = null
                                    },
                                    fullNameLatin = fullNameLatin,
                                    onFullNameLatinChange = {
                                        fullNameLatin = it
                                        errorMessage = null
                                    },
                                    rank = rank,
                                    onRankChange = { rank = it },
                                    rankDropdownExpanded = rankDropdownExpanded,
                                    onRankDropdownExpandedChange = { rankDropdownExpanded = it },
                                    regNumber = regNumber,
                                    onRegNumberChange = {
                                        regNumber = it
                                        errorMessage = null
                                    },
                                    selectedWilayaEntry = selectedWilayaEntry,
                                    showWilayaPickerDialog = showWilayaPickerDialog,
                                    onOpenWilayaPicker = { showWilayaPickerDialog = true },
                                    secondNameFocusRequester = secondNameFocusRequester,
                                    regNumberFocusRequester = regNumberFocusRequester,
                                    focusManager = focusManager,
                                    haptic = haptic,
                                    primaryColor = primaryColor,
                                    secondaryColor = secondaryColor,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    effectiveDark = effectiveDark,
                                    inputColors = inputColors,
                                    currentLang = currentLang
                                )

                                // OPTIONAL LEAVE ENTRY BUTTON CARD ("إضافة إجازة / عطلة")
                                AddEditOptionalLeaveCard(
                                    hasLeaveDetails = hasLeaveDetails,
                                    leaveType = leaveType,
                                    totalDays = totalDays,
                                    startDateMillis = startDateMillis,
                                    returnDateMillis = returnDateMillis,
                                    sdf = sdf,
                                    onOpenLeaveDialog = { showOptionalLeaveDialog = true },
                                    onClearLeave = {
                                        hasLeaveDetails = false
                                        if (!isEdit) isReturnedToDuty = true
                                    },
                                    haptic = haptic,
                                    primaryColor = primaryColor,
                                    secondaryColor = secondaryColor,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    effectiveDark = effectiveDark,
                                    currentLang = currentLang
                                )

                                // SECTION CARD 2: Current Duty Status & Notes
                                AddEditDutyStatusAndNotesCard(
                                    isReturnedToDuty = isReturnedToDuty,
                                    onIsReturnedToDutyChange = { isReturnedToDuty = it },
                                    notes = notes,
                                    onNotesChange = { notes = it },
                                    haptic = haptic,
                                    primaryColor = primaryColor,
                                    textPrimary = textPrimary,
                                    effectiveDark = effectiveDark,
                                    animationsEnabled = animationsEnabled,
                                    inputColors = inputColors,
                                    currentLang = currentLang
                                )
                            }

                            HorizontalDivider(color = glassDividerColor, thickness = 1.dp)

                            // 3) STICKY LIQUID GLASS ACTION FOOTER (Always reachable 48dp buttons)
                            val saveInteraction = remember { MutableInteractionSource() }
                            val savePressed by saveInteraction.collectIsPressedAsState()
                            val saveScale by animateFloatAsState(
                                targetValue = if (savePressed) 0.97f else 1f,
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                                label = "saveBtnScale"
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = {
                                        if ((fullName.isBlank() && fullNameLatin.isBlank()) || regNumber.isBlank()) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            errorMessage = AppStrings.get("fill_required", currentLang)
                                            return@Surface
                                        }
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSave(
                                            personnelToEdit?.id ?: 0L,
                                            fullName.trim(),
                                            fullNameLatin.trim(),
                                            rank,
                                            regNumber.trim(),
                                            if (hasLeaveDetails) startDateMillis else 0L,
                                            if (hasLeaveDetails) returnDateMillis else 0L,
                                            if (hasLeaveDetails) isReturnedToDuty else true,
                                            if (hasLeaveDetails) leaveType else "",
                                            wilaya,
                                            notes.trim()
                                        )
                                    },
                                    interactionSource = saveInteraction,
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.Transparent,
                                    modifier = Modifier
                                        .weight(1.4f)
                                        .height(48.dp)
                                        .graphicsLayer {
                                            if (animationsEnabled) {
                                                scaleX = saveScale
                                                scaleY = saveScale
                                            }
                                        }
                                        .shadow(
                                            elevation = 8.dp,
                                            shape = RoundedCornerShape(16.dp),
                                            ambientColor = primaryColor.copy(alpha = 0.35f),
                                            spotColor = secondaryColor.copy(alpha = 0.35f)
                                        )
                                        .liquidGlassPanel(
                                            shape = RoundedCornerShape(16.dp),
                                            cornerRadius = 16.dp,
                                            isDark = effectiveDark,
                                            accent = primaryColor,
                                            secondaryAccent = secondaryColor,
                                            isSelected = true,
                                            softTintWhenSelected = false
                                        )
                                        .testTag("save_personnel_button")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 14.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = AppStrings.get(if (isEdit) "save_changes" else "save", currentLang),
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 13.5.sp,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Surface(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.Transparent,
                                    modifier = Modifier
                                        .weight(0.8f)
                                        .height(48.dp)
                                        .liquidGlassPanel(
                                            shape = RoundedCornerShape(16.dp),
                                            cornerRadius = 16.dp,
                                            isDark = effectiveDark,
                                            accent = primaryColor,
                                            secondaryAccent = secondaryColor
                                        )
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                        Text(
                                            text = AppStrings.get("cancel", currentLang),
                                            color = textSecondary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            maxLines = 1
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

    // Secondary Window 1: Luxury Wilaya Picker (Search by Number 01-69 or Arabic/Latin Name)
    if (showWilayaPickerDialog) {
        LuxuryWilayaPickerDialog(
            selectedWilaya = wilaya,
            onSelectWilaya = { chosen ->
                wilaya = chosen
                showWilayaPickerDialog = false
            },
            onDismiss = { showWilayaPickerDialog = false },
            effectiveDark = effectiveDark,
            primaryColor = primaryColor,
            secondaryColor = secondaryColor,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            inputColors = inputColors,
            currentLang = currentLang,
            animationsEnabled = animationsEnabled,
            isNoScreenshotEnabled = isNoScreenshotEnabled
        )
    }

    // Secondary Window 2: Optional Leave Type & Schedule Dialog ("إضافة إجازة / عطلة")
    if (showOptionalLeaveDialog) {
        OptionalLeaveEditorDialog(
            initialLeaveType = leaveType,
            initialStartMillis = startDateMillis,
            initialReturnMillis = returnDateMillis,
            hasExistingLeave = hasLeaveDetails,
            onConfirmLeave = { chosenType, chosenStart, chosenReturn ->
                val wasWithoutLeave = !hasLeaveDetails
                leaveType = chosenType
                startDateMillis = chosenStart
                returnDateMillis = chosenReturn
                hasLeaveDetails = true
                if (!isEdit || wasWithoutLeave) {
                    isReturnedToDuty = false
                }
                showOptionalLeaveDialog = false
            },
            onRemoveLeave = {
                hasLeaveDetails = false
                if (!isEdit || !hasInitialLeave) {
                    isReturnedToDuty = true
                }
                showOptionalLeaveDialog = false
            },
            onDismiss = { showOptionalLeaveDialog = false },
            effectiveDark = effectiveDark,
            primaryColor = primaryColor,
            secondaryColor = secondaryColor,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            currentLang = currentLang,
            animationsEnabled = animationsEnabled,
            isNoScreenshotEnabled = isNoScreenshotEnabled
        )
    }
}
