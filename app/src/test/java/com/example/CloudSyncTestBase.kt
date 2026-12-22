package com.example

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.example.cloud.AdminAccessRequest
import com.example.cloud.AdminAccountStatus
import com.example.cloud.AdminActivationCodeEntry
import com.example.cloud.AdminActivationCodec
import com.example.cloud.ApprovedAdminRecord
import com.example.cloud.CloudSyncPhase
import com.example.cloud.FirestoreCloudSyncManager
import com.example.cloud.FirestoreSyncMapper
import com.example.cloud.SyncedAppSettings
import com.example.cloud.UserWorkspaceBinding
import com.example.cloud.WorkspaceActivationCodec
import com.example.cloud.WorkspaceActivationConfig
import com.example.cloud.WorkspaceMember
import com.example.cloud.WorkspaceMemberStatus
import com.example.data.AppDatabase
import com.example.data.AppThemeMode
import com.example.data.LeaveRecord
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.example.data.PersonnelRepository
import com.example.data.SettingsManager
import com.example.ui.AppAccessRole
import com.example.ui.PersonnelViewModel
import com.example.util.AppLanguage
import com.example.util.AppStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

abstract class CloudSyncTestBase {

    protected lateinit var context: Context
    protected lateinit var application: Application

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        application = ApplicationProvider.getApplicationContext()
        runBlocking(Dispatchers.IO) {
            AppDatabase.getDatabase(context).clearAllTables()
        }
        SettingsManager(context).apply {
            isAdminPasswordVerified = false
            savedAccessRole = ""
            language = "ar"
            dutyThresholdDays = 45
            settingsUpdatedAtMillis = 0L
            clearUserWorkspaceBinding()
            isUserPersonaLocked = false
            userSettings.selectedUserPersonnelId = 0L
        }
    }
}
