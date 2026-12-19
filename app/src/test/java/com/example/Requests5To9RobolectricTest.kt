package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.Personnel
import com.example.data.SettingsManager
import com.example.ui.AppAccessRole
import com.example.ui.PersonnelViewModel
import com.example.ui.components.AddNewLeaveDialog
import com.example.ui.components.InAppUpdateDialog
import com.example.ui.components.UserPersonaPickerDialog
import com.example.ui.components.UserPersonaSelectionScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.AppUpdateState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp")
class Requests5To9RobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Application

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("app_settings_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("user_app_settings_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("app_saved_credentials_vault", Context.MODE_PRIVATE).edit().clear().commit()
        SettingsManager(context).apply {
            isAdminPasswordVerified = false
            isAdminLoginSaved = false
            isUserLoginSaved = false
            savedAccessRole = ""
            language = "ar"
            clearUserLoginCredentials()
            clearAdminLoginCredentials()
        }
        runBlocking(Dispatchers.IO) {
            AppDatabase.getDatabase(context).clearAllTables()
        }
    }

    @Test
    fun inAppUpdateDialog_rendersStableStatesCleanly() {
        composeRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                InAppUpdateDialog(
                    updateState = AppUpdateState.UpdateAvailable(
                        versionName = "2.0.0",
                        releaseTitle = "Respite Pulse 2.0.0",
                        releaseNotes = "Stability & smoothness update",
                        downloadUrl = "https://example.com/app.apk",
                        fileName = "app.apk",
                        fileSizeBytes = 12_000_000L
                    ),
                    isDarkMode = true,
                    animationsEnabled = true,
                    currentLang = AppLanguage.ENGLISH,
                    onStartDownload = {},
                    onCancelDownload = {},
                    onInstallApk = {},
                    onRetryCheck = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("in_app_update_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("update_dialog_close_button").assertIsDisplayed()
    }

    @Test
    fun addNewLeaveDialog_entering18DaysSavesExact18Days() {
        val today = Personnel.toStartOfDay(System.currentTimeMillis())
        val person = Personnel(
            id = 1L,
            fullName = "أمين بن علي",
            fullNameLatin = "Amine Benali",
            rank = "نقيب - Capitaine",
            registrationNumber = "DZ-18",
            startDateMillis = today - TimeUnit.DAYS.toMillis(60),
            returnDateMillis = today - TimeUnit.DAYS.toMillis(45),
            isReturnedToDuty = true
        )
        var savedStart = 0L
        var savedReturn = 0L

        composeRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                AddNewLeaveDialog(
                    personnelList = listOf(person),
                    initialPersonnelId = person.id,
                    currentLang = AppLanguage.ARABIC,
                    isDarkMode = true,
                    onDismiss = {},
                    onOpenAddPersonnel = {},
                    onConfirm = { _, _, startMillis, returnMillis ->
                        savedStart = startMillis
                        savedReturn = returnMillis
                    }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_leave_days_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("add_leave_days_input").performTextInput("18")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("confirm_add_leave_button").performClick()
        composeRule.waitForIdle()

        assertEquals(18L, Personnel.inclusiveLeaveDays(savedStart, savedReturn))
        val dutyCountdown = Personnel.signedDaysBetween(
            Personnel.toStartOfDay(savedReturn),
            Personnel.toStartOfDay(savedStart)
        )
        assertEquals(-18L, dutyCountdown)
    }

    @Test
    fun viewModel_excludesClaimedPersonnelFromSelectionAndBlocksConfirmingClaimedId() {
        val db = AppDatabase.getDatabase(context)
        val today = Personnel.toStartOfDay(System.currentTimeMillis())
        val p1 = Personnel(
            id = 101L,
            fullName = "الأول",
            rank = "عريف - Caporal",
            registrationNumber = "DZ-101",
            startDateMillis = today,
            returnDateMillis = today,
            isReturnedToDuty = true
        )
        val p2 = Personnel(
            id = 102L,
            fullName = "الثاني",
            rank = "عريف - Caporal",
            registrationNumber = "DZ-102",
            startDateMillis = today,
            returnDateMillis = today,
            isReturnedToDuty = true
        )
        runBlocking(Dispatchers.IO) {
            db.personnelDao().insertAll(listOf(p1, p2))
        }

        val vm = PersonnelViewModel(context)
        vm.setClaimedByOtherPersonnelIdsForTest(setOf(101L))
        vm.refreshCloudPersonnelForSelection()

        repeat(40) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            if (vm.cloudSelectionPersonnel.value.isNotEmpty()) return@repeat
            Thread.sleep(25)
        }

        assertEquals(listOf(102L), vm.cloudSelectionPersonnel.value.map { it.id })

        // Attempting to bind an already-claimed ID must be rejected
        vm.completeUserPersonaSelection(101L)
        assertEquals(AppAccessRole.UNSELECTED, vm.currentAccessRole.value)
        assertEquals(
            AppStrings.get("user_select_persona_already_claimed", vm.currentLanguage.value),
            vm.cloudSelectionError.value
        )

        // When all personnel are claimed, list stays empty and shows dedicated message
        vm.setClaimedByOtherPersonnelIdsForTest(setOf(101L, 102L))
        vm.refreshCloudPersonnelForSelection()
        repeat(40) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            if (!vm.isCloudSelectionLoading.value && vm.cloudSelectionPersonnel.value.isEmpty()) return@repeat
            Thread.sleep(25)
        }
        assertTrue(vm.cloudSelectionPersonnel.value.isEmpty())
        assertEquals(
            AppStrings.get("user_select_persona_all_claimed", vm.currentLanguage.value),
            vm.cloudSelectionError.value
        )
    }

    @Test
    fun mandatoryUserPersonaPickerDialog_hidesCloseRequiresSelectionAndProvidesSignOut() {
        val today = Personnel.toStartOfDay(System.currentTimeMillis())
        val available = listOf(
            Personnel(
                id = 201L,
                fullName = "متاح واحد",
                fullNameLatin = "Available One",
                rank = "عريف - Caporal",
                registrationNumber = "DZ-201",
                startDateMillis = today,
                returnDateMillis = today,
                isReturnedToDuty = true
            )
        )
        var signedOut = false
        var dismissed = false
        var confirmedId = 0L

        composeRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                UserPersonaPickerDialog(
                    currentLang = AppLanguage.ENGLISH,
                    isDarkMode = true,
                    personnelList = available,
                    isLoading = false,
                    errorMessage = null,
                    currentSelectedId = 0L,
                    isAdminMode = false,
                    isMandatory = true,
                    onRefresh = {},
                    onConfirmSelection = { confirmedId = it },
                    onSignOut = { signedOut = true },
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("user_persona_picker_dialog").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("user_persona_dialog_close_btn").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("user_persona_dialog_confirm_btn").assertIsNotEnabled()
        composeRule.onNodeWithTag("user_persona_dialog_sign_out_btn").assertIsDisplayed()
        composeRule.onNodeWithText(AppStrings.get("user_select_persona_required_subtitle", AppLanguage.ENGLISH)).assertIsDisplayed()

        // Selecting a personnel enables Confirm
        composeRule.onNodeWithTag("user_persona_dialog_item_201").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("user_persona_dialog_confirm_btn").assertIsEnabled().performClick()
        assertEquals(201L, confirmedId)
        assertFalse(dismissed)

        // Clicking Sign Out triggers escape hatch callback
        composeRule.onNodeWithTag("user_persona_dialog_sign_out_btn").performClick()
        assertTrue(signedOut)
    }

    @Test
    fun userPersonaSelectionScreen_clearsStaleSelectionAndShowsSignOutButton() {
        val today = Personnel.toStartOfDay(System.currentTimeMillis())
        var signedOut = false
        composeRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                UserPersonaSelectionScreen(
                    currentLang = AppLanguage.ENGLISH,
                    isDarkMode = true,
                    personnelList = listOf(
                        Personnel(
                            id = 301L,
                            fullName = "فرد جديد",
                            fullNameLatin = "New Member",
                            rank = "جندي - Djoundi / Soldat",
                            registrationNumber = "DZ-301",
                            startDateMillis = today,
                            returnDateMillis = today,
                            isReturnedToDuty = true
                        )
                    ),
                    isLoading = false,
                    errorMessage = null,
                    initialSelectedId = 999L, // stale/claimed ID
                    onBack = {},
                    onToggleTheme = {},
                    onLanguageChange = {},
                    onRetry = {},
                    onConfirmSelection = {},
                    onSignOut = { signedOut = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("user_persona_confirm_btn").assertIsNotEnabled()
        composeRule.onNodeWithTag("user_persona_sign_out_btn").assertIsDisplayed().performClick()
        assertTrue(signedOut)
    }
}
