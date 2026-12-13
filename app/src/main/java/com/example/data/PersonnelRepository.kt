package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

class PersonnelRepository(
    private val personnelDao: PersonnelDao,
    private val leaveRecordDao: LeaveRecordDao,
    private val permanenceDao: PermanenceDao? = null
) {
    // Flow streams for reactive UI
    val allPersonnel: Flow<List<Personnel>> = personnelDao.getAllPersonnel()
    val allPersonnelIncludingDeleted: Flow<List<Personnel>> = personnelDao.observeAllPersonnelIncludingDeleted()
    val trashedPersonnel: Flow<List<Personnel>> = personnelDao.getTrashedPersonnel()
    val trashedCount: Flow<Int> = personnelDao.getTrashedCount()
    val allLeaves: Flow<List<LeaveRecord>> = leaveRecordDao.getAllLeaves()
    val personnelCount: Flow<Int> = personnelDao.getPersonnelCount()
    val leavesCount: Flow<Int> = leaveRecordDao.getLeavesCount()
    val allPermanenceAssignments: Flow<List<PermanenceAssignment>> =
        permanenceDao?.getAllAssignments() ?: flowOf(emptyList())

    suspend fun getAllPersonnelIncludingDeletedOnce(): List<Personnel> {
        return personnelDao.getAllPersonnelIncludingDeletedOnce()
    }

    suspend fun getAllLeavesOnce(): List<LeaveRecord> {
        return leaveRecordDao.getAllLeavesOnce()
    }

    suspend fun insertAllLeaves(leaves: List<LeaveRecord>) {
        if (leaves.isNotEmpty()) {
            leaveRecordDao.insertAll(leaves)
        }
    }

    // --- Personnel Operations ---
    suspend fun insert(personnel: Personnel): Long {
        return personnelDao.insert(personnel)
    }

    suspend fun update(personnel: Personnel) {
        personnelDao.update(personnel)
    }

    suspend fun delete(personnel: Personnel) {
        personnelDao.delete(personnel)
    }

    suspend fun deleteById(id: Long) {
        personnelDao.deleteById(id)
    }

    suspend fun moveToTrash(id: Long, deletedAt: Long = System.currentTimeMillis()) {
        personnelDao.moveToTrash(id, deletedAt)
    }

    suspend fun restoreFromTrash(id: Long) {
        personnelDao.restoreFromTrash(id)
    }

    suspend fun restoreAllFromTrash() {
        personnelDao.restoreAllFromTrash()
    }

    suspend fun emptyTrash() {
        personnelDao.emptyTrash()
    }

    suspend fun confirmReturnToDuty(id: Long) {
        personnelDao.confirmReturnToDuty(id)
    }

    suspend fun setPinned(id: Long, pinned: Boolean, pinnedAt: Long) {
        personnelDao.setPinned(id, pinned, pinnedAt)
    }

    suspend fun insertAll(list: List<Personnel>) {
        personnelDao.insertAll(list)
    }

    suspend fun getPersonnelById(id: Long): Personnel? {
        return personnelDao.getPersonnelById(id)
    }

    suspend fun clearPersonnel() {
        personnelDao.clearAll()
    }

    // --- LeaveRecord Operations ---
    fun getLeavesForPersonnel(personnelId: Long): Flow<List<LeaveRecord>> {
        return leaveRecordDao.getLeavesForPersonnel(personnelId)
    }

    suspend fun countExactLeave(personnelId: Long, startMillis: Long, returnMillis: Long): Int {
        return leaveRecordDao.countExactLeave(personnelId, startMillis, returnMillis)
    }

    suspend fun countExactLeaveByReg(regNo: String, startMillis: Long, returnMillis: Long): Int {
        return leaveRecordDao.countExactLeaveByReg(regNo, startMillis, returnMillis)
    }

    suspend fun updateLeaveStatus(personnelId: Long, startMillis: Long, returnMillis: Long, statusText: String) {
        leaveRecordDao.updateLeaveStatus(personnelId, startMillis, returnMillis, statusText)
    }

    suspend fun insertLeave(leave: LeaveRecord): Long {
        return leaveRecordDao.insert(leave)
    }

    suspend fun findMatchingLeave(personnelId: Long, regNo: String, startMillis: Long, returnMillis: Long): LeaveRecord? {
        return leaveRecordDao.findMatchingLeave(personnelId, regNo, startMillis, returnMillis)
    }

    suspend fun updateLeave(leave: LeaveRecord) {
        leaveRecordDao.update(leave)
    }

    suspend fun deleteLeave(leave: LeaveRecord) {
        leaveRecordDao.delete(leave)
    }

    suspend fun deleteLeaveById(id: Long) {
        leaveRecordDao.deleteById(id)
    }

    // --- Permanence du bureau Operations ---
    suspend fun getPermanenceForMonthOnce(yearMonth: String): List<PermanenceAssignment> {
        return permanenceDao?.getAssignmentsForMonthOnce(yearMonth) ?: emptyList()
    }

    suspend fun getAllPermanenceOnce(): List<PermanenceAssignment> {
        return permanenceDao?.getAllAssignmentsOnce() ?: emptyList()
    }

    suspend fun replaceMonthPermanence(yearMonth: String, assignments: List<PermanenceAssignment>) {
        permanenceDao?.replaceMonthAssignments(yearMonth, assignments)
    }

    suspend fun upsertPermanenceAll(assignments: List<PermanenceAssignment>) {
        permanenceDao?.upsertAll(assignments)
    }

    suspend fun clearAllPermanence() {
        permanenceDao?.clearAll()
    }

    suspend fun clearAllLeaves() {
        leaveRecordDao.clearAll()
    }

    suspend fun clearAllCachedOperationalData() {
        personnelDao.clearAll()
        leaveRecordDao.clearAll()
        permanenceDao?.clearAll()
    }

    suspend fun sealPastPermanenceMonths(currentYearMonth: String): Boolean {
        return (permanenceDao?.sealPastMonths(currentYearMonth) ?: 0) > 0
    }

    suspend fun deletePermanenceBeforeStartMonth(startYearMonth: String): Boolean {
        return (permanenceDao?.deleteBeforeStartMonth(startYearMonth) ?: 0) > 0
    }

    // --- Synchronous/Bulk Maintenance (Never deletes leave_records) ---
    suspend fun clearAndReset(
        samplePersonnel: List<Personnel>,
        sampleLeaves: List<LeaveRecord> = emptyList()
    ) {
        personnelDao.clearAll()
        permanenceDao?.clearAll()
        personnelDao.insertAll(samplePersonnel)
        if (sampleLeaves.isNotEmpty()) {
            leaveRecordDao.insertAll(sampleLeaves)
        }
    }

    suspend fun restorePersonnelAndPermanenceSnapshot(
        personnelList: List<Personnel>,
        permanenceList: List<PermanenceAssignment>
    ) {
        personnelDao.clearAll()
        permanenceDao?.clearAll()
        if (personnelList.isNotEmpty()) {
            personnelDao.insertAll(personnelList)
        }
        if (permanenceList.isNotEmpty()) {
            permanenceDao?.upsertAll(permanenceList)
        }
    }

    suspend fun activateDueScheduledLeaves(
        lang: com.example.util.AppLanguage,
        todayMillisSnapshot: Long
    ): Boolean = ScheduledLeaveActivator.activateDueScheduledLeavesInDb(
        personnelDao = personnelDao,
        leaveRecordDao = leaveRecordDao,
        lang = lang,
        todayMillisSnapshot = todayMillisSnapshot
    )
}

