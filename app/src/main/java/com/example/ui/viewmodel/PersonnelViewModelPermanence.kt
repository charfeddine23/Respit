package com.example.ui

import android.content.Context
import androidx.lifecycle.viewModelScope
import com.example.data.LeaveRecord
import com.example.data.PermanenceAssignment
import com.example.data.PermanenceScheduler
import com.example.data.Personnel
import com.example.util.AppStrings
import com.example.util.PdfExporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Calendar


internal fun PersonnelViewModel.selectPermanenceMonthImpl(yearMonth: String) {
    _selectedPermanenceYearMonth.value = PermanenceScheduler.clampToMinStartMonth(yearMonth)
}

internal fun PersonnelViewModel.shiftPermanenceMonthImpl(deltaMonths: Int) {
    val shifted = PermanenceScheduler.shiftYearMonth(
        selectedPermanenceYearMonth.value,
        deltaMonths
    )
    _selectedPermanenceYearMonth.value = PermanenceScheduler.clampToMinStartMonth(shifted)
}

internal fun PersonnelViewModel.resetPermanenceToCurrentMonthImpl() {
    _selectedPermanenceYearMonth.value = PermanenceScheduler.defaultActiveYearMonth(dayRefreshTrigger.value)
}

internal fun PersonnelViewModel.isPermanenceMonthSealedOrBeforeStartImpl(
    yearMonth: String = selectedPermanenceYearMonth.value,
    todayStart: Long = dayRefreshTrigger.value
): Boolean {
    return PermanenceScheduler.isBeforeStartMonth(yearMonth) ||
        PermanenceScheduler.isArchivedMonth(yearMonth, todayStart)
}

internal fun PersonnelViewModel.buildPermanenceInputSignature(
    personnelSnapshot: List<Personnel>,
    leavesSnapshot: List<LeaveRecord>,
    orderSnapshot: List<Long>,
    todayStart: Long
): String {
    val eligiblePart = personnelSnapshot
        .filter { PermanenceScheduler.isEligibleForPermanence(it) }
        .sortedBy { it.id }
        .joinToString(";") {
            "${it.id}:${it.rank}:${it.isDeleted}"
        }
    val orderPart = orderSnapshot.joinToString(",")
    val activeMonthPart = PermanenceScheduler.currentYearMonth(todayStart)
    return "$eligiblePart|$orderPart|$activeMonthPart"
}

internal fun PersonnelViewModel.triggerAutoPermanenceSync(forceRegenerate: Boolean = false) {
    if (isReadOnlyUser) return
    viewModelScope.launch {
        withContext(Dispatchers.IO) {
            autoSyncUnarchivedPermanenceSync(
                personnelSnapshot = repository.allPersonnel.first(),
                leavesSnapshot = repository.allLeaves.first(),
                orderSnapshot = permanenceCustomOrderIds.value,
                todayStart = dayRefreshTrigger.value,
                forceRegenerateUnarchived = forceRegenerate,
                refreshInputsInsideLock = true
            )
        }
    }
}

