package com.example.ui

import androidx.lifecycle.viewModelScope
import com.example.data.LeaveRecord
import com.example.data.Personnel
import com.example.data.isShortLeaveType
import com.example.data.normalizeRank
import com.example.data.normalizeWilaya
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.LeaveNotificationHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar

internal fun PersonnelViewModel.savePersonnelImpl(
    id: Long = 0,
    fullName: String,
    fullNameLatin: String = "",
    rank: String,
    registrationNumber: String,
    startDateMillis: Long,
    returnDateMillis: Long,
    isReturnedToDuty: Boolean,
    leaveType: String,
    wilaya: String,
    notes: String
) {
    if (isReadOnlyUser) return
    viewModelScope.launch {
        val previous = if (id != 0L) repository.getPersonnelById(id) else null
        if (previous != null) {
            _lastUndoAction.value = UndoAction.Updated(previous)
        }

        val preservedAddedAt = previous?.addedAtMillis?.takeIf { it > 0L } ?: System.currentTimeMillis()
        val entity = Personnel(
            id = id,
            fullName = fullName,
            fullNameLatin = fullNameLatin,
            rank = normalizeRank(rank),
            registrationNumber = registrationNumber,
            startDateMillis = startDateMillis,
            returnDateMillis = returnDateMillis,
            isReturnedToDuty = isReturnedToDuty,
            leaveType = leaveType,
            wilaya = normalizeWilaya(wilaya),
            notes = notes,
            addedAtMillis = preservedAddedAt,
            isPinned = previous?.isPinned ?: false,
            pinnedAtMillis = previous?.pinnedAtMillis ?: 0L,
            isDeleted = previous?.isDeleted ?: false,
            deletedAtMillis = previous?.deletedAtMillis ?: 0L
        )
        val hasValidLeaveDates = entity.startDateMillis > 0L && entity.returnDateMillis > 0L
        if (id == 0L) {
            val newId = repository.insert(entity)
            val insertedEntity = entity.copy(id = newId)
            _lastUndoAction.value = UndoAction.Added(newId)
            if (hasValidLeaveDates) {
                if (!insertedEntity.isReturnedToDuty) {
                    autoRecordLeaveIfNeeded(insertedEntity)
                } else {
                    markLeaveRecordCompleted(insertedEntity)
                }
                LeaveNotificationHelper.notifyLeaveApproved(
                    getApplication(),
                    insertedEntity,
                    currentLanguage.value.code
                )
            }
        } else {
            repository.update(entity)
            syncLeaveRecordForEditedPersonnel(previous, entity)
            if (hasValidLeaveDates) {
                LeaveNotificationHelper.notifyLeaveApproved(
                    getApplication(),
                    entity,
                    currentLanguage.value.code
                )
            }
        }
        notifyLocalDataModified()
    }
}

internal fun PersonnelViewModel.confirmReturnToDutyImpl(id: Long) {
    if (isReadOnlyUser) return
    viewModelScope.launch {
        val previous = repository.getPersonnelById(id)
        if (previous != null) {
            _lastUndoAction.value = UndoAction.ReturnedToDuty(previous)
        }
        repository.confirmReturnToDuty(id)
        if (previous != null) {
            markLeaveRecordCompleted(previous.copy(isReturnedToDuty = true))
        }
        notifyLocalDataModified()
    }
}

