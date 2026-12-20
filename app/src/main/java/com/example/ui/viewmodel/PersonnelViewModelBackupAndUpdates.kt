package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.cloud.FirestoreSyncMapper
import com.example.data.AppThemeMode
import com.example.data.FullBackupCodec
import com.example.data.LeaveRecord
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.data.formatWilaya
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.AppUpdateManager
import com.example.util.AppUpdateState
import com.example.util.InstallLaunchResult
import com.example.util.PdfExporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale


internal fun PersonnelViewModel.exportPdfImpl(context: Context) {
    if (isReadOnlyUser) return
    val list = if (filteredPersonnel.value.isNotEmpty()) filteredPersonnel.value else allPersonnel.value
    val lang = currentLanguage.value
    viewModelScope.launch {
        try {
            val pdfFile = withContext(Dispatchers.IO) {
                PdfExporter.buildPdfFile(context, list, lang)
            }
            PdfExporter.sharePdfFile(context, pdfFile, lang)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            android.widget.Toast.makeText(
                context,
                e.localizedMessage ?: AppStrings.get("pdf_share_chooser", lang),
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }
}

internal fun PersonnelViewModel.resetToSampleDataImpl() {
    if (isReadOnlyUser) return
    viewModelScope.launch {
        fun getOffsetDateMillis(daysOffset: Int): Long {
            val c = Calendar.getInstance()
            c.add(Calendar.DAY_OF_YEAR, daysOffset)
            c.set(Calendar.HOUR_OF_DAY, 0)
            c.set(Calendar.MINUTE, 0)
            c.set(Calendar.SECOND, 0)
            c.set(Calendar.MILLISECOND, 0)
            return c.timeInMillis
        }

        val seed = listOf(
            Personnel(
                fullName = "عبد الرحمن بلقاسمي",
                fullNameLatin = "Abderrahmane Belkacemi",
                rank = "ملازم أول - Lieutenant",
                registrationNumber = "DZ-160492",
                startDateMillis = getOffsetDateMillis(-7),
                returnDateMillis = getOffsetDateMillis(3),
                isReturnedToDuty = false,
                leaveType = "عطلة سنوية",
                wilaya = "16 - الجزائر - Alger",
                notes = "الكتيبة الأولى - السرية الثانية"
            ),
            Personnel(
                fullName = "محمد الأمين يحياوي",
                fullNameLatin = "Mohamed El Amine Yahiaoui",
                rank = "مساعد رئيسي - Adjudant-Major",
                registrationNumber = "DZ-318920",
                startDateMillis = getOffsetDateMillis(-4),
                returnDateMillis = getOffsetDateMillis(6),
                isReturnedToDuty = false,
                leaveType = "إجازة",
                wilaya = "31 - وهران - Oran",
                notes = "قسم التسيير الإداري"
            ),
            Personnel(
                fullName = "خالد بن عيسى الدراجي",
                fullNameLatin = "Khaled Ben Aissa Deradji",
                rank = "رقيب أول - Sergent-Chef",
                registrationNumber = "DZ-254100",
                startDateMillis = getOffsetDateMillis(-10),
                returnDateMillis = getOffsetDateMillis(0),
                isReturnedToDuty = false,
                leaveType = "إجازة قصيرة",
                wilaya = "25 - قسنطينة - Constantine",
                notes = "سلاح الإشارة والمواصلات"
            ),
            Personnel(
                fullName = "ياسين بوجمعة صوالحي",
                fullNameLatin = "Yacine Boudjemaa Soualhi",
                rank = "مساعد أول - Adjudant-Chef",
                registrationNumber = "DZ-057812",
                startDateMillis = getOffsetDateMillis(-12),
                returnDateMillis = getOffsetDateMillis(-2),
                isReturnedToDuty = false,
                leaveType = "نقاهة",
                wilaya = "05 - باتنة - Batna",
                notes = "فصيل الحراسة والتدخل"
            ),
            Personnel(
                fullName = "حمزة بن زروال الماجري",
                fullNameLatin = "Hamza Ben Zeroual El Madjri",
                rank = "عريف أول - Caporal-Chef",
                registrationNumber = "DZ-194321",
                startDateMillis = getOffsetDateMillis(-60),
                returnDateMillis = getOffsetDateMillis(-50),
                isReturnedToDuty = true,
                leaveType = "عطلة سنوية",
                wilaya = "19 - سطيف - Sétif",
                notes = "الإسناد اللوجيستي (مستحق للإجازة)"
            ),
            Personnel(
                fullName = "فاروق لعريبي الورتيلاني",
                fullNameLatin = "Farouk Laribi El Ouartilani",
                rank = "نقيب - Capitaine",
                registrationNumber = "DZ-098871",
                startDateMillis = getOffsetDateMillis(3),
                returnDateMillis = getOffsetDateMillis(13),
                isReturnedToDuty = false,
                leaveType = "إجازة",
                wilaya = "09 - البليدة - Blida",
                notes = "قيادة الأركان"
            )
        )
        val prevPersonnelIds = repository.getAllPersonnelIncludingDeletedOnce().map { it.id }
        val prevPermanenceKeys = repository.getAllPermanenceOnce().map { FirestoreSyncMapper.permanenceDocId(it) }
        cloudSyncManager.markPersonnelDeletedLocally(prevPersonnelIds)
        cloudSyncManager.markPermanenceDeletedLocally(prevPermanenceKeys)
        repository.clearAndReset(seed)
        notifyLocalDataModified()
    }
}

internal fun PersonnelViewModel.generateCsvContentImpl(): String {
    fun csvCell(value: String): String = PersonnelViewModel.formatCsvCell(value)
    val lang = currentLanguage.value
    val list = allPersonnel.value
    val sb = StringBuilder()
    sb.append('\uFEFF')
    val headers = listOf(
        AppStrings.get("pdf_col_rank", lang),
        AppStrings.get("pdf_col_name", lang),
        AppStrings.get("pdf_col_wilaya", lang),
        AppStrings.get("pdf_col_reg", lang),
        AppStrings.get("pdf_col_start", lang),
        AppStrings.get("pdf_col_return", lang),
        "${AppStrings.get("leave_duration", lang).trimEnd(':', ' ')} (${AppStrings.get("days", lang)})",
        AppStrings.get("status_col_header", lang).trimEnd(':', ' '),
        AppStrings.get("pdf_col_status", lang),
        AppStrings.get("notes_plain", lang)
    )
    sb.append(headers.joinToString(",") { csvCell(it) }).append("\r\n")
    list.forEach { p ->
        val rFormatted = formatRank(p.rank, lang)
        val wFormatted = formatWilaya(p.wilaya, lang, includeCode = false)
        val sFormatted = p.status.getCompactBadgeLabel(lang)
        val cFormatted = p.getCountdownText(lang)
        sb.append(
            listOf(
                csvCell(rFormatted),
                csvCell(p.getLocalizedName(lang)),
                csvCell(wFormatted),
                csvCell(p.registrationNumber),
                csvCell(p.formattedStartDate),
                csvCell(p.formattedReturnDate),
                p.totalLeaveDays.toString(),
                csvCell(sFormatted),
                csvCell(cFormatted),
                csvCell(p.notes)
            ).joinToString(",")
        ).append("\r\n")
    }
    return sb.toString()
}

internal fun PersonnelViewModel.generateJsonContentImpl(): String {
    return FullBackupCodec.exportFullBackupJson(
        personnelList = allPersonnel.value,
        leaveRecords = allLeaves.value,
        stats = stats.value,
        dutyThresholdDays = dutyThresholdDays.value,
        themeMode = currentThemeMode.value,
        themeEngineId = selectedThemeEngineId.value,
        language = currentLanguage.value,
        isDynamicAnimationsEnabled = isDynamicAnimationsEnabled.value,
        isLivingLuxuryMode = isLivingLuxuryMode.value,
        isBiometricEnabled = isBiometricEnabled.value,
        isNoScreenshotEnabled = isNoScreenshotEnabled.value,
        isDriveSyncEnabled = isDriveSyncEnabled.value,
        lastDriveBackupTime = lastDriveBackupTime.value,
        selectedAnalyticsYear = selectedAnalyticsYear.value,
        pinnedNotificationIds = pinnedNotificationIds.value,
        dismissedNotificationIds = dismissedNotificationIds.value,
        recentSearches = recentSearches.value,
        permanenceAssignments = allPermanenceAssignments.value,
        permanenceCustomOrderIds = permanenceCustomOrderIds.value
    )
}

internal fun PersonnelViewModel.importPersonnelFromJsonImpl(
    jsonString: String,
    replaceAll: Boolean = false,
    onComplete: ((Boolean, String) -> Unit)? = null
): Pair<Boolean, String> {
    val lang = currentLanguage.value
    if (isReadOnlyUser) {
        val lockedMsg = AppStrings.get("role_readonly_notice", lang)
        onComplete?.invoke(false, lockedMsg)
        return Pair(false, lockedMsg)
    }
    return try {
        val parsed = FullBackupCodec.parseFullBackupJson(jsonString, replaceAll)
        if (parsed.personnelList.isEmpty() && parsed.leaveRecords.isEmpty()) {
            val emptyMsg = AppStrings.get("import_empty_error", lang)
            onComplete?.invoke(false, emptyMsg)
            return Pair(false, emptyMsg)
        }

        val successMsg = "${AppStrings.get("import_success_prefix", lang)} ${parsed.personnelList.size} ${AppStrings.get("import_records_unit", lang)}"

        viewModelScope.launch {
            try {
                val importedOrderIds = mutableListOf<Long>()
                val todayStart = dayRefreshTrigger.value
                val previousOrderSnapshot = permanenceCustomOrderIds.value
                withContext(Dispatchers.IO) {
                    permanenceSyncMutex.withLock {
                        val previousPersonnelSnapshot = repository.getAllPersonnelIncludingDeletedOnce()
                        val previousPermanenceSnapshot = repository.getAllPermanenceOnce()
                        _lastUndoAction.value = UndoAction.Imported(
                            previousList = previousPersonnelSnapshot,
                            previousPermanence = previousPermanenceSnapshot,
                            previousCustomOrderIds = previousOrderSnapshot
                        )

                        val existingByReg = if (!replaceAll) {
                            previousPersonnelSnapshot
                                .sortedBy { it.isDeleted }
                                .mapNotNull { existing ->
                                    val key = existing.registrationNumber.trim().lowercase(Locale.getDefault())
                                    if (key.isNotBlank()) key to existing else null
                                }
                                .toMap()
                        } else {
                            emptyMap()
                        }

                        if (replaceAll) {
                            cloudSyncManager.markPersonnelDeletedLocally(previousPersonnelSnapshot.map { it.id })
                            repository.clearPersonnel()
                        }

                        val oldIdToNewId = mutableMapOf<Long, Long>()
                        val regToNewId = mutableMapOf<String, Long>()
                        val insertedPersonnel = mutableListOf<Personnel>()

                        parsed.personnelList.forEach { p ->
                            val normRegLower = p.registrationNumber.trim().lowercase(Locale.getDefault())
                            val existingMatch = if (!replaceAll && normRegLower.isNotBlank()) {
                                existingByReg[normRegLower]
                            } else {
                                null
                            }
                            val resolvedId: Long
                            val savedEntity: Personnel
                            if (existingMatch != null) {
                                val mergedEntity = p.copy(
                                    id = existingMatch.id,
                                    addedAtMillis = if (p.addedAtMillis > 0L) p.addedAtMillis else existingMatch.addedAtMillis
                                )
                                repository.update(mergedEntity)
                                resolvedId = existingMatch.id
                                savedEntity = mergedEntity
                            } else {
                                val entityToInsert = if (replaceAll && p.id > 0L) p else p.copy(id = 0L)
                                resolvedId = repository.insert(entityToInsert)
                                savedEntity = entityToInsert.copy(id = resolvedId)
                            }
                            if (p.id > 0L) {
                                oldIdToNewId[p.id] = resolvedId
                            }
                            if (normRegLower.isNotBlank()) {
                                regToNewId[normRegLower] = resolvedId
                            }
                            insertedPersonnel.add(savedEntity)
                        }

                        // Restore archived leave records when present, deduplicating by regNo + dates
                        if (parsed.leaveRecords.isNotEmpty()) {
                            parsed.leaveRecords.forEach { leave ->
                                val mappedPersonnelId = oldIdToNewId[leave.personnelId]
                                    ?: regToNewId[leave.registrationNumber.trim().lowercase(Locale.getDefault())]
                                    ?: leave.personnelId
                                if (leave.startDateMillis > 0L && leave.returnDateMillis > 0L) {
                                    val existsById = mappedPersonnelId > 0L &&
                                        repository.countExactLeave(mappedPersonnelId, leave.startDateMillis, leave.returnDateMillis) > 0
                                    val existsByReg = leave.registrationNumber.isNotBlank() &&
                                        repository.countExactLeaveByReg(leave.registrationNumber, leave.startDateMillis, leave.returnDateMillis) > 0
                                    if (!existsById && !existsByReg) {
                                        repository.insertLeave(leave.copy(id = 0L, personnelId = mappedPersonnelId))
                                    }
                                }
                            }
                        }

                        // Ensure current active/completed leaves for imported personnel are recorded when valid
                        insertedPersonnel.forEach { p ->
                            if (p.startDateMillis > 0L && p.returnDateMillis > 0L) {
                                if (!p.isReturnedToDuty) {
                                    autoRecordLeaveIfNeeded(p)
                                } else {
                                    markLeaveRecordCompleted(p)
                                }
                            }
                        }
                        if (replaceAll) {
                            cloudSyncManager.markPermanenceDeletedLocally(
                                previousPermanenceSnapshot.map { FirestoreSyncMapper.permanenceDocId(it) }
                            )
                            repository.clearAllPermanence()
                        }

                        if (parsed.permanenceAssignments.isNotEmpty()) {
                            val remappedPermanence = parsed.permanenceAssignments.map { pa ->
                                val mappedId = oldIdToNewId[pa.personnelId] ?: pa.personnelId
                                pa.copy(id = 0L, personnelId = mappedId)
                            }
                            repository.upsertPermanenceAll(remappedPermanence)
                        }
                        if (parsed.permanenceAssignments.isNotEmpty() || !parsed.settings?.permanenceCustomOrderIds.isNullOrEmpty()) {
                            parsed.settings?.permanenceCustomOrderIds?.forEach { oldId ->
                                val mapped = oldIdToNewId[oldId] ?: oldId
                                if (mapped > 0L && mapped !in importedOrderIds) {
                                    importedOrderIds += mapped
                                }
                            }
                        }

                        if (parsed.permanenceAssignments.isNotEmpty()) {
                            val activePostImport = repository.getAllPersonnelIncludingDeletedOnce().filter { !it.isDeleted }
                            val leavesPostImport = repository.getAllLeavesOnce()
                            val effectiveOrder = if (replaceAll && importedOrderIds.isNotEmpty()) importedOrderIds else previousOrderSnapshot
                            lastSyncedPermanenceInputSignature = buildPermanenceInputSignature(
                                personnelSnapshot = activePostImport,
                                leavesSnapshot = leavesPostImport,
                                orderSnapshot = effectiveOrder,
                                todayStart = todayStart
                            )
                        }
                    }
                }
                if (replaceAll && importedOrderIds.isNotEmpty()) {
                    settingsManager.permanenceCustomOrderIds = importedOrderIds
                    _permanenceCustomOrderIds.value = importedOrderIds
                }

                // Restore app settings on full-replace import when included in backup
                if (replaceAll) {
                    parsed.settings?.let { s ->
                        s.dutyThresholdDays?.let { setDutyThreshold(it) }
                        s.themeEngineId?.takeIf { it.isNotBlank() }?.let { setThemeEngine(it) }
                            ?: s.themeMode?.let { setThemeMode(AppThemeMode.fromCode(it)) }
                        s.language?.let { setLanguage(AppLanguage.fromCode(it)) }
                        s.isDynamicAnimationsEnabled?.let { setDynamicAnimationsEnabled(it) }
                        s.isLivingLuxuryMode?.let { setLivingLuxuryMode(it) }
                        s.isBiometricEnabled?.let { setBiometricLock(it) }
                        s.isNoScreenshotEnabled?.let { setNoScreenshotEnabled(it) }
                        s.isDriveSyncEnabled?.let { setDriveSyncEnabled(it) }
                        s.lastDriveBackupTime?.takeIf { it > 0L }?.let { updateLastDriveBackup(it) }
                        s.selectedAnalyticsYear?.let { setAnalyticsYear(it) }
                        s.pinnedNotificationIds?.let {
                            _pinnedNotificationIds.value = it
                            settingsManager.pinnedNotificationIds = it
                        }
                        s.dismissedNotificationIds?.let {
                            _dismissedNotificationIds.value = it
                            settingsManager.dismissedNotificationIds = it
                        }
                        s.recentSearches?.let {
                            settingsManager.recentSearches = it
                            _recentSearches.value = it
                        }
                    }
                }
                notifyLocalDataModified()
                onComplete?.invoke(true, successMsg)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                val errMsg = "${AppStrings.get("import_json_error", lang)} ${e.localizedMessage ?: AppStrings.get("import_invalid_data", lang)}"
                onComplete?.invoke(false, errMsg)
            }
        }

        Pair(true, successMsg)
    } catch (e: Exception) {
        val errMsg = "${AppStrings.get("import_json_error", lang)} ${e.localizedMessage ?: AppStrings.get("import_invalid_data", lang)}"
        onComplete?.invoke(false, errMsg)
        Pair(false, errMsg)
    }
}

// ==========================================
// Room Local Database Management Functions
// ==========================================

internal suspend fun PersonnelViewModel.autoRecordLeaveIfNeeded(person: Personnel) {
    val existsForId = if (person.id > 0L) {
        repository.countExactLeave(person.id, person.startDateMillis, person.returnDateMillis) > 0
    } else {
        false
    }
    val existsForReg = repository.countExactLeaveByReg(
        person.registrationNumber,
        person.startDateMillis,
        person.returnDateMillis
    ) > 0
    if (!existsForId && !existsForReg) {
        val lang = currentLanguage.value
        val record = LeaveRecord(
            personnelId = person.id,
            personnelName = person.fullName.ifBlank { person.fullNameLatin },
            personnelNameLatin = person.fullNameLatin,
            rank = person.rank,
            registrationNumber = person.registrationNumber,
            leaveType = person.leaveType,
            startDateMillis = person.startDateMillis,
            returnDateMillis = person.returnDateMillis,
            durationDays = person.totalLeaveDays,
            statusText = person.status.getCompactBadgeLabel(lang),
            destinationWilaya = person.wilaya,
            notes = person.notes
        )
        repository.insertLeave(record)
    }
}

internal suspend fun PersonnelViewModel.syncLeaveRecordForEditedPersonnel(previous: Personnel?, entity: Personnel) {
    val lang = currentLanguage.value
    val completedLabel = when (lang) {
        AppLanguage.TAMAZIGHT -> "Yemmed (Yuɣal ɣer umahil)"
        AppLanguage.FRENCH -> "Terminé (Repris le service)"
        AppLanguage.ENGLISH -> "Completed (Returned to duty)"
        AppLanguage.ARABIC -> "مكتملة (مستأنف للعمل)"
    }
    val statusLabel = if (entity.isReturnedToDuty) {
        completedLabel
    } else {
        entity.status.getCompactBadgeLabel(lang)
    }

    if (previous != null) {
        val matching = repository.findMatchingLeave(
            entity.id,
            previous.registrationNumber,
            previous.startDateMillis,
            previous.returnDateMillis
        ) ?: repository.findMatchingLeave(
            entity.id,
            entity.registrationNumber,
            previous.startDateMillis,
            previous.returnDateMillis
        )
        if (matching != null) {
            repository.updateLeave(
                matching.copy(
                    personnelId = entity.id,
                    personnelName = entity.fullName.ifBlank { entity.fullNameLatin },
                    personnelNameLatin = entity.fullNameLatin,
                    rank = entity.rank,
                    registrationNumber = entity.registrationNumber,
                    leaveType = entity.leaveType,
                    startDateMillis = entity.startDateMillis,
                    returnDateMillis = entity.returnDateMillis,
                    durationDays = entity.totalLeaveDays,
                    statusText = statusLabel,
                    destinationWilaya = entity.wilaya,
                    notes = entity.notes
                )
            )
            return
        }
    }

    if (entity.startDateMillis <= 0L || entity.returnDateMillis <= 0L) {
        return
    }
    if (!entity.isReturnedToDuty) {
        autoRecordLeaveIfNeeded(entity)
    } else {
        markLeaveRecordCompleted(entity)
    }
}

internal suspend fun PersonnelViewModel.markLeaveRecordCompleted(person: Personnel) {
    if (person.startDateMillis <= 0L || person.returnDateMillis <= 0L) return
    val completedLabel = when (currentLanguage.value) {
        AppLanguage.TAMAZIGHT -> "Yemmed (Yuɣal ɣer umahil)"
        AppLanguage.FRENCH -> "Terminé (Repris le service)"
        AppLanguage.ENGLISH -> "Completed (Returned to duty)"
        AppLanguage.ARABIC -> "مكتملة (مستأنف للعمل)"
    }
    val exists = repository.countExactLeave(person.id, person.startDateMillis, person.returnDateMillis) > 0
    if (exists) {
        repository.updateLeaveStatus(
            person.id,
            person.startDateMillis,
            person.returnDateMillis,
            completedLabel
        )
    } else {
        val existsByReg = repository.countExactLeaveByReg(
            person.registrationNumber,
            person.startDateMillis,
            person.returnDateMillis
        ) > 0
        if (!existsByReg) {
            repository.insertLeave(
                LeaveRecord(
                    personnelId = person.id,
                    personnelName = person.fullName.ifBlank { person.fullNameLatin },
                    personnelNameLatin = person.fullNameLatin,
                    rank = person.rank,
                    registrationNumber = person.registrationNumber,
                    leaveType = person.leaveType,
                    startDateMillis = person.startDateMillis,
                    returnDateMillis = person.returnDateMillis,
                    durationDays = person.totalLeaveDays,
                    statusText = completedLabel,
                    destinationWilaya = person.wilaya,
                    notes = person.notes
                )
            )
        }
    }
}

internal fun PersonnelViewModel.deletePersonnelFromRoomImpl(personnel: Personnel) {
    if (isReadOnlyUser) return
    viewModelScope.launch {
        cloudSyncManager.markPersonnelDeletedLocally(personnel.id)
        repository.delete(personnel)
        notifyLocalDataModified()
    }
}

internal fun PersonnelViewModel.clearAllRoomDataImpl() {
    if (isReadOnlyUser) return
    viewModelScope.launch {
        withContext(Dispatchers.IO) {
            permanenceSyncMutex.withLock {
                val prevPersonnelIds = repository.getAllPersonnelIncludingDeletedOnce().map { it.id }
                val prevPermanenceKeys = repository.getAllPermanenceOnce()
                    .map { FirestoreSyncMapper.permanenceDocId(it) }
                cloudSyncManager.markPersonnelDeletedLocally(prevPersonnelIds)
                cloudSyncManager.markPermanenceDeletedLocally(prevPermanenceKeys)
                // Clear personnel and permanence tables; leave records are permanent and can NEVER be deleted
                repository.clearPersonnel()
                repository.clearAllPermanence()
                lastSyncedPermanenceInputSignature = null
            }
        }
        settingsManager.permanenceCustomOrderIds = emptyList()
        _permanenceCustomOrderIds.value = emptyList()
        notifyLocalDataModified()
    }
}

// ==========================================
// In-App GitHub Update & System Installer
// ==========================================

internal fun PersonnelViewModel.openUpdateDialogImpl() {
    _showUpdateDialog.value = true
    val current = _appUpdateState.value
    if (current is AppUpdateState.Idle || current is AppUpdateState.Error) {
        checkForAppUpdate(manual = true)
    }
}

internal fun PersonnelViewModel.checkForAppUpdateImpl(manual: Boolean = true) {
    val current = _appUpdateState.value
    if (current is AppUpdateState.Downloading || current is AppUpdateState.ReadyToInstall) {
        if (manual) _showUpdateDialog.value = true
        return
    }

    val now = System.currentTimeMillis()
    if (!manual) {
        if (current is AppUpdateState.Checking || updateCheckJob?.isActive == true) return
        if (now - lastAutoCheckTimestampMs < 15_000L) return
        lastAutoCheckTimestampMs = now
    } else {
        updateCheckJob?.cancel()
        _showUpdateDialog.value = true
        _appUpdateState.value = AppUpdateState.Checking
    }

    updateCheckJob = viewModelScope.launch {
        val activeJob = coroutineContext[Job]
        val result = AppUpdateManager.checkLatestRelease(BuildConfig.VERSION_NAME)
        if (updateCheckJob !== activeJob) return@launch
        val latestState = _appUpdateState.value
        if (latestState is AppUpdateState.Downloading || latestState is AppUpdateState.ReadyToInstall) {
            return@launch
        }
        if (result is AppUpdateState.UpdateAvailable) {
            lastAvailableUpdate = result
            _appUpdateState.value = result
        } else if (manual) {
            if (result is AppUpdateState.UpToDate) {
                lastAvailableUpdate = null
            }
            _appUpdateState.value = result
        } else if (result is AppUpdateState.UpToDate) {
            lastAvailableUpdate = null
            _appUpdateState.value = result
        }
    }
}

internal fun PersonnelViewModel.startAppUpdateDownloadImpl() {
    val available = (_appUpdateState.value as? AppUpdateState.UpdateAvailable)
        ?: lastAvailableUpdate
        ?: return

    updateDownloadJob?.cancel()
    _appUpdateState.value = AppUpdateState.Downloading(
        versionName = available.versionName,
        downloadedBytes = 0L,
        totalBytes = available.fileSizeBytes,
        progress = 0f
    )

    val app = getApplication<Application>()
    updateDownloadJob = viewModelScope.launch {
        val result = AppUpdateManager.downloadApkInApp(
            context = app,
            downloadUrl = available.downloadUrl,
            versionName = available.versionName,
            expectedSizeBytes = available.fileSizeBytes,
            onProgress = { downloaded, total, progress ->
                _appUpdateState.value = AppUpdateState.Downloading(
                    versionName = available.versionName,
                    downloadedBytes = downloaded,
                    totalBytes = total,
                    progress = progress
                )
            }
        )
        result.fold(
            onSuccess = { apkFile ->
                if (!AppUpdateManager.verifyApkSignatureMatchesCurrentApp(app, apkFile)) {
                    runCatching { apkFile.delete() }
                        .onFailure { err ->
                            if (BuildConfig.DEBUG) android.util.Log.w("PersonnelViewModel", "Failed to delete invalid APK: ${err::class.java.simpleName}")
                        }
                    _appUpdateState.value = AppUpdateState.Error(messageKey = "update_signature_mismatch")
                    return@fold
                }
                val needsPerm = !AppUpdateManager.canInstallPackages(app)
                _appUpdateState.value = AppUpdateState.ReadyToInstall(
                    versionName = available.versionName,
                    apkFile = apkFile,
                    requiresPermission = needsPerm
                )
                if (!needsPerm) {
                    installDownloadedApk()
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                _appUpdateState.value = AppUpdateState.Error(
                    messageKey = "update_download_failed",
                    detail = error.localizedMessage
                )
            }
        )
    }
}

internal fun PersonnelViewModel.cancelAppUpdateDownloadImpl() {
    updateDownloadJob?.cancel()
    updateDownloadJob = null
    _appUpdateState.value = lastAvailableUpdate ?: AppUpdateState.Idle
    if (_appUpdateState.value is AppUpdateState.Idle) {
        _showUpdateDialog.value = false
    }
}

internal fun PersonnelViewModel.installDownloadedApkImpl() {
    val ready = _appUpdateState.value as? AppUpdateState.ReadyToInstall ?: return
    val app = getApplication<Application>()
    when (AppUpdateManager.launchSystemPackageInstaller(app, ready.apkFile)) {
        InstallLaunchResult.LAUNCHED_SYSTEM_INSTALLER -> {
            _appUpdateState.value = ready.copy(requiresPermission = false)
        }
        InstallLaunchResult.PERMISSION_REQUIRED -> {
            _appUpdateState.value = ready.copy(requiresPermission = true)
            AppUpdateManager.openInstallPermissionSettings(app)
        }
        InstallLaunchResult.SIGNATURE_MISMATCH -> {
            _appUpdateState.value = AppUpdateState.Error(messageKey = "update_signature_mismatch")
        }
        InstallLaunchResult.FAILED -> {
            _appUpdateState.value = AppUpdateState.Error(messageKey = "update_install_failed")
        }
    }
}

internal fun PersonnelViewModel.refreshInstallPermissionStateImpl() {
    val ready = _appUpdateState.value as? AppUpdateState.ReadyToInstall ?: return
    val app = getApplication<Application>()
    if (ready.requiresPermission && AppUpdateManager.canInstallPackages(app)) {
        _appUpdateState.value = ready.copy(requiresPermission = false)
        installDownloadedApk()
    }
}

internal fun PersonnelViewModel.dismissUpdateDialogImpl() {
    _showUpdateDialog.value = false
}
