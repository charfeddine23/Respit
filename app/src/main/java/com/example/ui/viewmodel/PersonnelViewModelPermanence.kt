package com.example.ui

import androidx.lifecycle.viewModelScope
import com.example.data.LeaveRecord
import com.example.data.PermanenceScheduler
import com.example.data.Personnel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext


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