internal fun PersonnelViewModel.grantNewLeaveWithTypeImpl(
    personnelId: Long,
    leaveType: String,
    startDateMillis: Long,
    returnDateMillis: Long
) {
    if (isReadOnlyUser) return
    viewModelScope.launch {
        val previous = repository.getPersonnelById(personnelId) ?: return@launch
        val normalizedStart = Personnel.toStartOfDay(startDateMillis)
        val normalizedReturn = maxOf(normalizedStart, Personnel.toStartOfDay(returnDateMillis))
        val todayStart = Personnel.toStartOfDay(System.currentTimeMillis())
        val isFutureScheduled = normalizedStart > todayStart
        val lang = currentLanguage.value

        if (isShortLeaveType(leaveType)) {
            val isCompleted = normalizedReturn < todayStart
            val preview = previous.copy(
                leaveType = leaveType,
                startDateMillis = normalizedStart,
                returnDateMillis = normalizedReturn,
                isReturnedToDuty = isCompleted
            )
            val completedLabel = when (lang) {
                AppLanguage.TAMAZIGHT -> "Yemmed (Yuɣal ɣer umahil)"
                AppLanguage.FRENCH -> "Terminé (Repris le service)"
                AppLanguage.ENGLISH -> "Completed (Returned to duty)"
                AppLanguage.ARABIC -> "مكتملة (مستأنف للعمل)"
            }
            val statusLabel = when {
                isCompleted -> completedLabel
                isFutureScheduled -> AppStrings.get("badge_upcoming", lang)
                else -> preview.status.getCompactBadgeLabel(lang)
            }
            val record = LeaveRecord(
                personnelId = previous.id,
                personnelName = previous.fullName.ifBlank { previous.fullNameLatin },
                personnelNameLatin = previous.fullNameLatin,
                rank = previous.rank,
                registrationNumber = previous.registrationNumber,
                leaveType = leaveType,
                startDateMillis = normalizedStart,
                returnDateMillis = normalizedReturn,
                durationDays = Personnel.inclusiveLeaveDays(normalizedStart, normalizedReturn),
                statusText = statusLabel,
                destinationWilaya = previous.wilaya,
                notes = previous.notes
            )
            repository.insertLeave(record)
            notifyLocalDataModified()
            return@launch
        }

        if (isFutureScheduled) {
            val scheduledRecord = LeaveRecord(
                personnelId = previous.id,
                personnelName = previous.fullName.ifBlank { previous.fullNameLatin },
                personnelNameLatin = previous.fullNameLatin,
                rank = previous.rank,
                registrationNumber = previous.registrationNumber,
                leaveType = leaveType,
                startDateMillis = normalizedStart,
                returnDateMillis = normalizedReturn,
                durationDays = Personnel.inclusiveLeaveDays(normalizedStart, normalizedReturn),
                statusText = AppStrings.get("badge_upcoming", lang),
                destinationWilaya = previous.wilaya,
                notes = previous.notes
            )
            repository.insertLeave(scheduledRecord)
            notifyLocalDataModified()
            return@launch
        }

        _lastUndoAction.value = UndoAction.Updated(previous)
        val updated = previous.copy(
            leaveType = leaveType,
            startDateMillis = normalizedStart,
            returnDateMillis = normalizedReturn,
            isReturnedToDuty = false
        )
        repository.update(updated)

        val record = LeaveRecord(
            personnelId = updated.id,
            personnelName = updated.fullName.ifBlank { updated.fullNameLatin },
            personnelNameLatin = updated.fullNameLatin,
            rank = updated.rank,
            registrationNumber = updated.registrationNumber,
            leaveType = leaveType,
            startDateMillis = normalizedStart,
            returnDateMillis = normalizedReturn,
            durationDays = updated.totalLeaveDays,
            statusText = updated.status.getCompactBadgeLabel(lang),
            destinationWilaya = updated.wilaya,
            notes = updated.notes
        )
        repository.insertLeave(record)
        notifyLocalDataModified()

        LeaveNotificationHelper.notifyLeaveApproved(
            getApplication(),
            updated,
            lang.code
        )
    }
}

internal suspend fun PersonnelViewModel.activateDueScheduledLeavesIfNeededImpl(todayMillisSnapshot: Long) {
    if (isReadOnlyUser || _currentAccessRole.value == AppAccessRole.USER) return
    val anyActivated = repository.activateDueScheduledLeaves(
        lang = currentLanguage.value,
        todayMillisSnapshot = todayMillisSnapshot
    )
    if (anyActivated) {
        notifyLocalDataModified()
    }
}