internal suspend fun PersonnelViewModel.autoSyncUnarchivedPermanenceSync(
    personnelSnapshot: List<Personnel>,
    leavesSnapshot: List<LeaveRecord>,
    orderSnapshot: List<Long>,
    todayStart: Long,
    forceRegenerateUnarchived: Boolean,
    refreshInputsInsideLock: Boolean = false
) {
    var dataChanged = false
    permanenceSyncMutex.withLock {
        if (isReadOnlyUser) return@withLock
        if (!forceRegenerateUnarchived &&
            isCloudSyncInitialized &&
            cloudSyncManager.isInitialCloudSyncPendingForAutoGen()
        ) {
            return@withLock
        }
        val effectivePersonnel = if (refreshInputsInsideLock) repository.allPersonnel.first() else personnelSnapshot
        val effectiveLeaves = if (refreshInputsInsideLock) repository.allLeaves.first() else leavesSnapshot
        val effectiveOrder = if (refreshInputsInsideLock) permanenceCustomOrderIds.value else orderSnapshot
        val effectiveTodayStart = if (refreshInputsInsideLock) dayRefreshTrigger.value else todayStart
        if (sealCompletedPastMonthsUnlockedSync(
                todayMillisSnapshot = effectiveTodayStart,
                personnelSnapshotOverride = effectivePersonnel,
                leavesSnapshotOverride = effectiveLeaves,
                orderSnapshotOverride = effectiveOrder
            )
        ) {
            dataChanged = true
        }

        val eligiblePersonnel = effectivePersonnel.filter { PermanenceScheduler.isEligibleForPermanence(it) }
        val signature = buildPermanenceInputSignature(effectivePersonnel, effectiveLeaves, effectiveOrder, effectiveTodayStart)

        val activeStartYm = PermanenceScheduler.defaultActiveYearMonth(effectiveTodayStart)
        val selectedYm = selectedPermanenceYearMonth.value
        var allHistory = repository.getAllPermanenceOnce()

        val targetMonths = buildSet {
            add(activeStartYm)
            if (!PermanenceScheduler.isBeforeStartMonth(selectedYm) &&
                !PermanenceScheduler.isArchivedMonth(selectedYm, effectiveTodayStart)
            ) {
                add(selectedYm)
            }
            allHistory.map { it.yearMonth }.forEach { ym ->
                if (!PermanenceScheduler.isBeforeStartMonth(ym) &&
                    !PermanenceScheduler.isArchivedMonth(ym, effectiveTodayStart)
                ) {
                    add(ym)
                }
            }
        }.sortedWith { a, b -> PermanenceScheduler.compareYearMonths(a, b) }

        if (eligiblePersonnel.isEmpty()) {
            // Only clean empty/stale unlocked rows if explicitly requested; otherwise leave saved assignments untouched
            if (forceRegenerateUnarchived) {
                for (ym in targetMonths) {
                    if (allHistory.any { it.yearMonth == ym && !it.isLocked }) {
                        val lockedOnly = allHistory.filter { it.yearMonth == ym && it.isLocked }
                        repository.replaceMonthPermanence(ym, lockedOnly)
                        allHistory = allHistory.filter { it.yearMonth != ym } + lockedOnly
                        dataChanged = true
                    }
                }
            }
            lastSyncedPermanenceInputSignature = signature
            return@withLock
        }

        // Ensure preceding unarchived/past chain up to the first target month exists (only generates empty months)
        val firstTargetPrev = PermanenceScheduler.shiftYearMonth(targetMonths.first(), -1)
        if (!PermanenceScheduler.isBeforeStartMonth(firstTargetPrev)) {
            if (ensureChainGeneratedThroughUnlockedSync(
                    targetYearMonth = firstTargetPrev,
                    todayMillisSnapshot = effectiveTodayStart,
                    personnelSnapshotOverride = effectivePersonnel,
                    leavesSnapshotOverride = effectiveLeaves,
                    orderSnapshotOverride = effectiveOrder
                )
            ) {
                dataChanged = true
            }
            allHistory = repository.getAllPermanenceOnce()
        }

        for (ym in targetMonths) {
            val existingForYm = allHistory.filter { it.yearMonth == ym }
            if (existingForYm.isEmpty() || forceRegenerateUnarchived) {
                // Only initialize genuinely empty months or explicitly forced regenerations.
                // Background updates (personnel edits, settings sync, app restarts) NEVER wipe saved schedules.
                val lockedRows = existingForYm.filter { row ->
                    row.isLocked && row.personnelId > 0L
                }
                val generated = PermanenceScheduler.generateSchedule(
                    yearMonth = ym,
                    allPersonnel = effectivePersonnel,
                    allLeaves = effectiveLeaves,
                    existingMonthAssignments = if (forceRegenerateUnarchived) existingForYm else lockedRows,
                    historicalAssignments = allHistory,
                    preserveLocked = true,
                    todayMillis = effectiveTodayStart,
                    customOrderIds = effectiveOrder,
                    freezeElapsedBeforeToday = existingForYm.isNotEmpty()
                )
                if (generated.isNotEmpty() || lockedRows.isNotEmpty() || existingForYm.isNotEmpty()) {
                    val beforeShape = existingForYm.map { Triple(it.dayOfMonth, it.personnelId, it.isLocked) }
                    val afterShape = generated.map { Triple(it.dayOfMonth, it.personnelId, it.isLocked) }
                    if (beforeShape != afterShape) {
                        repository.replaceMonthPermanence(ym, generated)
                        allHistory = allHistory.filter { it.yearMonth != ym } + generated
                        dataChanged = true
                    }
                }
            } else {
                // Existing saved month: auto-remove and replace conflicting unlocked upcoming/today weekdays ONLY.
                // Elapsed past days, weekends (manual-only), and locked days (`isLocked == true`) are never altered.
                val resolved = PermanenceScheduler.resolveUnlockedWeekdayConflicts(
                    yearMonth = ym,
                    existingMonthAssignments = existingForYm,
                    allPersonnel = effectivePersonnel,
                    allLeaves = effectiveLeaves,
                    historicalAssignments = allHistory,
                    todayMillis = effectiveTodayStart,
                    customOrderIds = effectiveOrder
                )
                if (resolved != null) {
                    repository.replaceMonthPermanence(ym, resolved)
                    allHistory = allHistory.filter { it.yearMonth != ym } + resolved
                    dataChanged = true
                }
            }
        }

        lastSyncedPermanenceInputSignature = signature
    }
    if (dataChanged && !isReadOnlyUser && _currentAccessRole.value == AppAccessRole.ADMINISTRATOR) {
        notifyLocalPermanenceModified(immediate = false)
    }
}