object ScheduledLeaveActivator {

    fun isCompletedLeaveStatusText(statusText: String): Boolean {
        val lower = statusText.trim().lowercase(java.util.Locale.getDefault())
        return lower.contains("مكتملة") ||
            lower.contains("مستأنف") ||
            lower.contains("completed") ||
            lower.contains("returned") ||
            lower.contains("terminé") ||
            lower.contains("repris") ||
            lower.contains("yemmed") ||
            lower.contains("yuɣal")
    }

    /**
     * Resolves any scheduled non-short leaves whose start..return window covers [todayMillisSnapshot]
     * for personnel currently marked on-duty/upcoming.
     */
    fun computeDueActivations(
        personnelList: List<Personnel>,
        allLeaves: List<LeaveRecord>,
        todayMillisSnapshot: Long,
        lang: com.example.util.AppLanguage
    ): List<Pair<Personnel, LeaveRecord>> {
        if (personnelList.isEmpty() || allLeaves.isEmpty()) return emptyList()
        val todayStart = Personnel.toStartOfDay(todayMillisSnapshot)
        val out = mutableListOf<Pair<Personnel, LeaveRecord>>()

        for (person in personnelList) {
            if (person.isDeleted) continue
            if (!person.isReturnedToDuty &&
                person.status in setOf(LeaveStatus.AT_HOME, LeaveStatus.RETURNING_TODAY, LeaveStatus.OVERDUE)
            ) {
                continue
            }
            val dueRecord = Personnel.findLeavesForPersonnel(person, allLeaves)
                .filter { rec ->
                    !isShortLeaveType(rec.leaveType) &&
                        rec.startDateMillis > 0L &&
                        rec.returnDateMillis >= rec.startDateMillis &&
                        !isCompletedLeaveStatusText(rec.statusText)
                }
                .firstOrNull { rec ->
                    val rStart = Personnel.toStartOfDay(rec.startDateMillis)
                    val rReturn = Personnel.toStartOfDay(rec.returnDateMillis)
                    todayStart in rStart..rReturn
                } ?: continue

            val rStart = Personnel.toStartOfDay(dueRecord.startDateMillis)
            val rReturn = Personnel.toStartOfDay(dueRecord.returnDateMillis)
            val alreadyMatches = !person.isReturnedToDuty &&
                Personnel.toStartOfDay(person.startDateMillis) == rStart &&
                Personnel.toStartOfDay(person.returnDateMillis) == rReturn &&
                person.leaveType == dueRecord.leaveType
            if (alreadyMatches) continue

            val activatedPerson = person.copy(
                leaveType = dueRecord.leaveType,
                startDateMillis = rStart,
                returnDateMillis = rReturn,
                isReturnedToDuty = false
            )
            val updatedLeave = dueRecord.copy(statusText = activatedPerson.status.getCompactBadgeLabel(lang))
            out.add(activatedPerson to updatedLeave)
        }
        return out
    }

