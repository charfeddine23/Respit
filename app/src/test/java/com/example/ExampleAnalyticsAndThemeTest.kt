package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.LeaveStatus
import com.example.data.Personnel
import com.example.data.algerianLeaveTypes
import com.example.data.algerianRanks
import com.example.data.algerianWilayas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.room.Room
import com.example.data.AppDatabase
import com.example.data.LeaveRecord
import com.example.data.PersonnelRepository
import com.example.data.formatLeaveType
import com.example.data.formatRank
import com.example.data.formatWilaya
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.AppUpdateManager
import com.example.util.AppUpdateState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.robolectric.Robolectric
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleAnalyticsAndThemeTest : ExampleTestBase() {
  @Test
  fun `verify duty counting starts 1 day after last return date and falls back to addedAtMillis only when returnDateMillis is unset`() {
    val added50DaysAgo = getOffsetDateMillis(-50)
    val lastLeaveStart = getOffsetDateMillis(-25)
    val lastLeaveReturn15DaysAgo = getOffsetDateMillis(-15)
    val today = getOffsetDateMillis(0)

    // Case 1: Person has NO returnDateMillis (<= 0) and NO leave records -> falls back to addedAtMillis (50 days)
    val personNoDates = Personnel(
      id = 10L,
      fullName = "عمر بن يوسف",
      rank = "رقيب - Sergent",
      registrationNumber = "DZ-101010",
      startDateMillis = 0L,
      returnDateMillis = 0L,
      isReturnedToDuty = true,
      addedAtMillis = added50DaysAgo
    )
    val noDateInfo = personNoDates.computeDutyReferenceInfo(emptyList(), today)
    assertEquals(com.example.data.ReferenceDateSource.PERSONNEL_ADDED_DATE, noDateInfo.source)
    assertEquals(added50DaysAgo, noDateInfo.referenceDateMillis)
    assertEquals(50L, noDateInfo.daysSinceReference)
    assertTrue(personNoDates.isEligibleForLeave(45, emptyList(), today))

    // Case 2: Person added directly as On Duty with returnDateMillis = 12 days ago and NO LeaveRecord yet
    // -> must count from returnDateMillis (12 days), NOT addedAtMillis (0 days)
    val directOnDuty = Personnel(
      id = 11L,
      fullName = "عمر بن يوسف",
      rank = "رقيب - Sergent",
      registrationNumber = "DZ-101011",
      startDateMillis = getOffsetDateMillis(-22),
      returnDateMillis = getOffsetDateMillis(-12),
      isReturnedToDuty = true,
      addedAtMillis = today
    )
    val directInfo = directOnDuty.computeDutyReferenceInfo(emptyList(), today)
    assertEquals(com.example.data.ReferenceDateSource.LAST_LEAVE_RETURN, directInfo.source)
    assertEquals(getOffsetDateMillis(-12), directInfo.referenceDateMillis)
    assertEquals(12L, directInfo.daysSinceReference)
    // Day of return -> 0; 1 day after return -> 1; early return before return date -> clamped to 0
    assertEquals(0L, directOnDuty.computeDutyReferenceInfo(emptyList(), getOffsetDateMillis(-12)).daysSinceReference)
    assertEquals(1L, directOnDuty.computeDutyReferenceInfo(emptyList(), getOffsetDateMillis(-11)).daysSinceReference)
    assertEquals(0L, directOnDuty.computeDutyReferenceInfo(emptyList(), getOffsetDateMillis(-15)).daysSinceReference)

    // Case 3: Person HAS leave records -> count starts from returnDateMillis of latest leave (15 days)
    val leaves = listOf(
      LeaveRecord(
        id = 1L,
        personnelId = 99L, // even if personnelId changed, registrationNumber matches
        personnelName = "عمر بن يوسف",
        rank = "رقيب - Sergent",
        registrationNumber = "DZ-101010",
        leaveType = "إجازة",
        startDateMillis = getOffsetDateMillis(-40),
        returnDateMillis = getOffsetDateMillis(-30),
        durationDays = 10L
      ),
      LeaveRecord(
        id = 2L,
        personnelId = 10L,
        personnelName = "عمر بن يوسف",
        rank = "رقيب - Sergent",
        registrationNumber = "DZ-101010",
        leaveType = "عطلة سنوية",
        startDateMillis = lastLeaveStart,
        returnDateMillis = lastLeaveReturn15DaysAgo,
        durationDays = 10L
      )
    )
    val withLeaveInfo = personNoDates.computeDutyReferenceInfo(leaves, today)
    assertEquals(com.example.data.ReferenceDateSource.LAST_LEAVE_RETURN, withLeaveInfo.source)
    assertEquals(lastLeaveReturn15DaysAgo, withLeaveInfo.referenceDateMillis)
    assertEquals(15L, withLeaveInfo.daysSinceReference)
    assertTrue(!personNoDates.isEligibleForLeave(45, leaves, today))
  }

  @Test
  fun `verify LeaveAnalyticsCalculator monthly rank and per-personnel annual statistics`() {
    fun dateInYear(year: Int, monthZeroBased: Int, day: Int): Long {
      return Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, monthZeroBased)
        set(Calendar.DAY_OF_MONTH, day)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }.timeInMillis
    }

    val targetYear = 2026
    val today = dateInYear(2026, Calendar.JUNE, 20)

    val p1 = Personnel(
      id = 1L,
      fullName = "أحمد منصور",
      rank = "نقيب - Capitaine",
      registrationNumber = "DZ-111",
      startDateMillis = dateInYear(2026, Calendar.MARCH, 1),
      returnDateMillis = dateInYear(2026, Calendar.MARCH, 11),
      isReturnedToDuty = true,
      addedAtMillis = dateInYear(2025, Calendar.JANUARY, 10)
    )
    val p2 = Personnel(
      id = 2L,
      fullName = "سمير بن علي",
      rank = "رقيب أول - Sergent-Chef",
      registrationNumber = "DZ-222",
      startDateMillis = 0L,
      returnDateMillis = 0L,
      isReturnedToDuty = true,
      addedAtMillis = dateInYear(2026, Calendar.APRIL, 1) // 80 days before June 20
    )

    val leaves = listOf(
      LeaveRecord(
        id = 1L,
        personnelId = 1L,
        personnelName = p1.fullName,
        rank = p1.rank,
        registrationNumber = p1.registrationNumber,
        leaveType = "إجازة",
        startDateMillis = dateInYear(2026, Calendar.JANUARY, 5),
        returnDateMillis = dateInYear(2026, Calendar.JANUARY, 12),
        durationDays = 7L
      ),
      LeaveRecord(
        id = 2L,
        personnelId = 1L,
        personnelName = p1.fullName,
        rank = p1.rank,
        registrationNumber = p1.registrationNumber,
        leaveType = "عطلة سنوية",
        startDateMillis = dateInYear(2026, Calendar.MARCH, 1),
        returnDateMillis = dateInYear(2026, Calendar.MARCH, 11),
        durationDays = 10L
      ),
      LeaveRecord(
        id = 3L,
        personnelId = 1L,
        personnelName = p1.fullName,
        rank = p1.rank,
        registrationNumber = p1.registrationNumber,
        leaveType = "نقاهة",
        startDateMillis = dateInYear(2025, Calendar.DECEMBER, 1),
        returnDateMillis = dateInYear(2025, Calendar.DECEMBER, 15),
        durationDays = 14L
      )
    )

    val report = com.example.data.LeaveAnalyticsCalculator.computeReport(
      personnelList = listOf(p1, p2),
      allLeaves = leaves,
      selectedYear = targetYear,
      dutyThresholdDays = 45,
      todayMillis = today
    )

    assertEquals(2, report.totalLeavesInYear)
    assertEquals(17L, report.totalDaysInYear)
    assertEquals(1, report.monthlyStats[Calendar.JANUARY].leaveCount)
    assertEquals(7L, report.monthlyStats[Calendar.JANUARY].totalDays)
    assertEquals(1, report.monthlyStats[Calendar.MARCH].leaveCount)
    assertEquals(10L, report.monthlyStats[Calendar.MARCH].totalDays)
    assertEquals(1, report.rankStats.size)
    assertEquals("نقيب - Capitaine", report.rankStats[0].rankRaw)
    assertEquals(100f, report.rankStats[0].percentage, 0.01f)

    val p1Annual = report.personnelAnnualStats.first { it.registrationNumber == "DZ-111" }
    assertEquals(2, p1Annual.leavesCountInYear)
    assertEquals(17L, p1Annual.totalDaysInYear)
    assertEquals(com.example.data.ReferenceDateSource.LAST_LEAVE_RETURN, p1Annual.referenceSource)
    assertEquals(dateInYear(2026, Calendar.MARCH, 11), p1Annual.referenceDateMillis)

    val p2Annual = report.personnelAnnualStats.first { it.registrationNumber == "DZ-222" }
    assertEquals(0, p2Annual.leavesCountInYear)
    assertEquals(0L, p2Annual.totalDaysInYear)
    assertEquals(com.example.data.ReferenceDateSource.PERSONNEL_ADDED_DATE, p2Annual.referenceSource)
    assertEquals(80L, p2Annual.daysSinceReference)
    assertTrue(p2Annual.isEligible)
  }

  @Test
  fun `verify Room MIGRATION_4_5 preserves existing personnel and populates addedAtMillis`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbFile = context.getDatabasePath("test_mig_4_5.db")
    if (dbFile.exists()) dbFile.delete()

    val sqliteDb = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(dbFile, null)
    sqliteDb.execSQL(
      """
      CREATE TABLE IF NOT EXISTS personnel (
        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
        fullName TEXT NOT NULL,
        rank TEXT NOT NULL,
        registrationNumber TEXT NOT NULL,
        startDateMillis INTEGER NOT NULL,
        returnDateMillis INTEGER NOT NULL,
        isReturnedToDuty INTEGER NOT NULL,
        leaveType TEXT NOT NULL,
        wilaya TEXT NOT NULL,
        notes TEXT NOT NULL
      )
      """.trimIndent()
    )
    sqliteDb.execSQL(
      """
      CREATE TABLE IF NOT EXISTS leave_records (
        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
        personnelId INTEGER NOT NULL,
        personnelName TEXT NOT NULL,
        rank TEXT NOT NULL,
        registrationNumber TEXT NOT NULL,
        leaveType TEXT NOT NULL,
        startDateMillis INTEGER NOT NULL,
        returnDateMillis INTEGER NOT NULL,
        durationDays INTEGER NOT NULL,
        statusText TEXT NOT NULL,
        destinationWilaya TEXT NOT NULL,
        notes TEXT NOT NULL,
        createdAtMillis INTEGER NOT NULL
      )
      """.trimIndent()
    )
    sqliteDb.execSQL(
      """
      INSERT INTO personnel (fullName, rank, registrationNumber, startDateMillis, returnDateMillis, isReturnedToDuty, leaveType, wilaya, notes)
      VALUES ('ياسين بلقاسم', 'ملازم - Sous-Lieutenant', 'DZ-4040', 1000, 2000, 1, 'إجازة', '16 - الجزائر - Alger', '')
      """.trimIndent()
    )
    sqliteDb.version = 4
    sqliteDb.close()

    val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, "test_mig_4_5.db")
      .addMigrations(
        AppDatabase.MIGRATION_4_5,
        AppDatabase.MIGRATION_5_6,
        AppDatabase.MIGRATION_6_7,
        AppDatabase.MIGRATION_7_8,
        AppDatabase.MIGRATION_8_9,
        AppDatabase.MIGRATION_9_10,
        AppDatabase.MIGRATION_10_11
      )
      .allowMainThreadQueries()
      .build()

    val list = runBlocking { migratedDb.personnelDao().getAllPersonnel().first() }
    assertEquals(1, list.size)
    assertEquals("ياسين بلقاسم", list[0].fullName)
    assertTrue(list[0].addedAtMillis > 0L)
    migratedDb.close()
    dbFile.delete()
  }

  @Test
  fun `verify ThemeEngine provides all 60 named themes and SettingsManager persists selection`() {
    val expectedNames = listOf(
      "Monokai", "Monokai Pro", "Solarized Dark", "Solarized Light", "One Dark Pro",
      "One Light", "Dracula", "Tomorrow Night Eighties", "Nord", "Night Owl",
      "Bluloco Dark", "Ayu Dark", "Ayu Mirage", "Ayu Light", "Winter is Coming",
      "Zenburn", "SynthWave '84", "Shades of Purple", "LaserWave", "Abyss",
      "Cobalt2", "Red", "Poimandres", "Hopscotch", "Gruvbox Dark",
      "Gruvbox Light", "Oceanic Next", "Base16 Eighties", "Tomorrow Night Blue", "Material Theme (Oceanic)",
      "Material Theme (Palenight)", "Material Theme (Darker)", "Catppuccin (Mocha)", "Kanagawa", "Rose Pine",
      "GitHub Dark", "GitHub Light", "Panda Theme", "Atom One Dark", "Tokyo Night",
      "Obsidian Liquid Glass", "Frosted Arctic Glass", "Cyber Neon Liquid", "Smoked Quartz Glass", "Midnight Velvet Glass",
      "Aurora Borealis Glass", "Crystal Prism Liquid", "Deep Ocean Glass", "Amber Mercury Glass", "Titanium Mist Glass",
      "Holographic Liquid Glass", "Carbon Blur Glass", "Emerald Translucent Glass", "Ultraviolet Frost Glass", "Sapphire Liquid Glass",
      "Pearlescent Dark Glass", "Ruby Refractive Glass", "Chromatic Aberration Glass", "Liquid Mercury Dark", "Bioluminescent Glass"
    )
    assertEquals(60, expectedNames.size)

    val themes = com.example.ui.theme.ThemeEngine.allThemes
    assertEquals(60, themes.size)
    assertEquals(expectedNames, themes.map { it.name })
    assertEquals(60, themes.map { it.id }.distinct().size)

    assertEquals(20, themes.count { it.isLiquidGlass })
    assertEquals(8, themes.count { !it.isDark })

    val context = ApplicationProvider.getApplicationContext<Context>()
    val settings = com.example.data.SettingsManager(context)
    settings.selectedThemeEngineId = "cyber_neon_liquid"
    val reloaded = com.example.data.SettingsManager(context)
    assertEquals("cyber_neon_liquid", reloaded.selectedThemeEngineId)
    val found = com.example.ui.theme.ThemeEngine.findById(reloaded.selectedThemeEngineId)
    assertEquals("Cyber Neon Liquid", found?.name)
    assertTrue(found?.isLiquidGlass == true)
    assertTrue(found?.isDark == true)

    settings.selectedThemeEngineId = ""
  }

  @Test
  fun `verify days counter counts negative during leave (-5 to 0) then positive normally`() {
    val startDate = getOffsetDateMillis(-5)
    val returnDate = getOffsetDateMillis(5)
    val onLeave = Personnel(
      id = 77L,
      fullName = "سعيد بن عمر",
      rank = "رقيب أول - Sergent-Chef",
      registrationNumber = "DZ-770011",
      startDateMillis = startDate,
      returnDateMillis = returnDate,
      isReturnedToDuty = false
    )
    val leaveRecord = LeaveRecord(
      id = 1L,
      personnelId = 77L,
      personnelName = onLeave.fullName,
      rank = onLeave.rank,
      registrationNumber = onLeave.registrationNumber,
      leaveType = "إجازة",
      startDateMillis = startDate,
      returnDateMillis = returnDate,
      durationDays = 10L
    )

    // 5 days before return -> -5
    assertEquals(-5L, onLeave.daysSinceDutyReturn)
    assertEquals(-5L, onLeave.computeDutyReferenceInfo(listOf(leaveRecord), getOffsetDateMillis(0)).daysSinceReference)

    // 1 day before return -> -1
    assertEquals(-1L, onLeave.computeDutyReferenceInfo(listOf(leaveRecord), getOffsetDateMillis(4)).daysSinceReference)

    // On return date -> 0
    assertEquals(0L, onLeave.computeDutyReferenceInfo(listOf(leaveRecord), getOffsetDateMillis(5)).daysSinceReference)

    // 1 day after return -> 1, 3 days after -> 3
    val returned = onLeave.copy(isReturnedToDuty = true)
    assertEquals(1L, returned.computeDutyReferenceInfo(listOf(leaveRecord), getOffsetDateMillis(6)).daysSinceReference)
    assertEquals(3L, returned.computeDutyReferenceInfo(listOf(leaveRecord), getOffsetDateMillis(8)).daysSinceReference)
  }

  @Test
  fun `verify SettingsManager persists Living Breathing Luxury mode`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val settings = com.example.data.SettingsManager(context)
    settings.isLivingLuxuryMode = false
    assertTrue(!settings.isLivingLuxuryMode)

    settings.isLivingLuxuryMode = true
    val reloaded = com.example.data.SettingsManager(context)
    assertTrue(reloaded.isLivingLuxuryMode)

    settings.isLivingLuxuryMode = false
  }

  @Test
  fun `verify Room Trash Bin soft delete restore and emptyTrash persistence`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val inMemoryDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    val repo = PersonnelRepository(inMemoryDb.personnelDao(), inMemoryDb.leaveRecordDao())

    val id1 = repo.insert(
      Personnel(
        fullName = "وليد بن سالم",
        rank = "رقيب - Sergent",
        registrationNumber = "DZ-301",
        startDateMillis = getOffsetDateMillis(-5),
        returnDateMillis = getOffsetDateMillis(5)
      )
    )
    val id2 = repo.insert(
      Personnel(
        fullName = "أمين تواتي",
        rank = "نقيب - Capitaine",
        registrationNumber = "DZ-302",
        startDateMillis = getOffsetDateMillis(-8),
        returnDateMillis = getOffsetDateMillis(2)
      )
    )
    assertEquals(2, repo.allPersonnel.first().size)
    assertEquals(0, repo.trashedCount.first())

    val p1 = repo.allPersonnel.first().first { it.id == id1 }
    val p2 = repo.allPersonnel.first().first { it.id == id2 }

    // Move first to trash -> active list has 1, trash has 1
    repo.moveToTrash(p1.id)
    assertEquals(1, repo.allPersonnel.first().size)
    assertEquals(1, repo.trashedCount.first())
    assertEquals(p1.id, repo.trashedPersonnel.first().first().id)

    // Restore from trash -> active list back to 2, trash empty
    repo.restoreFromTrash(p1.id)
    assertEquals(2, repo.allPersonnel.first().size)
    assertEquals(0, repo.trashedCount.first())

    // Move both to trash, then permanently empty trash
    repo.moveToTrash(p1.id)
    repo.moveToTrash(p2.id)
    assertEquals(0, repo.allPersonnel.first().size)
    assertEquals(2, repo.trashedCount.first())

    repo.emptyTrash()
    assertEquals(0, repo.allPersonnel.first().size)
    assertEquals(0, repo.trashedCount.first())

    inMemoryDb.close()
  }

  @Test
  fun `verify 0_5s hold and directional swipe delete rules for Arabic Left and English Right`() {
    assertEquals(500L, com.example.ui.components.SwipeDeleteGestureHelper.HOLD_ARM_DURATION_MS)

    // Arabic (RTL): swipe LEFT (negative X) deletes
    assertEquals(-1f, com.example.ui.components.SwipeDeleteGestureHelper.expectedDirectionSign(AppLanguage.ARABIC))
    assertTrue(com.example.ui.components.SwipeDeleteGestureHelper.shouldTriggerDelete(-320f, 900f, AppLanguage.ARABIC))
    assertTrue(!com.example.ui.components.SwipeDeleteGestureHelper.shouldTriggerDelete(320f, 900f, AppLanguage.ARABIC))
    assertTrue(!com.example.ui.components.SwipeDeleteGestureHelper.shouldTriggerDelete(-120f, 900f, AppLanguage.ARABIC))

    // English & French (LTR): swipe RIGHT (positive X) deletes
    listOf(AppLanguage.ENGLISH, AppLanguage.FRENCH).forEach { lang ->
      assertEquals(1f, com.example.ui.components.SwipeDeleteGestureHelper.expectedDirectionSign(lang))
      assertTrue(com.example.ui.components.SwipeDeleteGestureHelper.shouldTriggerDelete(320f, 900f, lang))
      assertTrue(!com.example.ui.components.SwipeDeleteGestureHelper.shouldTriggerDelete(-320f, 900f, lang))
      assertTrue(!com.example.ui.components.SwipeDeleteGestureHelper.shouldTriggerDelete(120f, 900f, lang))
    }
  }

  @Test
  fun `verify realistic swipe physics elastic opposite damping and velocity fling detection`() {
    val cardWidth = 1000f // threshold = 280f

    // 1. Opposite direction gives smooth asymptotic rubber-band resistance capped < 22px
    val arabicWrongDirSmall = com.example.ui.components.SwipeDeleteGestureHelper.applyElasticDrag(40f, AppLanguage.ARABIC)
    val arabicWrongDirHuge = com.example.ui.components.SwipeDeleteGestureHelper.applyElasticDrag(500f, AppLanguage.ARABIC)
    assertTrue(arabicWrongDirSmall in 0.1f..22f)
    assertTrue(arabicWrongDirHuge > arabicWrongDirSmall && arabicWrongDirHuge <= 22f)

    val englishWrongDir = com.example.ui.components.SwipeDeleteGestureHelper.applyElasticDrag(-300f, AppLanguage.ENGLISH)
    assertTrue(englishWrongDir in -22f..-0.1f)

    // Valid direction tracks finger 1:1 without distortion
    assertEquals(-185f, com.example.ui.components.SwipeDeleteGestureHelper.applyElasticDrag(-185f, AppLanguage.ARABIC), 0.001f)
    assertEquals(185f, com.example.ui.components.SwipeDeleteGestureHelper.applyElasticDrag(185f, AppLanguage.ENGLISH), 0.001f)

    // 2. Fast directional flick triggers delete after >= 38% of threshold (~106.4f)
    assertTrue(
      com.example.ui.components.SwipeDeleteGestureHelper.shouldTriggerDeleteWithVelocity(
        dragOffsetX = -140f,
        velocityX = -1100f,
        cardWidthPx = cardWidth,
        lang = AppLanguage.ARABIC
      )
    )
    assertTrue(
      com.example.ui.components.SwipeDeleteGestureHelper.shouldTriggerDeleteWithVelocity(
        dragOffsetX = 140f,
        velocityX = 1100f,
        cardWidthPx = cardWidth,
        lang = AppLanguage.ENGLISH
      )
    )

    // Fast flick too early (< 38% threshold) should NOT trigger accidental delete
    assertTrue(
      !com.example.ui.components.SwipeDeleteGestureHelper.shouldTriggerDeleteWithVelocity(
        dragOffsetX = -60f,
        velocityX = -1500f,
        cardWidthPx = cardWidth,
        lang = AppLanguage.ARABIC
      )
    )

    // 3. Strong flick BACK toward rest cancels delete even if past distance threshold
    assertTrue(
      !com.example.ui.components.SwipeDeleteGestureHelper.shouldTriggerDeleteWithVelocity(
        dragOffsetX = -310f,
        velocityX = 950f,
        cardWidthPx = cardWidth,
        lang = AppLanguage.ARABIC
      )
    )
    assertTrue(
      !com.example.ui.components.SwipeDeleteGestureHelper.shouldTriggerDeleteWithVelocity(
        dragOffsetX = 310f,
        velocityX = -950f,
        cardWidthPx = cardWidth,
        lang = AppLanguage.ENGLISH
      )
    )
  }

  @Test
  fun `verify pinning any personnel automatically moves them to the top in Room DAO and all SortOptions`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val inMemoryDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    val repo = PersonnelRepository(inMemoryDb.personnelDao(), inMemoryDb.leaveRecordDao())

    // Insert 3 personnel: id1 earliest return, id2 mid, id3 on-duty (would normally be last)
    val id1 = repo.insert(
      Personnel(
        fullName = "أحمد",
        rank = "نقيب - Capitaine",
        registrationNumber = "DZ-100",
        startDateMillis = getOffsetDateMillis(-5),
        returnDateMillis = getOffsetDateMillis(0), // returning today -> #1 unpinned
        isReturnedToDuty = false
      )
    )
    val id2 = repo.insert(
      Personnel(
        fullName = "بلال",
        rank = "رقيب - Sergent",
        registrationNumber = "DZ-200",
        startDateMillis = getOffsetDateMillis(-3),
        returnDateMillis = getOffsetDateMillis(4),
        isReturnedToDuty = false
      )
    )
    val id3 = repo.insert(
      Personnel(
        fullName = "زياد",
        rank = "عريف - Caporal",
        registrationNumber = "DZ-300",
        startDateMillis = getOffsetDateMillis(-40),
        returnDateMillis = getOffsetDateMillis(-30),
        isReturnedToDuty = true // on duty -> normally last
      )
    )

    // Initially unpinned: DAO orders by returnDateMillis ASC (-30, 0, +4); RETURN_SOON puts RETURNING_TODAY (id1) first and ON_DUTY (id3) last
    val initialDaoOrder = repo.allPersonnel.first()
    assertEquals(listOf(id3, id1, id2), initialDaoOrder.map { it.id })
    assertEquals(
      listOf(id1, id2, id3),
      com.example.ui.PersonnelViewModel.sortPersonnelPinnedFirst(initialDaoOrder, com.example.ui.SortOption.RETURN_SOON).map { it.id }
    )

    // Pin id3 -> id3 automatically rises to index 0 in Room DAO
    repo.setPinned(id3, true, 1_000L)
    val afterFirstPinDao = repo.allPersonnel.first()
    assertEquals(id3, afterFirstPinDao.first().id)

    // Pin id2 later (higher pinnedAtMillis) -> id2 jumps to index 0, id3 stays #2 above unpinned id1
    repo.setPinned(id2, true, 2_000L)
    val afterSecondPinDao = repo.allPersonnel.first()
    assertEquals(listOf(id2, id3, id1), afterSecondPinDao.map { it.id })

    // Verify sortPersonnelPinnedFirst keeps pinned items at the very top across ALL SortOptions
    com.example.ui.SortOption.entries.forEach { sortOption ->
      val sorted = com.example.ui.PersonnelViewModel.sortPersonnelPinnedFirst(afterSecondPinDao, sortOption)
      assertEquals("Failed top-pinned order for $sortOption", listOf(id2, id3, id1), sorted.map { it.id })
    }

    // Unpin id2 -> id3 becomes #1 and id2 returns below pinned items
    repo.setPinned(id2, false, 0L)
    val afterUnpin = repo.allPersonnel.first()
    val sortedDefault = com.example.ui.PersonnelViewModel.sortPersonnelPinnedFirst(
      afterUnpin,
      com.example.ui.SortOption.RETURN_SOON
    )
    assertEquals(id3, sortedDefault.first().id)
    assertEquals(listOf(id3, id1, id2), sortedDefault.map { it.id })

    inMemoryDb.close()
  }
}