internal fun PersonnelViewModel.sealCompletedPastPermanenceMonthsImpl(
    todayMillisSnapshot: Long = dayRefreshTrigger.value,
    onComplete: (() -> Unit)? = null
) {
    viewModelScope.launch {
        val modified = withContext(Dispatchers.IO) {
            permanenceSyncMutex.withLock {
                if (isReadOnlyUser) false else sealCompletedPastMonthsUnlockedSync(todayMillisSnapshot)
            }
        }
        if (modified && !isReadOnlyUser && _currentAccessRole.value == AppAccessRole.ADMINISTRATOR) {
            notifyLocalPermanenceModified(immediate = false)
        }
        onComplete?.invoke()
    }
}

internal suspend fun PersonnelViewModel.ensureChainGeneratedThroughUnlockedSync(
    targetYearMonth: String,
    todayMillisSnapshot: Long,
    personnelSnapshotOverride: List<Personnel>? = null,
    leavesSnapshotOverride: List<LeaveRecord>? = null,
    orderSnapshotOverride: List<Long>? = null
): Boolean {
    if (PermanenceScheduler.isBeforeStartMonth(targetYearMonth)) return false
    val monthsNeeded = PermanenceScheduler.monthsBetweenInclusive(
        PermanenceScheduler.PERMANENCE_START_YEAR_MONTH,
        targetYearMonth
    )
    if (monthsNeeded.isEmpty()) return false

    val personnelSnapshot = personnelSnapshotOverride ?: allPersonnel.value.ifEmpty { repository.allPersonnel.first() }
    if (personnelSnapshot.none { PermanenceScheduler.isEligibleForPermanence(it) }) return false
    val leavesSnapshot = leavesSnapshotOverride ?: allLeaves.value.ifEmpty { repository.allLeaves.first() }
    val orderSnapshot = orderSnapshotOverride ?: permanenceCustomOrderIds.value
    val currentYm = PermanenceScheduler.currentYearMonth(todayMillisSnapshot)
    val now = System.currentTimeMillis()

    var modified = false
    var history = repository.getAllPermanenceOnce()
    for (ym in monthsNeeded) {
        val existingForYm = history.filter { it.yearMonth == ym }
        val isArchived = PermanenceScheduler.compareYearMonths(ym, currentYm) < 0
        if (existingForYm.isEmpty()) {
            val generated = PermanenceScheduler.generateSchedule(
                yearMonth = ym,
                allPersonnel = personnelSnapshot,
                allLeaves = leavesSnapshot,
                existingMonthAssignments = emptyList(),
                historicalAssignments = history,
                preserveLocked = true,
                todayMillis = todayMillisSnapshot,
                customOrderIds = orderSnapshot
            ).let { rows ->
                if (isArchived) rows.map { it.copy(isLocked = true, updatedAtMillis = now) } else rows
            }
            if (generated.isNotEmpty()) {
                repository.replaceMonthPermanence(ym, generated)
                history = history.filter { it.yearMonth != ym } + generated
                modified = true
            }
        } else if (!isArchived) {
            // Heal cross-month Fri 1 / Sat 2 weekend carry if prior month's Thu 31/Fri 30 changed
            val prevYm = PermanenceScheduler.shiftYearMonth(ym, -1)
            val prevRows = history.filter { it.yearMonth == prevYm && it.isWeekendDay && it.weekendGroupId.isNotBlank() }
            if (prevRows.isNotEmpty()) {
                val prevByGroup = prevRows.groupBy { it.weekendGroupId }
                var changed = false
                val synced = existingForYm.map { row ->
                    if (!row.isLocked &&
                        row.isWeekendDay &&
                        row.dayOfMonth <= 2 &&
                        row.dateMillis >= todayMillisSnapshot &&
                        row.weekendGroupId.isNotBlank()
                    ) {
                        val expectedPid = prevByGroup[row.weekendGroupId]?.firstOrNull()?.personnelId
                        if (expectedPid != null && expectedPid != row.personnelId) {
                            changed = true
                            row.copy(personnelId = expectedPid, updatedAtMillis = now)
                        } else row
                    } else row
                }
                if (changed) {
                    repository.replaceMonthPermanence(ym, synced)
                    history = history.filter { it.yearMonth != ym } + synced
                    modified = true
                }
            }
        }
    }
    return modified
}