    /**
     * Activates due scheduled leaves in Room (used in Admin / interactive or Admin background mode).
     * Returns true if at least one personnel record was activated.
     */
    suspend fun activateDueScheduledLeavesInDb(
        personnelDao: PersonnelDao,
        leaveRecordDao: LeaveRecordDao,
        lang: com.example.util.AppLanguage,
        todayMillisSnapshot: Long
    ): Boolean {
        val personnelSnapshot = personnelDao.getAllPersonnelIncludingDeletedOnce().filter { !it.isDeleted }
        if (personnelSnapshot.isEmpty()) return false
        val leavesSnapshot = leaveRecordDao.getAllLeavesOnce()
        if (leavesSnapshot.isEmpty()) return false
        val activations = computeDueActivations(personnelSnapshot, leavesSnapshot, todayMillisSnapshot, lang)
        if (activations.isEmpty()) return false
        activations.forEach { (activatedPerson, updatedLeave) ->
            personnelDao.update(activatedPerson)
            leaveRecordDao.update(updatedLeave)
        }
        return true
    }

    /**
     * Projects due scheduled leaves onto an in-memory copy of [personnelList] without mutating Room,
     * used for read-only User background alert checks.
     */
    fun projectEffectivePersonnelForAlerts(
        personnelList: List<Personnel>,
        allLeaves: List<LeaveRecord>,
        lang: com.example.util.AppLanguage,
        todayMillisSnapshot: Long
    ): List<Personnel> {
        val activations = computeDueActivations(personnelList, allLeaves, todayMillisSnapshot, lang)
        if (activations.isEmpty()) return personnelList
        val byId = activations.associate { (p, _) -> p.id to p }
        return personnelList.map { byId[it.id] ?: it }
    }
}
