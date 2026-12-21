package com.example.ui

import android.content.Context
import android.widget.Toast
import androidx.lifecycle.viewModelScope
import com.example.data.PermanenceAssignment
import com.example.data.PermanenceScheduler
import com.example.data.Personnel
import com.example.util.AppStrings
import com.example.util.PdfExporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Calendar

/**
 * Reassigns a single regular weekday (Sun-Wed) OR an entire Thu-Fri-Sat weekend block
 * as one unified unit to [newPersonnelId], then automatically reprograms subsequent
 * unlocked weekdays across the current month AND the next month(s) starting from [newPersonnelId]'s
 * place in [permanenceCustomOrderIds], strictly WITHOUT altering:
 * - Existing weekend blocks
 * - Custom personnel order
 * - Any locked days (`isLocked == true`)
 */
internal fun PersonnelViewModel.assignPermanenceDayOrWeekendImpl(
    dayOfMonth: Int,
    newPersonnelId: Long,
    lockAfterAssign: Boolean = true
) {
    val yearMonth = selectedPermanenceYearMonth.value
    val todayStart = dayRefreshTrigger.value
    if (isReadOnlyUser || isPermanenceMonthSealedOrBeforeStart(yearMonth, todayStart)) return
    val orderSnapshot = permanenceCustomOrderIds.value
    viewModelScope.launch {
        val modified = withContext(Dispatchers.IO) {
            permanenceSyncMutex.withLock {
                sealCompletedPastMonthsUnlockedSync(todayStart)
                val personnelSnapshot = repository.allPersonnel.first()
                val leavesSnapshot = repository.allLeaves.first()

                if (repository.getPermanenceForMonthOnce(yearMonth).isEmpty()) {
                    ensureChainGeneratedThroughUnlockedSync(
                        targetYearMonth = yearMonth,
                        todayMillisSnapshot = todayStart,
                        personnelSnapshotOverride = personnelSnapshot,
                        leavesSnapshotOverride = leavesSnapshot,
                        orderSnapshotOverride = orderSnapshot
                    )
                }

                var allRows = repository.getAllPermanenceOnce()
                val existing = allRows.filter { it.yearMonth == yearMonth }.toMutableList()
                val target = existing.firstOrNull { it.dayOfMonth == dayOfMonth }
                val targetArchived = if (target != null) {
                    PermanenceScheduler.isArchivedAssignment(target, todayStart) || (
                        target.isWeekendDay && target.weekendGroupId.isNotBlank() &&
                            allRows.any {
                                it.weekendGroupId == target.weekendGroupId &&
                                    PermanenceScheduler.isArchivedAssignment(it, todayStart)
                            }
                        )
                } else {
                    val (yCheck, mCheck) = PermanenceScheduler.parseYearMonth(yearMonth)
                    val calCheck = Calendar.getInstance().apply {
                        set(Calendar.YEAR, yCheck)
                        set(Calendar.MONTH, mCheck)
                        set(Calendar.DAY_OF_MONTH, dayOfMonth)
                    }
                    val dMillisCheck = Personnel.toStartOfDay(calCheck.timeInMillis)
                    val isWkCheck = PermanenceScheduler.isWeekendDayOfWeek(calCheck.get(Calendar.DAY_OF_WEEK))
                    PermanenceScheduler.isArchivedDay(dMillisCheck, isWkCheck, todayStart)
                }
                val targetLocked = target != null && (
                    target.isLocked || (
                        target.isWeekendDay && target.weekendGroupId.isNotBlank() &&
                            allRows.any { it.weekendGroupId == target.weekendGroupId && it.isLocked }
                        )
                    )
                if (targetArchived || targetLocked) {
                    return@withLock false
                }
                val now = System.currentTimeMillis()
                var editedBlockEndDay = dayOfMonth
                var anchorEditedWeekday: Int? = dayOfMonth

                if (target != null) {
                    if (target.isWeekendDay && target.weekendGroupId.isNotBlank()) {
                        val groupId = target.weekendGroupId
                        anchorEditedWeekday = null
                        editedBlockEndDay = existing
                            .filter { it.weekendGroupId == groupId }
                            .maxOfOrNull { it.dayOfMonth }
                            ?: dayOfMonth
                        val affectedMonths = allRows
                            .filter { it.weekendGroupId == groupId }
                            .map { it.yearMonth }
                            .plus(yearMonth)
                            .distinct()
                        for (ym in affectedMonths) {
                            if (isPermanenceMonthSealedOrBeforeStart(ym, todayStart)) continue
                            val ymRows = allRows.filter { it.yearMonth == ym }
                            val updatedYm = ymRows.map { row ->
                                if (row.weekendGroupId == groupId &&
                                    !row.isLocked &&
                                    !PermanenceScheduler.isArchivedAssignment(row, todayStart)
                                ) {
                                    row.copy(
                                        personnelId = newPersonnelId,
                                        isLocked = lockAfterAssign,
                                        updatedAtMillis = now
                                    )
                                } else row
                            }
                            repository.replaceMonthPermanence(ym, updatedYm)
                            allRows = allRows.filter { it.yearMonth != ym } + updatedYm
                        }
                    } else {
                        anchorEditedWeekday = dayOfMonth
                        editedBlockEndDay = dayOfMonth
                        val updated = existing.map { row ->
                            if (row.dayOfMonth == dayOfMonth &&
                                !row.isLocked &&
                                !PermanenceScheduler.isArchivedAssignment(row, todayStart)
                            ) {
                                row.copy(
                                    personnelId = newPersonnelId,
                                    isLocked = lockAfterAssign,
                                    updatedAtMillis = now
                                )
                            } else row
                        }
                        repository.replaceMonthPermanence(yearMonth, updated)
                        allRows = allRows.filter { it.yearMonth != yearMonth } + updated
                    }
                } else {
                    val (y, m) = PermanenceScheduler.parseYearMonth(yearMonth)
                    val cal = Calendar.getInstance().apply {
                        set(Calendar.YEAR, y)
                        set(Calendar.MONTH, m)
                        set(Calendar.DAY_OF_MONTH, dayOfMonth)
                    }
                    val dMillis = Personnel.toStartOfDay(cal.timeInMillis)
                    val dow = cal.get(Calendar.DAY_OF_WEEK)
                    val isWk = PermanenceScheduler.isWeekendDayOfWeek(dow)
                    val wkGroup = if (isWk) PermanenceScheduler.computeWeekendGroupId(dMillis) else ""
                    anchorEditedWeekday = if (isWk) null else dayOfMonth
                    editedBlockEndDay = dayOfMonth
                    existing += PermanenceAssignment(
                        yearMonth = yearMonth,
                        dayOfMonth = dayOfMonth,
                        dateMillis = dMillis,
                        dayOfWeek = dow,
                        isWeekendDay = isWk,
                        weekendGroupId = wkGroup,
                        personnelId = newPersonnelId,
                        isLocked = lockAfterAssign,
                        updatedAtMillis = now
                    )
                    val sorted = existing.sortedBy { it.dayOfMonth }
                    repository.replaceMonthPermanence(yearMonth, sorted)
                    allRows = allRows.filter { it.yearMonth != yearMonth } + sorted
                }

                // Automatically reprogram remaining unlocked weekdays in this month & next month(s)
                val nextMonth = PermanenceScheduler.shiftYearMonth(yearMonth, 1)
                val futureTargets = (allRows.map { it.yearMonth } + listOf(nextMonth))
                    .distinct()
                    .filter { ym ->
                        PermanenceScheduler.compareYearMonths(ym, yearMonth) > 0 &&
                            !PermanenceScheduler.isArchivedMonth(ym, todayStart)
                    }
                    .sortedWith { a, b -> PermanenceScheduler.compareYearMonths(a, b) }

                val reprogrammed = PermanenceScheduler.reprogramFromManualEdit(
                    editedYearMonth = yearMonth,
                    editedBlockEndDay = editedBlockEndDay,
                    anchorEditedWeekday = anchorEditedWeekday,
                    allPersonnel = personnelSnapshot,
                    allLeaves = leavesSnapshot,
                    historicalAssignments = allRows,
                    targetFutureMonths = futureTargets,
                    todayMillis = todayStart,
                    customOrderIds = orderSnapshot
                )
                for (update in reprogrammed) {
                    if (!isPermanenceMonthSealedOrBeforeStart(update.yearMonth, todayStart)) {
                        repository.replaceMonthPermanence(update.yearMonth, update.assignments)
                    }
                }

                lastSyncedPermanenceInputSignature = buildPermanenceInputSignature(
                    personnelSnapshot,
                    leavesSnapshot,
                    orderSnapshot,
                    todayStart
                )
                true
            }
        }
        if (modified) {
            notifyLocalPermanenceModified(immediate = true)
        }
    }
}