internal fun PersonnelViewModel.confirmScheduledLeaveAndStartOfficialCountImpl(record: LeaveRecord) {
    if (isReadOnlyUser) return
    viewModelScope.launch {
        val targetPerson = (if (record.personnelId > 0L) {
            repository.getPersonnelById(record.personnelId)
        } else null) ?: if (record.registrationNumber.isNotBlank()) {
            repository.allPersonnel.first().firstOrNull {
                !it.isDeleted && it.registrationNumber.trim().equals(record.registrationNumber.trim(), ignoreCase = true)
            }
        } else {
            null
        } ?: return@launch

        val lang = currentLanguage.value
        val todayStart = Personnel.toStartOfDay(System.currentTimeMillis())
        val origStart = Personnel.toStartOfDay(record.startDateMillis)
        val origReturn = maxOf(origStart, Personnel.toStartOfDay(record.returnDateMillis))
        val spanDays = Personnel.signedDaysBetween(origStart, origReturn).coerceAtLeast(0L)
        val officialStart = if (origStart > todayStart) todayStart else origStart
        val officialReturn = if (origStart > todayStart) {
            val cal = Calendar.getInstance().apply {
                timeInMillis = officialStart
                add(Calendar.DAY_OF_YEAR, spanDays.toInt())
            }
            Personnel.toStartOfDay(cal.timeInMillis)
        } else {
            origReturn
        }
        val officialDuration = Personnel.inclusiveLeaveDays(officialStart, officialReturn)

        if (isShortLeaveType(record.leaveType)) {
            _lastUndoAction.value = UndoAction.ConfirmedScheduledLeave(
                previousPersonnel = null,
                previousLeave = record
            )
            val preview = targetPerson.copy(
                leaveType = record.leaveType,
                startDateMillis = officialStart,
                returnDateMillis = officialReturn,
                isReturnedToDuty = false
            )
            val updatedRecord = record.copy(
                personnelId = targetPerson.id,
                personnelName = targetPerson.fullName.ifBlank { targetPerson.fullNameLatin },
                personnelNameLatin = targetPerson.fullNameLatin,
                rank = targetPerson.rank,
                registrationNumber = targetPerson.registrationNumber,
                startDateMillis = officialStart,
                returnDateMillis = officialReturn,
                durationDays = officialDuration,
                statusText = preview.status.getCompactBadgeLabel(lang),
                destinationWilaya = targetPerson.wilaya
            )
            repository.updateLeave(updatedRecord)
            notifyLocalDataModified()
            return@launch
        }

        _lastUndoAction.value = UndoAction.ConfirmedScheduledLeave(
            previousPersonnel = targetPerson,
            previousLeave = record
        )
        val updatedPerson = targetPerson.copy(
            leaveType = record.leaveType,
            startDateMillis = officialStart,
            returnDateMillis = officialReturn,
            isReturnedToDuty = false
        )
        repository.update(updatedPerson)

        val updatedRecord = record.copy(
            personnelId = updatedPerson.id,
            personnelName = updatedPerson.fullName.ifBlank { updatedPerson.fullNameLatin },
            personnelNameLatin = updatedPerson.fullNameLatin,
            rank = updatedPerson.rank,
            registrationNumber = updatedPerson.registrationNumber,
            startDateMillis = officialStart,
            returnDateMillis = officialReturn,
            durationDays = officialDuration,
            statusText = updatedPerson.status.getCompactBadgeLabel(lang),
            destinationWilaya = updatedPerson.wilaya
        )
        repository.updateLeave(updatedRecord)
        notifyLocalDataModified()

        LeaveNotificationHelper.notifyLeaveApproved(
            getApplication(),
            updatedPerson,
            lang.code
        )
    }
}

