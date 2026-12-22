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
class ComposeUiDialogsAndScreensTest : ComposeUiTestBase() {
  @Test
  fun `short leave is recorded directly in history without overriding displayed last leave or duty baseline`() {
    val context = ApplicationProvider.getApplicationContext<android.app.Application>()
    val dbFile = context.getDatabasePath("personnel_leaves_db")
    if (dbFile.exists()) dbFile.delete()

    val db = com.example.data.AppDatabase.getDatabase(context)
    val annualStart = getOffsetDateMillis(-60)
    val annualReturn = getOffsetDateMillis(-45)
    val annualType = com.example.data.algerianLeaveTypes[2] // "عطلة سنوية"
    val initialPerson = Personnel(
      fullName = "عمر بن يوسف",
      fullNameLatin = "Omar Benyoucef",
      rank = "نقيب - Capitaine",
      registrationNumber = "DZ-8888",
      startDateMillis = annualStart,
      returnDateMillis = annualReturn,
      isReturnedToDuty = true,
      leaveType = annualType
    )
    val insertedId = runBlocking {
      val id = db.personnelDao().insert(initialPerson)
      db.leaveRecordDao().insert(
        com.example.data.LeaveRecord(
          personnelId = id,
          personnelName = "عمر بن يوسف",
          personnelNameLatin = "Omar Benyoucef",
          rank = "نقيب - Capitaine",
          registrationNumber = "DZ-8888",
          leaveType = annualType,
          startDateMillis = annualStart,
          returnDateMillis = annualReturn,
          durationDays = 16L,
          statusText = "مكتملة"
        )
      )
      id
    }

    val viewModel = com.example.ui.PersonnelViewModel(context)
    val shortType = com.example.data.algerianLeaveTypes[1] // "إجازة قصيرة"
    val shortStart = getOffsetDateMillis(-1)
    val shortReturn = getOffsetDateMillis(1)

    viewModel.grantNewLeaveWithType(
      personnelId = insertedId,
      leaveType = shortType,
      startDateMillis = shortStart,
      returnDateMillis = shortReturn
    )

    var personAfter: Personnel? = null
    var leaves: List<com.example.data.LeaveRecord> = emptyList()
    repeat(30) {
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      runBlocking {
        personAfter = db.personnelDao().getPersonnelById(insertedId)
        leaves = db.leaveRecordDao().getLeavesForPersonnel(insertedId).first()
      }
      if (leaves.size >= 2) return@repeat
      Thread.sleep(50)
    }

    // Recorded directly in history (السجل)
    assertEquals(2, leaves.size)
    assertTrue(leaves.any { it.leaveType == shortType && it.durationDays == 3L })

    // Does NOT display as the last/active leave in the main UI (الواجهة)
    assertEquals(annualType, personAfter?.leaveType)
    assertEquals(annualStart, personAfter?.startDateMillis)
    assertEquals(annualReturn, personAfter?.returnDateMillis)
    assertEquals(true, personAfter?.isReturnedToDuty)

    // Duty reference still uses the prior Annual Leave (45 days), not the Short Leave
    val dutyInfo = personAfter!!.computeDutyReferenceInfo(leaves)
    assertEquals(annualReturn, dutyInfo.lastLeaveReturnMillis)
    assertEquals(45L, dutyInfo.daysSinceReference)
  }