/**
 * Swaps two regular weekdays (Sun-Wed) between their assigned personnel.
 * Enforces: "لكن في ايام نهاية الاسبوع لاتعكس بين الافراد ابدا" — rejects swaps touching any weekend day,
 * and rejects any modification to archived past months.
 */
internal fun PersonnelViewModel.swapPermanenceWeekdaysImpl(
    dayA: Int,
    dayB: Int,
    onResult: ((Boolean, String) -> Unit)? = null
) {
    val lang = currentLanguage.value
    val yearMonth = selectedPermanenceYearMonth.value
    val todayStart = dayRefreshTrigger.value
    if (isReadOnlyUser) {
        onResult?.invoke(false, AppStrings.get("role_readonly_notice", lang))
        return
    }
    if (isPermanenceMonthSealedOrBeforeStart(yearMonth, todayStart)) {
        onResult?.invoke(false, AppStrings.get("permanence_archived_readonly", lang))
        return
    }
    if (dayA == dayB) {
        onResult?.invoke(false, AppStrings.get("permanence_swap_same_day", lang))
        return
    }
    viewModelScope.launch {
        val res = withContext(Dispatchers.IO) {
            permanenceSyncMutex.withLock {
                val existing = repository.getPermanenceForMonthOnce(yearMonth)
                val rowA = existing.firstOrNull { it.dayOfMonth == dayA }
                val rowB = existing.firstOrNull { it.dayOfMonth == dayB }
                if (rowA == null || rowB == null) {
                    return@withLock false to AppStrings.get("permanence_swap_unavailable", lang)
                }
                if (PermanenceScheduler.isArchivedAssignment(rowA, todayStart) ||
                    PermanenceScheduler.isArchivedAssignment(rowB, todayStart)
                ) {
                    return@withLock false to AppStrings.get("permanence_archived_readonly", lang)
                }
                if (rowA.isWeekendDay || rowB.isWeekendDay) {
                    return@withLock false to AppStrings.get("permanence_weekend_no_swap", lang)
                }
                if (rowA.isLocked || rowB.isLocked) {
                    return@withLock false to AppStrings.get("permanence_locked_no_swap", lang)
                }
                if (rowA.personnelId == rowB.personnelId) {
                    return@withLock false to AppStrings.get("permanence_swap_same_person", lang)
                }
                val now = System.currentTimeMillis()
                val updated = existing.map { row ->
                    when (row.dayOfMonth) {
                        dayA -> row.copy(personnelId = rowB.personnelId, isLocked = true, updatedAtMillis = now)
                        dayB -> row.copy(personnelId = rowA.personnelId, isLocked = true, updatedAtMillis = now)
                        else -> row
                    }
                }
                repository.replaceMonthPermanence(yearMonth, updated)
                true to AppStrings.get("permanence_swap_success", lang)
            }
        }
        onResult?.invoke(res.first, res.second)
        if (res.first) {
            notifyLocalPermanenceModified(immediate = true)
        }
    }
}