internal fun PersonnelViewModel.extendPersonnelLeaveImpl(
    personnelId: Long,
    newReturnDateMillis: Long,
    reasonNote: String = ""
) {
    if (isReadOnlyUser) return
    viewModelScope.launch {
        val previous = repository.getPersonnelById(personnelId) ?: return@launch
        val lang = currentLanguage.value
        val normalizedStart = if (previous.startDateMillis > 0L) {
            Personnel.toStartOfDay(previous.startDateMillis)
        } else {
            Personnel.toStartOfDay(System.currentTimeMillis())
        }
        val currentReturn = if (previous.returnDateMillis > 0L) {
            Personnel.toStartOfDay(previous.returnDateMillis)
        } else {
            normalizedStart
        }
        val normalizedReturn = maxOf(normalizedStart, Personnel.toStartOfDay(newReturnDateMillis))
        val addedDays = Personnel.signedDaysBetween(currentReturn, normalizedReturn).coerceAtLeast(0L)
        val updatedNotes = formatExtendedNotes(previous.notes, reasonNote, addedDays, lang)

        val matchingLeave = if (previous.startDateMillis > 0L && previous.returnDateMillis > 0L) {
            repository.findMatchingLeave(
                previous.id,
                previous.registrationNumber,
                previous.startDateMillis,
                previous.returnDateMillis
            )
        } else null

        _lastUndoAction.value = UndoAction.ExtendedLeave(
            previousPersonnel = previous,
            previousLeave = matchingLeave
        )

        val updatedPersonnel = previous.copy(
            startDateMillis = normalizedStart,
            returnDateMillis = normalizedReturn,
            isReturnedToDuty = false,
            notes = updatedNotes
        )
        repository.update(updatedPersonnel)

        if (matchingLeave != null) {
            repository.updateLeave(
                matchingLeave.copy(
                    personnelId = updatedPersonnel.id,
                    personnelName = updatedPersonnel.fullName.ifBlank { updatedPersonnel.fullNameLatin },
                    personnelNameLatin = updatedPersonnel.fullNameLatin,
                    rank = updatedPersonnel.rank,
                    registrationNumber = updatedPersonnel.registrationNumber,
                    startDateMillis = normalizedStart,
                    returnDateMillis = normalizedReturn,
                    durationDays = updatedPersonnel.totalLeaveDays,
                    statusText = updatedPersonnel.status.getCompactBadgeLabel(lang),
                    destinationWilaya = updatedPersonnel.wilaya,
                    notes = updatedNotes
                )
            )
        } else {
            repository.insertLeave(
                LeaveRecord(
                    personnelId = updatedPersonnel.id,
                    personnelName = updatedPersonnel.fullName.ifBlank { updatedPersonnel.fullNameLatin },
                    personnelNameLatin = updatedPersonnel.fullNameLatin,
                    rank = updatedPersonnel.rank,
                    registrationNumber = updatedPersonnel.registrationNumber,
                    leaveType = updatedPersonnel.leaveType,
                    startDateMillis = normalizedStart,
                    returnDateMillis = normalizedReturn,
                    durationDays = updatedPersonnel.totalLeaveDays,
                    statusText = updatedPersonnel.status.getCompactBadgeLabel(lang),
                    destinationWilaya = updatedPersonnel.wilaya,
                    notes = updatedNotes
                )
            )
        }

        notifyLocalDataModified()

        LeaveNotificationHelper.notifyLeaveApproved(
            getApplication(),
            updatedPersonnel,
            lang.code
        )
    }
}

internal fun PersonnelViewModel.extendLeaveRecordImpl(
    record: LeaveRecord,
    newReturnDateMillis: Long,
    reasonNote: String = ""
) {
    if (isReadOnlyUser) return
    viewModelScope.launch {
        val lang = currentLanguage.value
        val normalizedStart = Personnel.toStartOfDay(record.startDateMillis)
        val currentReturn = Personnel.toStartOfDay(record.returnDateMillis)
        val normalizedReturn = maxOf(normalizedStart, Personnel.toStartOfDay(newReturnDateMillis))
        val addedDays = Personnel.signedDaysBetween(currentReturn, normalizedReturn).coerceAtLeast(0L)
        val updatedNotes = formatExtendedNotes(record.notes, reasonNote, addedDays, lang)

        val linkedPersonnel = if (record.personnelId > 0L) {
            repository.getPersonnelById(record.personnelId)
        } else null

        if (linkedPersonnel != null &&
            !isShortLeaveType(record.leaveType) &&
            Personnel.toStartOfDay(linkedPersonnel.startDateMillis) == normalizedStart &&
            Personnel.toStartOfDay(linkedPersonnel.returnDateMillis) == currentReturn
        ) {
            val updatedPersonnel = linkedPersonnel.copy(
                returnDateMillis = normalizedReturn,
                isReturnedToDuty = false,
                notes = updatedNotes
            )
            _lastUndoAction.value = UndoAction.ExtendedLeave(
                previousPersonnel = linkedPersonnel,
                previousLeave = record
            )
            repository.update(updatedPersonnel)
            repository.updateLeave(
                record.copy(
                    returnDateMillis = normalizedReturn,
                    durationDays = Personnel.inclusiveLeaveDays(normalizedStart, normalizedReturn),
                    statusText = updatedPersonnel.status.getCompactBadgeLabel(lang),
                    notes = updatedNotes
                )
            )
            LeaveNotificationHelper.notifyLeaveApproved(
                getApplication(),
                updatedPersonnel,
                lang.code
            )
        } else {
            val todayStart = Personnel.toStartOfDay(System.currentTimeMillis())
            val isCompletedShort = isShortLeaveType(record.leaveType) && normalizedReturn < todayStart
            val completedLabel = when (lang) {
                AppLanguage.TAMAZIGHT -> "Yemmed (Yuɣal ɣer umahil)"
                AppLanguage.FRENCH -> "Terminé (Repris le service)"
                AppLanguage.ENGLISH -> "Completed (Returned to duty)"
                AppLanguage.ARABIC -> "مكتملة (مستأنف للعمل)"
            }
            val previewStatus = if (isCompletedShort) {
                completedLabel
            } else {
                Personnel(
                    fullName = record.personnelName,
                    fullNameLatin = record.personnelNameLatin,
                    rank = record.rank,
                    registrationNumber = record.registrationNumber,
                    leaveType = record.leaveType,
                    startDateMillis = normalizedStart,
                    returnDateMillis = normalizedReturn,
                    isReturnedToDuty = false
                ).status.getCompactBadgeLabel(lang)
            }

            _lastUndoAction.value = UndoAction.ExtendedLeave(
                previousPersonnel = null,
                previousLeave = record
            )
            repository.updateLeave(
                record.copy(
                    returnDateMillis = normalizedReturn,
                    durationDays = Personnel.inclusiveLeaveDays(normalizedStart, normalizedReturn),
                    statusText = previewStatus,
                    notes = updatedNotes
                )
            )
        }
        notifyLocalDataModified()
    }
}