internal suspend fun PersonnelViewModel.sealCompletedPastMonthsUnlockedSync(
    todayMillisSnapshot: Long,
    personnelSnapshotOverride: List<Personnel>? = null,
    leavesSnapshotOverride: List<LeaveRecord>? = null,
    orderSnapshotOverride: List<Long>? = null
): Boolean {
    val deletedOld = repository.deletePermanenceBeforeStartMonth(PermanenceScheduler.PERMANENCE_START_YEAR_MONTH)

    val currentYm = PermanenceScheduler.currentYearMonth(todayMillisSnapshot)
    if (PermanenceScheduler.compareYearMonths(currentYm, PermanenceScheduler.PERMANENCE_START_YEAR_MONTH) <= 0) {
        return deletedOld
    }

    // Lock all existing rows of completed past months forever
    val sealedInitial = repository.sealPastPermanenceMonths(currentYm)

    if (isCloudSyncInitialized && cloudSyncManager.isInitialCloudSyncPendingForAutoGen()) {
        return deletedOld || sealedInitial
    }

    // When a new month enters, record & permanently seal any completed month since Dec 2026
    val prevYm = PermanenceScheduler.shiftYearMonth(currentYm, -1)
    val generated = ensureChainGeneratedThroughUnlockedSync(
        targetYearMonth = prevYm,
        todayMillisSnapshot = todayMillisSnapshot,
        personnelSnapshotOverride = personnelSnapshotOverride,
        leavesSnapshotOverride = leavesSnapshotOverride,
        orderSnapshotOverride = orderSnapshotOverride
    )
    val sealedAfter = repository.sealPastPermanenceMonths(currentYm)
    return deletedOld || sealedInitial || generated || sealedAfter
}

internal fun PersonnelViewModel.updatePermanenceCustomOrderImpl(
    orderedIds: List<Long>,
    regenerateCurrentMonth: Boolean = true,
    preserveLocked: Boolean = true,
    onComplete: ((Boolean) -> Unit)? = null
) {
    if (isReadOnlyUser) {
        onComplete?.invoke(false)
        return
    }
    val cleanIds = orderedIds.distinct().filter { it > 0L }
    settingsManager.permanenceCustomOrderIds = cleanIds
    _permanenceCustomOrderIds.value = cleanIds
    notifyLocalSettingsModified(immediate = true)
    val activeMonth = selectedPermanenceYearMonth.value
    if (regenerateCurrentMonth && !isPermanenceMonthSealedOrBeforeStart(activeMonth)) {
        regeneratePermanenceMonth(preserveLocked = preserveLocked, onComplete = onComplete)
    } else {
        onComplete?.invoke(true)
    }
}