internal fun PersonnelViewModel.togglePermanenceLockImpl(dayOfMonth: Int) {
    val yearMonth = selectedPermanenceYearMonth.value
    val todayStart = dayRefreshTrigger.value
    if (isReadOnlyUser || isPermanenceMonthSealedOrBeforeStart(yearMonth, todayStart)) return
    val orderSnapshot = permanenceCustomOrderIds.value
    viewModelScope.launch {
        val toggled = withContext(Dispatchers.IO) {
            permanenceSyncMutex.withLock {
                val allRows = repository.getAllPermanenceOnce()
                val existing = allRows.filter { it.yearMonth == yearMonth }
                val target = existing.firstOrNull { it.dayOfMonth == dayOfMonth } ?: return@withLock false
                if (PermanenceScheduler.isArchivedAssignment(target, todayStart)) {
                    return@withLock false
                }
                val nextLock = !target.isLocked
                val now = System.currentTimeMillis()
                if (target.isWeekendDay && target.weekendGroupId.isNotBlank()) {
                    val groupId = target.weekendGroupId
                    if (allRows.any {
                            it.weekendGroupId == groupId &&
                                PermanenceScheduler.isArchivedAssignment(it, todayStart)
                        }
                    ) {
                        return@withLock false
                    }
                    val affectedMonths = allRows
                        .filter { it.weekendGroupId == groupId }
                        .map { it.yearMonth }
                        .plus(yearMonth)
                        .distinct()
                    for (ym in affectedMonths) {
                        if (isPermanenceMonthSealedOrBeforeStart(ym, todayStart)) continue
                        val ymRows = allRows.filter { it.yearMonth == ym }
                        val updatedYm = ymRows.map { row ->
                            if (row.weekendGroupId == groupId) {
                                row.copy(isLocked = nextLock, updatedAtMillis = now)
                            } else row
                        }
                        repository.replaceMonthPermanence(ym, updatedYm)
                    }
                } else {
                    var updated = existing.map { row ->
                        if (row.dayOfMonth == dayOfMonth) {
                            row.copy(isLocked = nextLock, updatedAtMillis = now)
                        } else row
                    }
                    if (!nextLock) {
                        val personnelSnapshot = repository.allPersonnel.first()
                        val leavesSnapshot = repository.allLeaves.first()
                        PermanenceScheduler.resolveUnlockedWeekdayConflicts(
                            yearMonth = yearMonth,
                            existingMonthAssignments = updated,
                            allPersonnel = personnelSnapshot,
                            allLeaves = leavesSnapshot,
                            historicalAssignments = allRows.filter { it.yearMonth != yearMonth } + updated,
                            todayMillis = todayStart,
                            customOrderIds = orderSnapshot
                        )?.let { resolved ->
                            updated = resolved
                        }
                    }
                    repository.replaceMonthPermanence(yearMonth, updated)
                }
                true
            }
        }
        if (toggled) {
            notifyLocalPermanenceModified(immediate = true)
        }
    }
}

internal fun PersonnelViewModel.exportPermanencePdfImpl(context: Context) {
    if (isReadOnlyUser) return
    val summary = permanenceMonthSummary.value
    val lang = currentLanguage.value
    viewModelScope.launch {
        try {
            val pdfFile = withContext(Dispatchers.IO) {
                PdfExporter.buildPermanencePdfFile(context, summary, lang)
            }
            PdfExporter.sharePdfFile(context, pdfFile, lang)
        } catch (e: CancellationException) {
            throw e
        } catch (err: Exception) {
            Toast.makeText(
                context,
                err.localizedMessage ?: AppStrings.get("pdf_share_chooser", lang),
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
