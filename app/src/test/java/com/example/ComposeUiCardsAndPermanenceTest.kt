package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.Personnel
import com.example.ui.components.BottomDockFadeToBlurOverlay
import com.example.ui.components.PersonnelCard
import com.example.ui.components.TopBarFadeToBlurOverlay
import com.example.ui.screens.PersonnelDetailScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.AppLanguage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ComposeUiCardsAndPermanenceTest : ComposeUiTestBase() {
  @Test
  fun `extendPersonnelLeave updates Personnel and LeaveRecord and supports undo`() {
    val context = ApplicationProvider.getApplicationContext<android.app.Application>()
    val db = com.example.data.AppDatabase.getDatabase(context)
    val startMillis = getOffsetDateMillis(-4)
    val origReturnMillis = getOffsetDateMillis(3)
    val newReturnMillis = getOffsetDateMillis(8)

    val personId = runBlocking {
      val id = db.personnelDao().insert(
        Personnel(
          fullName = "سمير بن عيسى",
          fullNameLatin = "Samir Benaissa",
          rank = "ملازم - Lieutenant",
          registrationNumber = "1.2026.00501",
          startDateMillis = startMillis,
          returnDateMillis = origReturnMillis,
          isReturnedToDuty = false,
          leaveType = "عطلة سنوية"
        )
      )
      db.leaveRecordDao().insert(
        com.example.data.LeaveRecord(
          personnelId = id,
          personnelName = "سمير بن عيسى",
          personnelNameLatin = "Samir Benaissa",
          rank = "ملازم - Lieutenant",
          registrationNumber = "1.2026.00501",
          leaveType = "عطلة سنوية",
          startDateMillis = startMillis,
          returnDateMillis = origReturnMillis,
          durationDays = Personnel.inclusiveLeaveDays(startMillis, origReturnMillis),
          statusText = "في إجازة"
        )
      )
      id
    }

    val viewModel = com.example.ui.PersonnelViewModel(context)
    viewModel.extendPersonnelLeave(personId, newReturnMillis, "تمديد إداري")

    repeat(30) {
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      val updated = runBlocking { db.personnelDao().getPersonnelById(personId) }
      if (updated != null && updated.returnDateMillis == newReturnMillis) return@repeat
      Thread.sleep(40)
    }

    val extendedPerson = runBlocking { db.personnelDao().getPersonnelById(personId) }!!
    assertEquals(newReturnMillis, extendedPerson.returnDateMillis)
    assertTrue(!extendedPerson.isReturnedToDuty)
    assertTrue(extendedPerson.notes.contains("تمديد إداري"))

    val extendedLeaves = runBlocking { db.leaveRecordDao().getLeavesForPersonnel(personId).first() }
    assertTrue(extendedLeaves.any { it.returnDateMillis == newReturnMillis && it.durationDays == 13L })

    // Verify atomic undo restores both Personnel and LeaveRecord
    viewModel.undo()
    repeat(30) {
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      val reverted = runBlocking { db.personnelDao().getPersonnelById(personId) }
      if (reverted != null && reverted.returnDateMillis == origReturnMillis) return@repeat
      Thread.sleep(40)
    }
    val revertedPerson = runBlocking { db.personnelDao().getPersonnelById(personId) }!!
    assertEquals(origReturnMillis, revertedPerson.returnDateMillis)
    val revertedLeaves = runBlocking { db.leaveRecordDao().getLeavesForPersonnel(personId).first() }
    assertTrue(revertedLeaves.any { it.returnDateMillis == origReturnMillis && it.durationDays == 8L })
  }

  @Test
  fun `extendLeaveRecord on short leave updates only LeaveRecord without overwriting Personnel`() {
    val context = ApplicationProvider.getApplicationContext<android.app.Application>()
    val db = com.example.data.AppDatabase.getDatabase(context)
    val mainStart = getOffsetDateMillis(-20)
    val mainReturn = getOffsetDateMillis(-10)
    val shortStart = getOffsetDateMillis(-1)
    val shortReturn = getOffsetDateMillis(1)
    val shortExtendedReturn = getOffsetDateMillis(4)

    val (personId, shortRecord) = runBlocking {
      val id = db.personnelDao().insert(
        Personnel(
          fullName = "فريد قاسمي",
          fullNameLatin = "Farid Kacemi",
          rank = "عريف أول - Caporal-Chef",
          registrationNumber = "1.2026.00601",
          startDateMillis = mainStart,
          returnDateMillis = mainReturn,
          isReturnedToDuty = true,
          leaveType = "عطلة سنوية"
        )
      )
      val rec = com.example.data.LeaveRecord(
        personnelId = id,
        personnelName = "فريد قاسمي",
        personnelNameLatin = "Farid Kacemi",
        rank = "عريف أول - Caporal-Chef",
        registrationNumber = "1.2026.00601",
        leaveType = "إجازة قصيرة",
        startDateMillis = shortStart,
        returnDateMillis = shortReturn,
        durationDays = Personnel.inclusiveLeaveDays(shortStart, shortReturn),
        statusText = "في إجازة"
      )
      val recId = db.leaveRecordDao().insert(rec)
      id to rec.copy(id = recId)
    }

    val viewModel = com.example.ui.PersonnelViewModel(context)
    viewModel.extendLeaveRecord(shortRecord, shortExtendedReturn, "تأجيل السفر")

    repeat(30) {
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      val updated = runBlocking { db.leaveRecordDao().getAllLeaves().first().firstOrNull { it.id == shortRecord.id } }
      if (updated != null && updated.returnDateMillis == shortExtendedReturn) return@repeat
      Thread.sleep(40)
    }

    val updatedShort = runBlocking { db.leaveRecordDao().getAllLeaves().first().first { it.id == shortRecord.id } }
    assertEquals(shortExtendedReturn, updatedShort.returnDateMillis)
    assertEquals(Personnel.inclusiveLeaveDays(shortStart, shortExtendedReturn), updatedShort.durationDays)

    val untouchedPerson = runBlocking { db.personnelDao().getPersonnelById(personId) }!!
    assertEquals(mainReturn, untouchedPerson.returnDateMillis)
    assertTrue(untouchedPerson.isReturnedToDuty)
  }

  @Test
  @Config(qualifiers = "w412dp-h915dp")
  fun `DashboardPillSearchBar and DashboardQuickActionRow render and respond in English`() {
    var filterOpened = false
    var addPersonnelClicked = false
    var addLeaveClicked = false
    var latestSearch = ""

    composeTestRule.setContent {
      val searchVal = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
      MyApplicationTheme {
        androidx.compose.foundation.layout.Column {
          com.example.ui.components.DashboardPillSearchBar(
            searchQuery = searchVal.value,
            onSearchQueryChange = {
              searchVal.value = it
              latestSearch = it
            },
            onSubmitSearch = {},
            onOpenFilter = { filterOpened = true },
            activeFilterCount = 2,
            isDarkMode = false,
            currentLang = AppLanguage.ENGLISH
          )
          com.example.ui.components.DashboardQuickActionRow(
            urgentCount = 2,
            currentLang = AppLanguage.ENGLISH,
            isDarkMode = false,
            onAddPersonnel = { addPersonnelClicked = true },
            onOpenUrgentAlerts = {},
            onAddLeave = { addLeaveClicked = true }
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("search_field").assertIsDisplayed().performTextInput("Mila")
    composeTestRule.waitForIdle()
    assertEquals("Mila", latestSearch)

    composeTestRule.onNodeWithTag("filter_sort_dialog_button").assertIsDisplayed().performClick()
    assertTrue(filterOpened)

    composeTestRule.onNodeWithTag("action_btn_add_personnel").assertIsDisplayed().performClick()
    assertTrue(addPersonnelClicked)

    composeTestRule.onNodeWithTag("action_btn_add_leave").assertIsDisplayed().performClick()
    assertTrue(addLeaveClicked)
  }

  @Test
  fun `PersonnelCard trailing emerald quick action triggers onQuickAddLeave when on duty and onConfirmDuty when on leave`() {
    val onDutyPerson = Personnel(
      id = 501L,
      fullName = "خالد عطايلية",
      fullNameLatin = "Charfeddine Kahlessenane",
      rank = "نقيب - Capitaine",
      registrationNumber = "1.2026.00501",
      wilaya = "43 - ميلة (Mila)",
      startDateMillis = getOffsetDateMillis(-25),
      returnDateMillis = getOffsetDateMillis(-15),
      isReturnedToDuty = true
    )
    val onLeavePerson = Personnel(
      id = 502L,
      fullName = "أمين بن صالح",
      fullNameLatin = "Amine Bensalah",
      rank = "رقيب - Sergent",
      registrationNumber = "1.2026.00502",
      wilaya = "16 - الجزائر (Alger)",
      startDateMillis = getOffsetDateMillis(-2),
      returnDateMillis = getOffsetDateMillis(5),
      isReturnedToDuty = false
    )

    var quickLeaveTriggered = false
    var confirmDutyTriggered = false

    composeTestRule.setContent {
      var openedPerson by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf<Personnel?>(null)
      }
      MyApplicationTheme {
        val selected = openedPerson
        if (selected == null) {
          androidx.compose.foundation.layout.Column(
            modifier = Modifier.verticalScroll(rememberScrollState())
          ) {
            PersonnelCard(
              personnel = onDutyPerson,
              dutyThresholdDays = 40,
              onOpenDetails = { openedPerson = onDutyPerson },
              animationsEnabled = false,
              currentLang = AppLanguage.ENGLISH
            )
            PersonnelCard(
              personnel = onLeavePerson,
              dutyThresholdDays = 40,
              onOpenDetails = { openedPerson = onLeavePerson },
              animationsEnabled = false,
              currentLang = AppLanguage.ENGLISH
            )
          }
        } else {
          PersonnelDetailScreen(
            personnel = selected,
            dutyThresholdDays = 40,
            effectiveDaysSinceDuty = selected.daysSinceDutyReturn,
            lastShortLeaveInfo = null,
            leaveRecordsCount = 1,
            isDarkMode = false,
            animationsEnabled = false,
            currentLang = AppLanguage.ENGLISH,
            isReadOnly = false,
            onBack = { openedPerson = null },
            onConfirmDuty = { if (selected.id == 502L) confirmDutyTriggered = true },
            onEdit = {},
            onDelete = {},
            onViewHistory = {},
            onQuickAddLeave = { if (selected.id == 501L) quickLeaveTriggered = true }
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Charfeddine Kahlessenane").assertIsDisplayed()
    composeTestRule.onNodeWithText("On Duty", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("personnel_wilaya_501", useUnmergedTree = true).assertIsDisplayed()

    composeTestRule.onNodeWithTag("personnel_item_501").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("personnel_detail_scroll")
      .performScrollToNode(hasTestTag("personnel_quick_action_501"))
    composeTestRule.onNodeWithTag("personnel_quick_action_501").assertIsDisplayed().performClick()
    assertTrue(quickLeaveTriggered)

    // Go back and open second person's full detail screen
    composeTestRule.onNodeWithTag("personnel_detail_back_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("personnel_item_502").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("personnel_detail_scroll")
      .performScrollToNode(hasTestTag("personnel_quick_action_502"))
    composeTestRule.onNodeWithTag("personnel_quick_action_502").assertIsDisplayed().performClick()
    assertTrue(confirmDutyTriggered)
  }

  @Test
  fun `PersonnelCard displays effectiveDaysSinceDuty counter tile instead of wilaya code and shows lastShortLeaveInfo`() {
    val personOnDuty = Personnel(
      id = 601L,
      fullName = "شرف الدين قحلسنان",
      fullNameLatin = "Charfeddine Kahlessenane",
      rank = "عريف أول - Caporal-Chef",
      registrationNumber = "2014.430.01219",
      wilaya = "43 - ميلة (Mila)",
      startDateMillis = getOffsetDateMillis(-29),
      returnDateMillis = getOffsetDateMillis(-19),
      isReturnedToDuty = true
    )
    val shortLeaveRecord = com.example.data.LeaveRecord(
      id = 91L,
      personnelId = 601L,
      personnelName = "شرف الدين قحلسنان",
      rank = "عريف أول - Caporal-Chef",
      registrationNumber = "2014.430.01219",
      leaveType = "إجازة قصيرة",
      startDateMillis = getOffsetDateMillis(-10),
      returnDateMillis = getOffsetDateMillis(-7),
      durationDays = 4L,
      statusText = "منتهية",
      destinationWilaya = "43 - ميلة"
    )
    val shortLeaveInfo = com.example.data.LastShortLeaveInfo(
      record = shortLeaveRecord,
      daysCounter = 7L,
      isCurrentlyOnShortLeave = false,
      isReturningToday = false
    )
    val personOnLeave = Personnel(
      id = 602L,
      fullName = "كريم بن ناصر",
      fullNameLatin = "Karim Bennacer",
      rank = "رقيب - Sergent",
      registrationNumber = "2018.160.00441",
      wilaya = "16 - الجزائر - Alger",
      startDateMillis = getOffsetDateMillis(-5),
      returnDateMillis = getOffsetDateMillis(5),
      isReturnedToDuty = false
    )

    composeTestRule.setContent {
      var openedPerson by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf<Personnel?>(null)
      }
      MyApplicationTheme {
        val selected = openedPerson
        if (selected == null) {
          androidx.compose.foundation.layout.Column(
            modifier = Modifier.verticalScroll(rememberScrollState())
          ) {
            PersonnelCard(
              personnel = personOnDuty,
              dutyThresholdDays = 45,
              onOpenDetails = { openedPerson = personOnDuty },
              animationsEnabled = false,
              currentLang = AppLanguage.ENGLISH,
              effectiveDaysSinceDuty = 19L,
              lastShortLeaveInfo = shortLeaveInfo
            )
            PersonnelCard(
              personnel = personOnLeave,
              dutyThresholdDays = 45,
              onOpenDetails = { openedPerson = personOnLeave },
              animationsEnabled = false,
              currentLang = AppLanguage.ENGLISH,
              effectiveDaysSinceDuty = -5L
            )
          }
        } else {
          PersonnelDetailScreen(
            personnel = selected,
            dutyThresholdDays = 45,
            effectiveDaysSinceDuty = if (selected.id == 601L) 19L else -5L,
            lastShortLeaveInfo = if (selected.id == 601L) shortLeaveInfo else null,
            leaveRecordsCount = 1,
            isDarkMode = false,
            animationsEnabled = false,
            currentLang = AppLanguage.ENGLISH,
            isReadOnly = false,
            onBack = { openedPerson = null },
            onConfirmDuty = {},
            onEdit = {},
            onDelete = {},
            onViewHistory = {}
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("personnel_days_counter_601", useUnmergedTree = true)
      .assert(androidx.compose.ui.test.hasAnyDescendant(hasText("19")))
    composeTestRule.onNodeWithTag("personnel_short_leave_badge_601", useUnmergedTree = true)
      .assertIsDisplayed()
      .assert(androidx.compose.ui.test.hasAnyDescendant(hasText("Short: 7")))
    composeTestRule.onNodeWithTag("personnel_days_counter_602", useUnmergedTree = true)
      .assert(androidx.compose.ui.test.hasAnyDescendant(hasText("\u200E-5\u200E")))

    // Open full-screen detail page to verify last short leave detail row renders
    composeTestRule.onNodeWithTag("personnel_item_601").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("personnel_detail_scroll")
      .performScrollToNode(hasTestTag("personnel_short_leave_detail_601"))
    composeTestRule.onNodeWithTag("personnel_short_leave_detail_601", useUnmergedTree = true)
      .assertIsDisplayed()
  }

  @Test
  fun `InAppUpdateDialog renders What's New release notes toggle and download CTA`() {
    var downloadStarted = false
    val availableState = com.example.util.AppUpdateState.UpdateAvailable(
      versionName = "9.9.9",
      releaseTitle = "v9.9.9",
      releaseNotes = "- Improved stability\n- Restored counter accuracy",
      downloadUrl = "https://github.com/charfeddine23/Respit/releases/download/v9.9.9/app.apk",
      fileName = "RespitePulse.v9.9.9.apk",
      fileSizeBytes = 12_582_912L
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.components.InAppUpdateDialog(
          updateState = availableState,
          isDarkMode = false,
          animationsEnabled = false,
          currentLang = AppLanguage.ENGLISH,
          onStartDownload = { downloadStarted = true },
          onCancelDownload = {},
          onInstallApk = {},
          onRetryCheck = {},
          onDismiss = {}
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("in_app_update_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("update_dialog_whats_new_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("update_dialog_whats_new_panel").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("- Improved stability\n- Restored counter accuracy").assertIsDisplayed()

    composeTestRule.onNodeWithTag("update_dialog_start_button").performScrollTo().performClick()
    assertTrue(downloadStarted)
  }

  @Test
  fun `HomeNextPermanenceCard and resolveUserNextPermanence display upcoming user shift and weekend span`() {
    val today = Personnel.toStartOfDay(System.currentTimeMillis())
    val dayMs = 86_400_000L
    val soldier = Personnel(
      id = 701L,
      fullName = "أمير بن سالم",
      fullNameLatin = "Amir Bensalem",
      rank = "عريف - Caporal",
      registrationNumber = "1.2026.00701",
      wilaya = "16 - الجزائر (Alger)",
      startDateMillis = today - (20 * dayMs),
      returnDateMillis = today - (10 * dayMs),
      isReturnedToDuty = true
    )
    val weekendStart = today + (2 * dayMs)
    val assignments = listOf(
      com.example.data.PermanenceAssignment(
        yearMonth = com.example.data.PermanenceScheduler.currentYearMonth(weekendStart),
        dayOfMonth = 17,
        dateMillis = weekendStart,
        dayOfWeek = java.util.Calendar.THURSDAY,
        personnelId = soldier.id,
        isWeekendDay = true,
        weekendGroupId = "WG_TEST",
        isLocked = true
      ),
      com.example.data.PermanenceAssignment(
        yearMonth = com.example.data.PermanenceScheduler.currentYearMonth(weekendStart + dayMs),
        dayOfMonth = 18,
        dateMillis = weekendStart + dayMs,
        dayOfWeek = java.util.Calendar.FRIDAY,
        personnelId = soldier.id,
        isWeekendDay = true,
        weekendGroupId = "WG_TEST",
        isLocked = true
      ),
      com.example.data.PermanenceAssignment(
        yearMonth = com.example.data.PermanenceScheduler.currentYearMonth(weekendStart + (2 * dayMs)),
        dayOfMonth = 19,
        dateMillis = weekendStart + (2 * dayMs),
        dayOfWeek = java.util.Calendar.SATURDAY,
        personnelId = soldier.id,
        isWeekendDay = true,
        weekendGroupId = "WG_TEST",
        isLocked = true
      )
    )

    val resolved = com.example.ui.components.resolveUserNextPermanence(
      targetPersonnel = soldier,
      allPersonnel = listOf(soldier),
      allLeaves = emptyList(),
      allPermanenceAssignments = assignments,
      customOrderIds = emptyList(),
      todayMillis = today
    )
    assertTrue(resolved is com.example.ui.components.UserNextPermanenceStatus.Scheduled)
    val scheduled = resolved as com.example.ui.components.UserNextPermanenceStatus.Scheduled
    assertEquals(2L, scheduled.daysUntilStart)
    assertTrue(scheduled.isWeekend)
    assertTrue(scheduled.isMultiDayBlock)
    assertTrue(scheduled.isLocked)

    var openedPermanence = false
    var openedPicker = false
    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.components.HomeNextPermanenceCard(
          status = scheduled,
          currentLang = AppLanguage.ENGLISH,
          isDarkMode = false,
          canChangeLinkedPersonnel = true,
          onOpenPermanence = { openedPermanence = true },
          onSelectLinkedPersonnel = { openedPicker = true }
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_next_permanence_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("In 2d").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_next_permanence_link_btn").performClick()
    assertTrue(openedPicker)
    composeTestRule.onNodeWithTag("home_next_permanence_card").performClick()
    assertTrue(openedPermanence)
  }
}