internal fun PersonnelViewModel.ensurePermanenceMonthGeneratedImpl(yearMonth: String = selectedPermanenceYearMonth.value) {
    if (isReadOnlyUser) return
    val todayStart = dayRefreshTrigger.value
    viewModelScope.launch {
        val modified = withContext(Dispatchers.IO) {
            permanenceSyncMutex.withLock {
                if (isCloudSyncInitialized && cloudSyncManager.isInitialCloudSyncPendingForAutoGen()) {
                    return@withLock false
                }
                var changed = sealCompletedPastMonthsUnlockedSync(todayStart)
                if (PermanenceScheduler.isBeforeStartMonth(yearMonth)) return@withLock changed
                if (ensureChainGeneratedThroughUnlockedSync(yearMonth, todayStart)) {
                    changed = true
                }
                val isArchived = PermanenceScheduler.isArchivedMonth(yearMonth, todayStart)
                if (isArchived && repository.sealPastPermanenceMonths(PermanenceScheduler.currentYearMonth(todayStart))) {
                    changed = true
                }
                changed
            }
        }
        if (modified && !isReadOnlyUser && _currentAccessRole.value == AppAccessRole.ADMINISTRATOR) {
            notifyLocalPermanenceModified(immediate = false)
        }
    }
}

/**
 * Pull-to-refresh action on Permanence screen: strictly recalculates upcoming unlocked slots
 * using [permanenceCustomOrderIds] while preserving locked days (`isLocked == true`)
 * and already-elapsed days in the active month (`< todayStart`), then syncs to cloud immediately.
 */