  @Test
  @Config(qualifiers = "w412dp-h915dp")
  fun `AddEditPersonnelDialog allows saving new personnel without optional leave details`() {
    var savedStart = -1L
    var savedReturn = -1L
    var savedReturned = false
    var savedLeaveType = "UNSET"

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.components.AddEditPersonnelDialog(
          personnelToEdit = null,
          onDismiss = {},
          onSave = { _, _, _, _, _, startMillis, returnMillis, isReturned, leaveType, _, _ ->
            savedStart = startMillis
            savedReturn = returnMillis
            savedReturned = isReturned
            savedLeaveType = leaveType
          },
          currentLang = AppLanguage.ARABIC,
          animationsEnabled = false
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("full_name_input").performTextInput("سمير بلقاسم")
    composeTestRule.onNodeWithTag("reg_number_input").performTextInput("DZ-778899")
    composeTestRule.waitForIdle()

    // Inline quick duration chips should no longer be visible until user opens optional leave dialog
    composeTestRule.onNodeWithTag("quick_duration_chip_8").assertDoesNotExist()
    composeTestRule.onNodeWithTag("open_optional_leave_dialog_btn").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("save_personnel_button").performClick()
    composeTestRule.waitForIdle()

    assertEquals(0L, savedStart)
    assertEquals(0L, savedReturn)
    assertEquals(true, savedReturned)
    assertEquals("", savedLeaveType)
  }

  @Test
  @Config(qualifiers = "w412dp-h915dp")
  fun `AddEditPersonnelDialog luxury wilaya picker filters by number and Arabic name`() {
    var savedWilaya = ""

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.components.AddEditPersonnelDialog(
          personnelToEdit = null,
          onDismiss = {},
          onSave = { _, _, _, _, _, _, _, _, _, wilaya, _ ->
            savedWilaya = wilaya
          },
          currentLang = AppLanguage.ARABIC,
          animationsEnabled = false
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("full_name_input").performTextInput("عادل زروقي")
    composeTestRule.onNodeWithTag("reg_number_input").performTextInput("DZ-310031")

    composeTestRule.onNodeWithTag("wilaya_selector_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("luxury_wilaya_picker_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("wilaya_dropdown_search_input").performTextInput("وهران")
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("wilaya_item_31").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("luxury_wilaya_picker_dialog").assertDoesNotExist()
    composeTestRule.onNodeWithTag("save_personnel_button").performClick()
    composeTestRule.waitForIdle()

    assertTrue(savedWilaya.startsWith("31 - "))
  }

  @Test
  fun `TopBarFadeToBlurOverlay renders cleanly above floating top bar capsule in light and dark modes`() {
    composeTestRule.setContent {
      MyApplicationTheme {
        val layer = rememberGraphicsLayer()
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(112.dp)
        ) {
          TopBarFadeToBlurOverlay(
            modifier = Modifier
              .matchParentSize()
              .testTag("test_top_fade_blur_light"),
            isDarkMode = false,
            backdropLayer = layer
          )
          TopBarFadeToBlurOverlay(
            modifier = Modifier
              .matchParentSize()
              .testTag("test_top_fade_blur_dark"),
            isDarkMode = true,
            backdropLayer = layer
          )
          BottomDockFadeToBlurOverlay(
            modifier = Modifier
              .matchParentSize()
              .testTag("test_bottom_fade_blur_light"),
            isDarkMode = false,
            backdropLayer = layer
          )
          BottomDockFadeToBlurOverlay(
            modifier = Modifier
              .matchParentSize()
              .testTag("test_bottom_fade_blur_dark"),
            isDarkMode = true,
            backdropLayer = layer
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("test_top_fade_blur_light").assertIsDisplayed()
    composeTestRule.onNodeWithTag("test_top_fade_blur_dark").assertIsDisplayed()
    composeTestRule.onNodeWithTag("test_bottom_fade_blur_light").assertIsDisplayed()
    composeTestRule.onNodeWithTag("test_bottom_fade_blur_dark").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w412dp-h915dp")
  fun `RoomDatabaseScreen switches Liquid Glass segmented tabs and opens clear confirmation dialog`() {
    val context = ApplicationProvider.getApplicationContext<android.app.Application>()
    val dbFile = context.getDatabasePath("personnel_leaves_db")
    if (dbFile.exists()) dbFile.delete()

    val viewModel = com.example.ui.PersonnelViewModel(context)

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.RoomDatabaseScreen(
          viewModel = viewModel,
          onBack = {},
          topBarClearance = 16.dp,
          bottomDockClearance = 80.dp
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("room_database_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("room_header_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("room_tab_personnel").assertIsDisplayed()
    composeTestRule.onNodeWithTag("room_tab_leaves").assertIsDisplayed()
    composeTestRule.onNodeWithTag("room_tab_diagnostics").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("room_diagnostics_card").assertIsDisplayed()

    composeTestRule.onNodeWithTag("room_tab_personnel").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("room_clear_tables_btn").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("room_clear_confirm_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("room_clear_cancel_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("room_clear_confirm_dialog").assertDoesNotExist()
  }

  @Test
  @Config(qualifiers = "w412dp-h915dp")
  fun `NotificationScreen displays Liquid Glass shell and opens notification detail popup`() {
    val context = ApplicationProvider.getApplicationContext<android.app.Application>()
    val dbFile = context.getDatabasePath("personnel_leaves_db")
    if (dbFile.exists()) dbFile.delete()

    val db = com.example.data.AppDatabase.getDatabase(context)
    val overduePerson = Personnel(
      fullName = "رشيد بلحاج",
      fullNameLatin = "Rachid Belhadj",
      rank = "نقيب - Capitaine",
      registrationNumber = "1.2026.00001",
      startDateMillis = getOffsetDateMillis(-15),
      returnDateMillis = getOffsetDateMillis(-3),
      isReturnedToDuty = false
    )
    runBlocking { db.personnelDao().insert(overduePerson) }

    val viewModel = com.example.ui.PersonnelViewModel(context)
    repeat(20) {
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      if (viewModel.notifications.value.isNotEmpty()) return@repeat
      Thread.sleep(50)
    }

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.NotificationScreen(
          viewModel = viewModel,
          onBack = {},
          topBarClearance = 16.dp,
          bottomDockClearance = 80.dp
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("notifications_scaffold").assertIsDisplayed()
    composeTestRule.onNodeWithTag("notifications_back_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("notifications_refresh_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("restore_dismissed_button").assertDoesNotExist()
    composeTestRule.onNodeWithText(
      com.example.util.AppStrings.get("notifications_subtitle", com.example.util.AppLanguage.ARABIC)
    ).assertDoesNotExist()
    composeTestRule.onNodeWithText(
      com.example.util.AppStrings.get("notif_summary_urgent", com.example.util.AppLanguage.ARABIC)
    ).assertDoesNotExist()

    val firstNotif = viewModel.notifications.value.firstOrNull()
    assertTrue("Expected overdue notification to be generated", firstNotif != null)
    composeTestRule.onNodeWithTag("notification_card_${firstNotif!!.id}").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("notification_detail_popup").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w412dp-h915dp")
  fun `redesigned Liquid Glass dialogs and BiometricLockScreen render cleanly in RTL Dark Mode`() {
    val trashedPerson = Personnel(
      id = 55L,
      fullName = "محمد الورثيلاني",
      fullNameLatin = "Mohamed El Ouertilani",
      rank = "نقيب - Capitaine",
      registrationNumber = "1.2026.00000",
      startDateMillis = getOffsetDateMillis(-10),
      returnDateMillis = getOffsetDateMillis(-2),
      isReturnedToDuty = true,
      isDeleted = true,
      deletedAtMillis = System.currentTimeMillis()
    )

    val showExport = androidx.compose.runtime.mutableStateOf(true)
    val showTrash = androidx.compose.runtime.mutableStateOf(false)
    val showDev = androidx.compose.runtime.mutableStateOf(false)
    val showThemePicker = androidx.compose.runtime.mutableStateOf(false)
    val showConfirm = androidx.compose.runtime.mutableStateOf(false)
    val showBiometric = androidx.compose.runtime.mutableStateOf(false)

    composeTestRule.setContent {
      MyApplicationTheme(darkTheme = true) {
        if (showExport.value) {
          com.example.ui.components.ExportDialog(
            csvContent = "id,name",
            jsonContent = "[]",
            onExportPdf = {},
            onImportJson = { _, _ -> true to "OK" },
            onDismiss = { showExport.value = false },
            currentLang = AppLanguage.ARABIC,
            isDarkMode = true,
            animationsEnabled = false
          )
        }
        if (showTrash.value) {
          com.example.ui.components.TrashBinDialog(
            trashedPersonnel = listOf(trashedPerson),
            isDarkMode = true,
            currentLang = AppLanguage.ARABIC,
            onRestore = {},
            onRestoreAll = {},
            onDeleteForever = {},
            onEmptyTrash = {},
            onDismiss = { showTrash.value = false },
            animationsEnabled = false
          )
        }
        if (showDev.value) {
          com.example.ui.components.DeveloperInfoDialog(
            currentLang = AppLanguage.ARABIC,
            onDismiss = { showDev.value = false },
            isDarkMode = true,
            animationsEnabled = false
          )
        }
        if (showThemePicker.value) {
          com.example.ui.components.ThemeEnginePickerDialog(
            selectedThemeId = com.example.ui.theme.ThemeEngine.allThemes.first().id,
            isDarkMode = true,
            currentLang = AppLanguage.ARABIC,
            onSelectTheme = {},
            onResetDefault = {},
            onDismiss = { showThemePicker.value = false },
            animationsEnabled = false
          )
        }
        if (showConfirm.value) {
          com.example.ui.components.LiquidGlassConfirmDialog(
            title = "تأكيد",
            message = "هل تريد المتابعة؟",
            confirmText = "نعم",
            cancelText = "إلغاء",
            icon = Icons.Default.Warning,
            isDarkMode = true,
            currentLang = AppLanguage.ARABIC,
            animationsEnabled = false,
            dialogTestTag = "confirm_test_dialog",
            confirmTestTag = "confirm_test_ok",
            cancelTestTag = "confirm_test_cancel",
            onConfirm = { showConfirm.value = false },
            onDismiss = { showConfirm.value = false }
          )
        }
        if (showBiometric.value) {
          com.example.ui.components.BiometricLockScreen(
            onUnlockSuccess = {},
            isDarkMode = true,
            currentLang = AppLanguage.ARABIC,
            animationsEnabled = false
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("export_import_dialog").assertIsDisplayed()
    showExport.value = false
    showTrash.value = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("trash_bin_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("trash_item_55").assertIsDisplayed()

    showTrash.value = false
    showDev.value = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("developer_info_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("developer_whatsapp_button").assertIsDisplayed()

    showDev.value = false
    showThemePicker.value = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("theme_engine_picker_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("theme_engine_search_input").assertIsDisplayed()

    showThemePicker.value = false
    showConfirm.value = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("confirm_test_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("confirm_test_ok").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("confirm_test_dialog").assertDoesNotExist()

    showBiometric.value = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("biometric_lock_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("biometric_unlock_button").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w412dp-h915dp")
  fun `ExtendLeaveDialog selects quick extension days and returns accurate new return date`() {
    val startMillis = getOffsetDateMillis(-5)
    val returnMillis = getOffsetDateMillis(4)
    val person = Personnel(
      id = 77L,
      fullName = "أمين بوزيدي",
      fullNameLatin = "Amine Bouzidi",
      rank = "نقيب - Capitaine",
      registrationNumber = "1.2026.00077",
      startDateMillis = startMillis,
      returnDateMillis = returnMillis,
      isReturnedToDuty = false,
      leaveType = "عطلة سنوية"
    )

    var confirmedReturnMillis = 0L
    var confirmedAddedDays = 0
    var confirmedReason = ""

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.components.ExtendLeaveDialog(
          personnel = person,
          onDismiss = {},
          onConfirmExtend = { newReturn, addedDays, reason ->
            confirmedReturnMillis = newReturn
            confirmedAddedDays = addedDays
            confirmedReason = reason
          },
          currentLang = AppLanguage.ARABIC,
          animationsEnabled = false
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("extend_leave_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("extend_preview_card").assertIsDisplayed()

    composeTestRule.onNodeWithTag("extend_quick_days_7").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("extend_reason_input").performScrollTo().performTextInput("ظروف عائلية")
    composeTestRule.onNodeWithTag("extend_confirm_btn").performClick()

    composeTestRule.waitForIdle()
    assertEquals(7, confirmedAddedDays)
    assertEquals("ظروف عائلية", confirmedReason)
    assertEquals(7L, Personnel.signedDaysBetween(returnMillis, confirmedReturnMillis))
  }

  @Test
  fun `PersonnelCard displays extend button for active leave and hides it on duty`() {
    val activePerson = Personnel(
      id = 301L,
      fullName = "كريم منصوري",
      fullNameLatin = "Karim Mansouri",
      rank = "رقيب - Sergent",
      registrationNumber = "1.2026.00301",
      startDateMillis = getOffsetDateMillis(-3),
      returnDateMillis = getOffsetDateMillis(4),
      isReturnedToDuty = false
    )
    val onDutyPerson = Personnel(
      id = 302L,
      fullName = "سالم وهراني",
      fullNameLatin = "Salem Wahrani",
      rank = "رقيب - Sergent",
      registrationNumber = "1.2026.00302",
      startDateMillis = getOffsetDateMillis(-20),
      returnDateMillis = getOffsetDateMillis(-10),
      isReturnedToDuty = true
    )

    var extendedClicked = false
    composeTestRule.setContent {
      var openedPerson by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf<Personnel?>(null)
      }
      MyApplicationTheme {
        val selected = openedPerson
        if (selected == null) {
          androidx.compose.foundation.layout.Column {
            PersonnelCard(
              personnel = activePerson,
              dutyThresholdDays = 40,
              onOpenDetails = { openedPerson = activePerson },
              animationsEnabled = false
            )
            PersonnelCard(
              personnel = onDutyPerson,
              dutyThresholdDays = 40,
              onOpenDetails = { openedPerson = onDutyPerson },
              animationsEnabled = false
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
            currentLang = AppLanguage.ARABIC,
            isReadOnly = false,
            onBack = { openedPerson = null },
            onConfirmDuty = {},
            onEdit = {},
            onDelete = {},
            onViewHistory = {},
            onExtendLeave = { extendedClicked = true }
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("كريم منصوري").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("personnel_detail_scroll")
      .performScrollToNode(hasTestTag("personnel_extend_btn_301"))
    composeTestRule.onNodeWithTag("personnel_extend_btn_301").assertIsDisplayed().performClick()
    assertTrue(extendedClicked)

    composeTestRule.onNodeWithTag("personnel_detail_back_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("سالم وهراني").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("personnel_extend_btn_302").assertDoesNotExist()
  }
}
