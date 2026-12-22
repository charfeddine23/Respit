package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.cloud.CloudSyncStatusSnapshot
import com.example.cloud.FirestoreCloudSyncManager
import com.example.data.AppDatabase
import com.example.data.AppThemeMode
import com.example.data.LeaveRecord
import com.example.data.LeaveStatus
import com.example.data.PermanenceAssignment
import com.example.data.PermanenceScheduler
import com.example.data.Personnel
import com.example.data.PersonnelCalendarCalculator
import com.example.data.SettingsManager
import com.example.ui.AdminActivationPhase
import com.example.ui.AdminActivationUiState
import com.example.ui.AppAccessRole
import com.example.ui.PersonnelViewModel
import com.example.ui.UserActivationPhase
import com.example.ui.UserActivationUiState
import com.example.ui.components.AddNewLeaveDialog
import com.example.ui.components.AdminActivationGateScreen
import com.example.ui.components.PersonnelCard
import com.example.ui.components.PersonnelLeaveHistoryDialog
import com.example.ui.components.RoleGateScreen
import com.example.ui.components.UserActivationKeyScreen
import com.example.ui.components.UserPersonaSelectionScreen
import com.example.ui.screens.NotificationScreen
import com.example.ui.screens.PermanenceScreen
import com.example.ui.screens.PersonnelDetailScreen
import com.example.ui.screens.RoomDatabaseScreen
import com.example.util.AppLanguage
import com.example.util.AppStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.Calendar

abstract class PermanenceAndRoleGateTestBase {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    protected val trackedTestVms = mutableListOf<PersonnelViewModel>()

    protected fun createTestVm(context: Context): PersonnelViewModel {
        return PersonnelViewModel(context.applicationContext as Application).also {
            trackedTestVms += it
        }
    }

    @After
    fun tearDownTestViewModels() {
        trackedTestVms.forEach { it.stopPermanenceAutoSyncForTest() }
        trackedTestVms.clear()
    }

    @Before
    fun resetDatabaseAndSettings() {
        tearDownTestViewModels()
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking(Dispatchers.IO) {
            AppDatabase.getDatabase(context).clearAllTables()
        }
        context.getSharedPreferences("app_settings_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("user_app_settings_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        SettingsManager(context).apply {
            permanenceCustomOrderIds = emptyList()
            isAdminPasswordVerified = false
            isAdminLoginSaved = false
            isUserLoginSaved = false
            clearUserLoginCredentials()
            clearAdminLoginCredentials()
            savedAccessRole = ""
            language = "ar"
        }
    }

    protected fun dateMillis(year: Int, monthZeroBased: Int, dayOfMonth: Int): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, dayOfMonth)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    protected fun sampleRosterWithMixedRanks(): List<Personnel> = listOf(
        Personnel(
            id = 1L,
            fullName = "أحمد جندي",
            rank = "جندي - Djoundi / Soldat",
            registrationNumber = "DZ-001",
            startDateMillis = dateMillis(2026, Calendar.JANUARY, 1),
            returnDateMillis = dateMillis(2026, Calendar.JANUARY, 10),
            isReturnedToDuty = true
        ),
        Personnel(
            id = 2L,
            fullName = "كريم جندي",
            rank = "جندي - Djoundi / Soldat",
            registrationNumber = "DZ-002",
            startDateMillis = dateMillis(2026, Calendar.JANUARY, 1),
            returnDateMillis = dateMillis(2026, Calendar.JANUARY, 10),
            isReturnedToDuty = true
        ),
        Personnel(
            id = 3L,
            fullName = "سمير عريف",
            rank = "عريف - Caporal",
            registrationNumber = "DZ-003",
            startDateMillis = dateMillis(2026, Calendar.JANUARY, 1),
            returnDateMillis = dateMillis(2026, Calendar.JANUARY, 10),
            isReturnedToDuty = true
        ),
        Personnel(
            id = 4L,
            fullName = "ياسين عريف",
            rank = "عريف - Caporal",
            registrationNumber = "DZ-004",
            startDateMillis = dateMillis(2026, Calendar.JANUARY, 1),
            returnDateMillis = dateMillis(2026, Calendar.JANUARY, 10),
            isReturnedToDuty = true
        ),
        Personnel(
            id = 5L,
            fullName = "طارق عريف أول",
            rank = "عريف أول - Caporal-Chef",
            registrationNumber = "DZ-005",
            startDateMillis = dateMillis(2026, Calendar.JANUARY, 1),
            returnDateMillis = dateMillis(2026, Calendar.JANUARY, 10),
            isReturnedToDuty = true
        ),
        Personnel(
            id = 6L,
            fullName = "بلال عريف أول",
            rank = "عريف أول - Caporal-Chef",
            registrationNumber = "DZ-006",
            startDateMillis = dateMillis(2026, Calendar.JANUARY, 1),
            returnDateMillis = dateMillis(2026, Calendar.JANUARY, 10),
            isReturnedToDuty = true
        ),
        // Non-eligible ranks that MUST NEVER appear in Permanence du bureau
        Personnel(
            id = 7L,
            fullName = "رشيد رقيب",
            rank = "رقيب - Sergent",
            registrationNumber = "DZ-007",
            startDateMillis = dateMillis(2026, Calendar.JANUARY, 1),
            returnDateMillis = dateMillis(2026, Calendar.JANUARY, 10),
            isReturnedToDuty = true
        ),
        Personnel(
            id = 8L,
            fullName = "وليد نقيب",
            rank = "نقيب - Capitaine",
            registrationNumber = "DZ-008",
            startDateMillis = dateMillis(2026, Calendar.JANUARY, 1),
            returnDateMillis = dateMillis(2026, Calendar.JANUARY, 10),
            isReturnedToDuty = true
        )
    )
}