internal fun PersonnelViewModel.pullToRefreshPermanenceByOrderImpl(onComplete: (Boolean) -> Unit = {}) {
    val yearMonth = selectedPermanenceYearMonth.value
    val todayStart = dayRefreshTrigger.value
    if (isReadOnlyUser || isPermanenceMonthSealedOrBeforeStart(yearMonth, todayStart)) {
        onComplete(false)
        return
    }
    if (_isPermanenceRefreshing.value) {
        onComplete(false)
        return
    }
    _isPermanenceRefreshing.value = true
    val orderSnapshot = settingsManager.permanenceCustomOrderIds.ifEmpty { permanenceCustomOrderIds.value }
    if (permanenceCustomOrderIds.value != orderSnapshot) {
        _permanenceCustomOrderIds.value = orderSnapshot
    }
    viewModelScope.launch {
        var success = false
        try {
            success = withContext(Dispatchers.IO) {
                permanenceSyncMutex.withLock {
                    sealCompletedPastMonthsUnlockedSync(todayStart)
                    val prevYm = PermanenceScheduler.shiftYearMonth(yearMonth, -1)
                    if (!PermanenceScheduler.isBeforeStartMonth(prevYm)) {
                        ensureChainGeneratedThroughUnlockedSync(prevYm, todayStart)
                    }

                    val personnelSnapshot = repository.allPersonnel.first()
                    val leavesSnapshot = repository.allLeaves.first()
                    var allHistory = repository.getAllPermanenceOnce()
                    val existing = allHistory.filter { it.yearMonth == yearMonth }
                    val generated = PermanenceScheduler.generateSchedule(
                        yearMonth = yearMonth,
                        allPersonnel = personnelSnapshot,
                        allLeaves = leavesSnapshot,
                        existingMonthAssignments = existing,
                        historicalAssignments = allHistory,
                        preserveLocked = true,
                        todayMillis = todayStart,
                        customOrderIds = orderSnapshot,
                        freezeElapsedBeforeToday = true
                    )
                    if (generated.isNotEmpty()) {
                        repository.replaceMonthPermanence(yearMonth, generated)
                        allHistory = allHistory.filter { it.yearMonth != yearMonth } + generated
                    }

                    val futureMonths = allHistory
                        .map { it.yearMonth }
                        .distinct()
                        .filter { ym ->
                            PermanenceScheduler.compareYearMonths(ym, yearMonth) > 0 &&
                                !PermanenceScheduler.isArchivedMonth(ym, todayStart)
                        }
                        .sortedWith { a, b -> PermanenceScheduler.compareYearMonths(a, b) }

                    for (futureYm in futureMonths) {
                        val futureExisting = allHistory.filter { it.yearMonth == futureYm }
                        val futureGen = PermanenceScheduler.generateSchedule(
                            yearMonth = futureYm,
                            allPersonnel = personnelSnapshot,
                            allLeaves = leavesSnapshot,
                            existingMonthAssignments = futureExisting,
                            historicalAssignments = allHistory,
                            preserveLocked = true,
                            todayMillis = todayStart,
                            customOrderIds = orderSnapshot,
                            freezeElapsedBeforeToday = true
                        )
                        if (futureGen.isNotEmpty()) {
                            repository.replaceMonthPermanence(futureYm, futureGen)
                            allHistory = allHistory.filter { it.yearMonth != futureYm } + futureGen
                        }
                    }

                    lastSyncedPermanenceInputSignature = buildPermanenceInputSignature(
                        personnelSnapshot,
                        leavesSnapshot,
                        orderSnapshot,
                        todayStart
                    )
                    generated.isNotEmpty()
                }
            }
            if (success) {
                notifyLocalPermanenceModified(immediate = true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            success = false
        } finally {
            _isPermanenceRefreshing.value = false
        }
        onComplete(success)
    }
}

internal fun PersonnelViewModel.regeneratePermanenceMonthImpl(
    preserveLocked: Boolean = true,
    onComplete: ((Boolean) -> Unit)? = null
) {
    val yearMonth = selectedPermanenceYearMonth.value
    val todayStart = dayRefreshTrigger.value
    if (isReadOnlyUser || isPermanenceMonthSealedOrBeforeStart(yearMonth, todayStart)) {
        onComplete?.invoke(false)
        return
    }
    val orderSnapshot = permanenceCustomOrderIds.value
    viewModelScope.launch {
        try {
            val success = withContext(Dispatchers.IO) {
                permanenceSyncMutex.withLock {
                    sealCompletedPastMonthsUnlockedSync(todayStart)
                    val prevYm = PermanenceScheduler.shiftYearMonth(yearMonth, -1)
                    if (!PermanenceScheduler.isBeforeStartMonth(prevYm)) {
                        ensureChainGeneratedThroughUnlockedSync(prevYm, todayStart)
                    }

                    val personnelSnapshot = repository.allPersonnel.first()
                    val leavesSnapshot = repository.allLeaves.first()
                    var allHistory = repository.getAllPermanenceOnce()
                    val existing = allHistory.filter { it.yearMonth == yearMonth }
                    // Locked days AND archived/elapsed days NEVER change under any circumstance.
                    val effectivePreserveLocked = true
                    val generated = PermanenceScheduler.generateSchedule(
                        yearMonth = yearMonth,
                        allPersonnel = personnelSnapshot,
                        allLeaves = leavesSnapshot,
                        existingMonthAssignments = existing,
                        historicalAssignments = allHistory,
                        preserveLocked = effectivePreserveLocked,
                        todayMillis = todayStart,
                        customOrderIds = orderSnapshot,
                        freezeElapsedBeforeToday = true
                    )
                    repository.replaceMonthPermanence(yearMonth, generated)
                    allHistory = allHistory.filter { it.yearMonth != yearMonth } + generated

                    // Keep any already-saved subsequent unarchived months chained smoothly from `yearMonth`
                    val futureMonths = allHistory
                        .map { it.yearMonth }
                        .distinct()
                        .filter { ym ->
                            PermanenceScheduler.compareYearMonths(ym, yearMonth) > 0 &&
                                !PermanenceScheduler.isArchivedMonth(ym, todayStart)
                        }
                        .sortedWith { a, b -> PermanenceScheduler.compareYearMonths(a, b) }

                    for (futureYm in futureMonths) {
                        val futureExisting = allHistory.filter { it.yearMonth == futureYm }
                        val futureGen = PermanenceScheduler.generateSchedule(
                            yearMonth = futureYm,
                            allPersonnel = personnelSnapshot,
                            allLeaves = leavesSnapshot,
                            existingMonthAssignments = futureExisting,
                            historicalAssignments = allHistory,
                            preserveLocked = effectivePreserveLocked,
                            todayMillis = todayStart,
                            customOrderIds = orderSnapshot,
                            freezeElapsedBeforeToday = true
                        )
                        if (futureGen.isNotEmpty()) {
                            repository.replaceMonthPermanence(futureYm, futureGen)
                            allHistory = allHistory.filter { it.yearMonth != futureYm } + futureGen
                        }
                    }

                    lastSyncedPermanenceInputSignature = buildPermanenceInputSignature(
                        personnelSnapshot,
                        leavesSnapshot,
                        orderSnapshot,
                        todayStart
                    )
                    generated.isNotEmpty()
                }
            }
            if (success) {
                notifyLocalPermanenceModified(immediate = true)
            }
            onComplete?.invoke(success)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onComplete?.invoke(false)
        }
    }
}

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
            android.widget.Toast.makeText(
                context,
                err.localizedMessage ?: AppStrings.get("pdf_share_chooser", lang),
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }
}
