package com.example.ui

import androidx.lifecycle.viewModelScope
import com.example.cloud.FirestoreSyncMapper
import com.example.data.Personnel
import com.example.data.SettingsProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal fun PersonnelViewModel.undoImpl() {
    if (isReadOnlyUser) return
    val action = lastUndoAction.value ?: return
    viewModelScope.launch {
        when (action) {
            is UndoAction.Deleted -> {
                cloudSyncManager.clearPendingPersonnelDeletion(action.personnel.id)
                val existing = repository.getPersonnelById(action.personnel.id)
                if (existing != null) {
                    repository.restoreFromTrash(action.personnel.id)
                } else {
                    repository.insert(action.personnel.copy(isDeleted = false, deletedAtMillis = 0L))
                }
            }
            is UndoAction.Updated -> {
                repository.update(action.previous)
            }
            is UndoAction.Added -> {
                val p = repository.getPersonnelById(action.id)
                if (p != null) {
                    cloudSyncManager.markPersonnelDeletedLocally(p.id)
                    repository.delete(p)
                }
            }
            is UndoAction.ReturnedToDuty -> {
                repository.update(action.previous)
            }
            is UndoAction.ExtendedLeave -> {
                if (action.previousPersonnel != null) {
                    repository.update(action.previousPersonnel)
                }
                if (action.previousLeave != null) {
                    repository.updateLeave(action.previousLeave)
                }
            }
            is UndoAction.DeletedLeave -> {
                cloudSyncManager.clearPendingLeaveDeletion(action.leave.id)
                repository.insertLeave(action.leave)
                if (action.previousPersonnel != null) {
                    repository.update(action.previousPersonnel)
                }
            }
            is UndoAction.ConfirmedScheduledLeave -> {
                if (action.previousPersonnel != null) {
                    repository.update(action.previousPersonnel)
                }
                repository.updateLeave(action.previousLeave)
            }
            is UndoAction.Imported -> {
                val todayStart = dayRefreshTrigger.value
                withContext(Dispatchers.IO) {
                    permanenceSyncMutex.withLock {
                        val currentPersonnelIds = repository.getAllPersonnelIncludingDeletedOnce().map { it.id }
                        val currentPermanenceKeys = repository.getAllPermanenceOnce()
                            .map { FirestoreSyncMapper.permanenceDocId(it) }
                        val restoredPersonnelIds = action.previousList.map { it.id }.toSet()
                        val restoredPermanenceKeys = action.previousPermanence
                            .map { FirestoreSyncMapper.permanenceDocId(it) }
                            .toSet()
                        cloudSyncManager.markPersonnelDeletedLocally(currentPersonnelIds.filter { it !in restoredPersonnelIds })
                        cloudSyncManager.clearPendingPersonnelDeletions(restoredPersonnelIds)
                        cloudSyncManager.markPermanenceDeletedLocally(currentPermanenceKeys.filter { it !in restoredPermanenceKeys })
                        cloudSyncManager.clearPendingPermanenceDeletions(restoredPermanenceKeys)
                        repository.restorePersonnelAndPermanenceSnapshot(
                            personnelList = action.previousList,
                            permanenceList = action.previousPermanence
                        )
                        val activeRestored = action.previousList.filter { !it.isDeleted }
                        val restoredLeaves = repository.getAllLeavesOnce()
                        lastSyncedPermanenceInputSignature = if (action.previousPermanence.isNotEmpty()) {
                            buildPermanenceInputSignature(
                                personnelSnapshot = activeRestored,
                                leavesSnapshot = restoredLeaves,
                                orderSnapshot = action.previousCustomOrderIds,
                                todayStart = todayStart
                            )
                        } else {
                            null
                        }
                    }
                }
                settingsManager.permanenceCustomOrderIds = action.previousCustomOrderIds
                _permanenceCustomOrderIds.value = action.previousCustomOrderIds
            }
        }
        _lastUndoAction.value = null
        notifyLocalDataModified()
    }
}

internal fun PersonnelViewModel.deletePersonnelImpl(personnel: Personnel) {
    if (isReadOnlyUser) return
    viewModelScope.launch {
        val now = System.currentTimeMillis()
        _lastUndoAction.value = UndoAction.Deleted(personnel)
        repository.moveToTrash(personnel.id, now)
        notifyLocalDataModified()
    }
}

internal fun PersonnelViewModel.restorePersonnelFromTrashImpl(personnel: Personnel) {
    if (isReadOnlyUser) return
    viewModelScope.launch {
        repository.restoreFromTrash(personnel.id)
        notifyLocalDataModified()
    }
}

internal fun PersonnelViewModel.restoreAllFromTrashImpl() {
    if (isReadOnlyUser) return
    viewModelScope.launch {
        repository.restoreAllFromTrash()
        notifyLocalDataModified()
    }
}

internal fun PersonnelViewModel.deletePersonnelPermanentlyImpl(personnel: Personnel) {
    if (isReadOnlyUser) return
    viewModelScope.launch {
        cloudSyncManager.markPersonnelDeletedLocally(personnel.id)
        repository.delete(personnel)
        notifyLocalDataModified()
    }
}

internal fun PersonnelViewModel.emptyTrashImpl() {
    if (isReadOnlyUser) return
    viewModelScope.launch {
        val trashedIds = repository.getAllPersonnelIncludingDeletedOnce()
            .filter { it.isDeleted }
            .map { it.id }
        cloudSyncManager.markPersonnelDeletedLocally(trashedIds)
        repository.emptyTrash()
        notifyLocalDataModified()
    }
}

internal fun PersonnelViewModel.togglePinPersonnelImpl(personnel: Personnel) {
    if (personnel.id <= 0L) return
    val isUser = isReadOnlyUser || settingsManager.activeProfile == SettingsProfile.USER
    val currentPinned = allPersonnel.value.firstOrNull { it.id == personnel.id }?.isPinned
        ?: if (isUser) {
            (settingsManager.userSettings.pinnedPersonnelMap[personnel.id] ?: 0L) > 0L
        } else {
            val overrideTs = settingsManager.adminSettings.pinnedPersonnelMap[personnel.id]
            if (overrideTs != null) overrideTs > 0L else personnel.isPinned
        }
    val nextPinned = !currentPinned
    val pinnedAt = if (nextPinned) System.currentTimeMillis() else 0L

    val targetStore = if (isUser) settingsManager.userSettings else settingsManager.adminSettings
    targetStore.setPersonnelPin(personnel.id, nextPinned, pinnedAt)
    localPersonnelPinsFlow.value = targetStore.pinnedPersonnelMap

    if (!isUser) {
        viewModelScope.launch {
            repository.setPinned(personnel.id, nextPinned, pinnedAt)
        }
    }
}