private fun formatExtendedNotes(
    existingNotes: String,
    reasonNote: String,
    addedDays: Long,
    lang: AppLanguage
): String {
    val cleanReason = reasonNote.trim()
    if (cleanReason.isBlank()) return existingNotes
    val extPrefix = when (lang) {
        AppLanguage.TAMAZIGHT -> "Asiɣzef +$addedDays u"
        AppLanguage.FRENCH -> "Prolong. +$addedDays j"
        AppLanguage.ENGLISH -> "Ext. +$addedDays d"
        AppLanguage.ARABIC -> "تمديد +$addedDays يوم"
    }
    val tagText = "$extPrefix: $cleanReason"
    return if (existingNotes.isBlank()) tagText else "$existingNotes • $tagText"
}

internal fun PersonnelViewModel.deleteLeaveRecordImpl(leave: LeaveRecord) {
    if (isReadOnlyUser) return
    viewModelScope.launch {
        val allBefore = repository.getAllPersonnelIncludingDeletedOnce()
        val linkedPersonnel = allBefore.firstOrNull { p ->
            (leave.personnelId > 0L && p.id == leave.personnelId) ||
                (leave.registrationNumber.isNotBlank() &&
                    p.registrationNumber.trim().equals(leave.registrationNumber.trim(), ignoreCase = true))
        }

        repository.deleteLeaveById(leave.id)
        cloudSyncManager.markLeaveDeletedLocally(leave.id)

        var previousPersonnelSnapshot: Personnel? = null
        if (linkedPersonnel != null &&
            !isShortLeaveType(leave.leaveType) &&
            linkedPersonnel.startDateMillis > 0L &&
            linkedPersonnel.returnDateMillis > 0L &&
            Personnel.toStartOfDay(linkedPersonnel.startDateMillis) == Personnel.toStartOfDay(leave.startDateMillis) &&
            Personnel.toStartOfDay(linkedPersonnel.returnDateMillis) == Personnel.toStartOfDay(leave.returnDateMillis)
        ) {
            previousPersonnelSnapshot = linkedPersonnel
            val todayStart = Personnel.toStartOfDay(System.currentTimeMillis())
            val remainingLeaves = repository.getAllLeavesOnce()
            val nextLatest = Personnel.findLeavesForPersonnel(linkedPersonnel, remainingLeaves)
                .filterNot { isShortLeaveType(it.leaveType) }
                .filter { Personnel.toStartOfDay(it.startDateMillis) <= todayStart }
                .maxWithOrNull(
                    compareBy<LeaveRecord> { it.returnDateMillis }.thenBy { it.createdAtMillis }
                )
            val updatedPersonnel = if (nextLatest != null) {
                linkedPersonnel.copy(
                    leaveType = nextLatest.leaveType,
                    startDateMillis = nextLatest.startDateMillis,
                    returnDateMillis = nextLatest.returnDateMillis,
                    isReturnedToDuty = Personnel.toStartOfDay(nextLatest.returnDateMillis) <= todayStart
                )
            } else {
                linkedPersonnel.copy(
                    startDateMillis = 0L,
                    returnDateMillis = 0L,
                    isReturnedToDuty = true
                )
            }
            repository.update(updatedPersonnel)
        }

        _lastUndoAction.value = UndoAction.DeletedLeave(
            leave = leave,
            previousPersonnel = previousPersonnelSnapshot
        )
        notifyLocalDataModified()
    }
}
