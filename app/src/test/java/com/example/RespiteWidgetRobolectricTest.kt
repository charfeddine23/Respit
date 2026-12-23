package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.example.data.SettingsManager
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.widget.RespiteWidgetDataLoader
import com.example.widget.RespiteWidgetProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class RespiteWidgetRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var settings: SettingsManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = AppDatabase.getDatabase(context)
        settings = SettingsManager(context)
        runBlocking {
            db.permanenceDao().clearAll()
            db.leaveRecordDao().clearAll()
            db.personnelDao().clearAll()
        }
        settings.savedAccessRole = "ADMINISTRATOR"
        settings.isAdminLoginSaved = true
        settings.isAdminPasswordVerified = true
        settings.isUserLoginSaved = false
        settings.adminSettings.language = "ar"
        settings.adminSettings.selectedUserPersonnelId = 0L
    }

    @After
    fun tearDown() {
        runBlocking {
            db.permanenceDao().clearAll()
            db.leaveRecordDao().clearAll()
            db.personnelDao().clearAll()
        }
    }

    @Test
    fun widgetLoaderShowsTodayTomorrowDutyLeaveCountsAndNextShift() = runBlocking {
        val now = System.currentTimeMillis()
        val todayStart = Personnel.toStartOfDay(now)
        val tomorrowStart = todayStart + TimeUnit.DAYS.toMillis(1)
        val calToday = Calendar.getInstance().apply { timeInMillis = todayStart }
        val calTomorrow = Calendar.getInstance().apply { timeInMillis = tomorrowStart }

        val p1Id = db.personnelDao().insert(
            Personnel(
                id = 1L,
                fullName = "أحمد بن علي",
                fullNameLatin = "Ahmed Benali",
                rank = "جندي - Djoundi / Soldat",
                registrationNumber = "DZ-101",
                startDateMillis = todayStart - TimeUnit.DAYS.toMillis(30),
                returnDateMillis = todayStart - TimeUnit.DAYS.toMillis(10),
                isReturnedToDuty = true
            )
        )
        val p2Id = db.personnelDao().insert(
            Personnel(
                id = 2L,
                fullName = "كريم مرابط",
                fullNameLatin = "Karim Merabet",
                rank = "عريف - Caporal",
                registrationNumber = "DZ-102",
                startDateMillis = todayStart - TimeUnit.DAYS.toMillis(5),
                returnDateMillis = todayStart + TimeUnit.DAYS.toMillis(10),
                isReturnedToDuty = false
            )
        )
        db.personnelDao().insert(
            Personnel(
                id = 3L,
                fullName = "سفيان قاسمي",
                fullNameLatin = "Sofiane Kasmi",
                rank = "عريف أول - Caporal-Chef",
                registrationNumber = "DZ-103",
                startDateMillis = todayStart - TimeUnit.DAYS.toMillis(20),
                returnDateMillis = todayStart - TimeUnit.DAYS.toMillis(2),
                isReturnedToDuty = false
            )
        )

        val ymToday = String.format(
            java.util.Locale.US,
            "%04d-%02d",
            calToday.get(Calendar.YEAR),
            calToday.get(Calendar.MONTH) + 1
        )
        val ymTomorrow = String.format(
            java.util.Locale.US,
            "%04d-%02d",
            calTomorrow.get(Calendar.YEAR),
            calTomorrow.get(Calendar.MONTH) + 1
        )

        db.permanenceDao().upsertAll(
            listOf(
                PermanenceAssignment(
                    yearMonth = ymToday,
                    dayOfMonth = calToday.get(Calendar.DAY_OF_MONTH),
                    dateMillis = todayStart,
                    dayOfWeek = calToday.get(Calendar.DAY_OF_WEEK),
                    isWeekendDay = false,
                    personnelId = p1Id
                ),
                PermanenceAssignment(
                    yearMonth = ymTomorrow,
                    dayOfMonth = calTomorrow.get(Calendar.DAY_OF_MONTH),
                    dateMillis = tomorrowStart,
                    dayOfWeek = calTomorrow.get(Calendar.DAY_OF_WEEK),
                    isWeekendDay = false,
                    personnelId = p2Id
                )
            )
        )
        settings.adminSettings.selectedUserPersonnelId = p2Id

        val snapshot = RespiteWidgetDataLoader.load(context, nowMillis = now)
        assertTrue(snapshot.isRtl)
        assertEquals("أحمد بن علي", snapshot.todayName)
        assertEquals("كريم مرابط", snapshot.tomorrowName)
        assertTrue(snapshot.hasOverdue)
        assertTrue(snapshot.onLeaveBadge.contains("2"))
        assertTrue(snapshot.onLeaveBadge.contains("1"))
        assertTrue(snapshot.nextDutyLine.contains(AppStrings.get("home_next_permanence_tomorrow", AppLanguage.ARABIC)))

        // Request refresh with no pinned instances should be a safe no-op
        RespiteWidgetProvider.requestRefresh(context)
    }

    @Test
    fun widgetStringsAreLocalizedInAllLanguages() {
        val keys = listOf(
            "widget_tomorrow_duty_label",
            "widget_unassigned",
            "widget_on_leave_fmt",
            "widget_on_leave_overdue_fmt",
            "widget_link_profile_short"
        )
        AppLanguage.entries.forEach { lang ->
            keys.forEach { key ->
                val value = AppStrings.get(key, lang)
                assertFalse("Empty value for $key in $lang", value.isBlank())
                assertNotEquals("Missing translation for $key in $lang", key, value)
            }
        }
    }
}
