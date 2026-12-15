package com.example

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.Personnel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UnpinRegressionRobolectricTest {

  @get:Rule
  val composeTestRule = createEmptyComposeRule()

  private fun getOffsetDateMillis(daysOffset: Int): Long {
    val c = Calendar.getInstance()
    c.add(Calendar.DAY_OF_YEAR, daysOffset)
    c.set(Calendar.HOUR_OF_DAY, 0)
    c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
  }

  @Test
  fun `Dashboard automatically displays Eligible personnel instead of Pinned, and long-press unpins without clickable pin button`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbFile = context.getDatabasePath("personnel_leaves_db")
    dbFile.parentFile?.mkdirs()
    if (dbFile.exists()) dbFile.delete()

    val db = AppDatabase.getDatabase(context)
    runBlocking {
      val dao = db.personnelDao()
      // Person 1 is Eligible for leave (returned 60 days ago >= 45 threshold), NOT pinned
      dao.insert(
        Personnel(
          id = 1L,
          fullName = "سعيد المستحق",
          fullNameLatin = "Said Eligible",
          rank = "نقيب - Capitaine",
          registrationNumber = "DZ-1001",
          startDateMillis = getOffsetDateMillis(-75),
          returnDateMillis = getOffsetDateMillis(-60),
          isReturnedToDuty = true,
          isPinned = false
        )
      )
      for (i in 2..5) {
        dao.insert(
          Personnel(
            id = i.toLong(),
            fullName = "فرد رقم $i",
            fullNameLatin = "Person $i",
            rank = "رقيب - Sergent",
            registrationNumber = "DZ-100$i",
            startDateMillis = getOffsetDateMillis(-10),
            returnDateMillis = getOffsetDateMillis(i),
            isReturnedToDuty = false,
            isPinned = false
          )
        )
      }
      // Person 6 is returned 20 days ago (< 45 threshold -> NOT eligible), initially pinned
      dao.insert(
        Personnel(
          id = 6L,
          fullName = "فؤاد السادس",
          fullNameLatin = "Fouad Six",
          rank = "عريف - Caporal",
          registrationNumber = "DZ-6006",
          startDateMillis = getOffsetDateMillis(-30),
          returnDateMillis = getOffsetDateMillis(-20),
          isReturnedToDuty = true,
          isPinned = true,
          pinnedAtMillis = 10_000L
        )
      )
    }

    val launchIntent = Intent(context, MainActivity::class.java)
      .putExtra(MainActivity.EXTRA_ROBOLECTRIC_TEST_ROLE, "ADMINISTRATOR")
    ActivityScenario.launch<MainActivity>(launchIntent).use { scenario ->
      composeTestRule.waitForIdle()
      assertEquals(Lifecycle.State.RESUMED, scenario.state)

      composeTestRule.waitUntil(timeoutMillis = 5_000L) {
        composeTestRule.onAllNodesWithTag("dashboard_lazy_column").fetchSemanticsNodes().isNotEmpty()
      }

      // Tapping Eligible status pill filters Home exclusively to Eligible personnel (person 1), hiding person 6
      composeTestRule.onNodeWithTag("home_filter_pill_ELIGIBLE").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("dashboard_lazy_column")
        .performScrollToNode(hasTestTag("personnel_item_1"))
      composeTestRule.onNodeWithTag("personnel_item_1").assertIsDisplayed()
      assertEquals(0, composeTestRule.onAllNodesWithTag("personnel_item_6").fetchSemanticsNodes().size)

      // Tapping card opens full-screen PersonnelDetailScreen (hiding bottom nav dock) and Back returns cleanly
      composeTestRule.onNodeWithTag("personnel_item_1").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("personnel_detail_screen").assertIsDisplayed()
      composeTestRule.onNodeWithTag("bottom_nav_records").assertDoesNotExist()
      composeTestRule.onNodeWithTag("personnel_detail_back_btn").assertIsDisplayed().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("dashboard_lazy_column").assertIsDisplayed()

      // Scroll back to filter pills row, reset to ALL and navigate to Personnel tab to inspect person 6 (still pinned at top of Records)
      composeTestRule.onNodeWithTag("dashboard_lazy_column")
        .performScrollToNode(hasTestTag("home_status_pills_row"))
      composeTestRule.onNodeWithTag("home_filter_pill_ALL").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("bottom_nav_records").performClick()
      composeTestRule.waitUntil(timeoutMillis = 5_000L) {
        composeTestRule.onAllNodesWithTag("records_lazy_column").fetchSemanticsNodes().isNotEmpty()
      }
      composeTestRule.onNodeWithTag("records_lazy_column")
        .performScrollToNode(hasTestTag("personnel_item_6"))
      composeTestRule.waitUntil(timeoutMillis = 5_000L) {
        composeTestRule.onAllNodesWithTag("pinned_badge_6", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
      }

      // Pin badge is purely a visual indicator — NO clickable pin button exists
      composeTestRule.onNodeWithTag("pinned_badge_6", useUnmergedTree = true)
        .assertIsDisplayed()
        .assertHasNoClickAction()

      // Long-press on card (~1400ms) toggles pin off without removing person from DB
      composeTestRule.onNodeWithTag("personnel_item_6").performTouchInput {
        down(center)
        advanceEventTime(1_450L)
        up()
      }
      composeTestRule.mainClock.advanceTimeBy(1_500L)
      composeTestRule.waitForIdle()

      composeTestRule.waitUntil(timeoutMillis = 5_000L) {
        composeTestRule.onAllNodesWithTag("pinned_badge_6", useUnmergedTree = true).fetchSemanticsNodes().isEmpty()
      }

      // Unpinned person 6 remains visible in Personnel tab and active in DB
      composeTestRule.onNodeWithTag("records_lazy_column")
        .performScrollToNode(hasTestTag("personnel_item_6"))
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("personnel_item_6").assertIsDisplayed()
      composeTestRule.onNodeWithText("فؤاد السادس").assertIsDisplayed()

      val active = runBlocking { db.personnelDao().getAllPersonnel().first() }
      assertEquals(6, active.size)
      val person6 = active.first { it.id == 6L }
      assertFalse(person6.isPinned)
      assertFalse(person6.isDeleted)
    }
  }
}
