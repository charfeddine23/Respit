package com.example

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import com.example.data.LeaveRecord
import com.example.data.Personnel
import com.example.ui.PersonnelViewModel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.ExcelXlsxExporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class MainAppFileLaunchers(
    val driveBackupLauncher: ManagedActivityResultLauncher<String, android.net.Uri?>,
    val driveRestoreLauncher: ManagedActivityResultLauncher<Array<String>, android.net.Uri?>,
    val excelExportLauncher: ManagedActivityResultLauncher<String, android.net.Uri?>
)

@Composable
internal fun rememberMainAppFileLaunchers(
    context: Context,
    scope: CoroutineScope,
    viewModel: PersonnelViewModel,
    allPersonnelList: List<Personnel>,
    allLeavesList: List<LeaveRecord>,
    currentLang: AppLanguage
): MainAppFileLaunchers {
    val driveBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val jsonPayload = viewModel.generateJsonContent()
                val writeResult = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(jsonPayload.toByteArray(Charsets.UTF_8))
                        } ?: error("Cannot open output stream")
                    }
                }
                writeResult.onSuccess {
                    viewModel.updateLastDriveBackup()
                    Toast.makeText(
                        context,
                        AppStrings.get("drive_backup_success", currentLang),
                        Toast.LENGTH_LONG
                    ).show()
                }.onFailure { e ->
                    Toast.makeText(
                        context,
                        "${AppStrings.get("drive_backup_failed", currentLang)}: ${e.localizedMessage}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    val driveRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val readResult = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            stream.bufferedReader(Charsets.UTF_8).readText()
                        } ?: error("Cannot open input stream")
                    }
                }
                readResult.onSuccess { json ->
                    viewModel.importPersonnelFromJson(json, replaceAll = false) { ok, msg ->
                        if (ok) {
                            viewModel.updateLastDriveBackup()
                            Toast.makeText(
                                context,
                                AppStrings.get("drive_restore_success", currentLang),
                                Toast.LENGTH_LONG
                            ).show()
                        } else {
                            Toast.makeText(
                                context,
                                "${AppStrings.get("drive_restore_failed", currentLang)}: $msg",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }.onFailure { e ->
                    Toast.makeText(
                        context,
                        "${AppStrings.get("drive_restore_failed", currentLang)}: ${e.localizedMessage}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    val excelExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        ExcelXlsxExporter.writeWorkbookToUri(
                            context = context,
                            uri = uri,
                            personnelList = allPersonnelList,
                            leaveRecords = allLeavesList,
                            lang = currentLang
                        )
                    }
                }
                if (result.isSuccess) {
                    Toast.makeText(
                        context,
                        AppStrings.get("excel_export_success", currentLang),
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    Toast.makeText(
                        context,
                        "${AppStrings.get("excel_export_failed", currentLang)}: ${result.exceptionOrNull()?.localizedMessage.orEmpty()}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    return MainAppFileLaunchers(
        driveBackupLauncher = driveBackupLauncher,
        driveRestoreLauncher = driveRestoreLauncher,
        excelExportLauncher = excelExportLauncher
    )
}
