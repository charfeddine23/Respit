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
class ExampleMigrationsAndLocaleTest : ExampleTestBase() {
  @Test
  fun `verify MIGRATION_7_8 and MIGRATION_8_9 migrate both personnel and leave_records without data loss`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbFile = context.getDatabasePath("test_mig_7_8.db")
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
        notes TEXT NOT NULL,
        addedAtMillis INTEGER NOT NULL DEFAULT 0,
        isPinned INTEGER NOT NULL DEFAULT 0,
        pinnedAtMillis INTEGER NOT NULL DEFAULT 0,
        isDeleted INTEGER NOT NULL DEFAULT 0,
        deletedAtMillis INTEGER NOT NULL DEFAULT 0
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
      INSERT INTO personnel (fullName, rank, registrationNumber, startDateMillis, returnDateMillis, isReturnedToDuty, leaveType, wilaya, notes, addedAtMillis, isPinned, pinnedAtMillis, isDeleted, deletedAtMillis)
      VALUES ('خالد منصور', 'ملازم أول - Lieutenant', 'DZ-7878', 1000, 2000, 0, 'إجازة', '16 - الجزائر - Alger', '', 5000, 0, 0, 0, 0)
      """.trimIndent()
    )
    sqliteDb.execSQL(
      """
      INSERT INTO leave_records (personnelId, personnelName, rank, registrationNumber, leaveType, startDateMillis, returnDateMillis, durationDays, statusText, destinationWilaya, notes, createdAtMillis)
      VALUES (1, 'خالد منصور', 'ملازم أول - Lieutenant', 'DZ-7878', 'إجازة', 1000, 2000, 10, 'في إجازة', '16 - الجزائر - Alger', '', 5000)
      """.trimIndent()
    )
    sqliteDb.version = 7
    sqliteDb.close()

    val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, "test_mig_7_8.db")
      .addMigrations(AppDatabase.MIGRATION_7_8, AppDatabase.MIGRATION_8_9, AppDatabase.MIGRATION_9_10, AppDatabase.MIGRATION_10_11)
      .allowMainThreadQueries()
      .build()

    val list = runBlocking { migratedDb.personnelDao().getAllPersonnel().first() }
    assertEquals(1, list.size)
    assertEquals("خالد منصور", list[0].fullName)
    assertEquals("", list[0].fullNameLatin)
    assertEquals("خالد منصور", list[0].getLocalizedName(com.example.util.AppLanguage.ENGLISH))

    val leaves = runBlocking { migratedDb.leaveRecordDao().getAllLeaves().first() }
    assertEquals(1, leaves.size)
    assertEquals("خالد منصور", leaves[0].personnelName)
    assertEquals("", leaves[0].personnelNameLatin)

    migratedDb.close()
    dbFile.delete()
  }

  @Test
  fun `verify MIGRATION_8_9 repairs incomplete v8 database missing leave_records personnelNameLatin`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbFile = context.getDatabasePath("test_mig_8_9_repair.db")
    if (dbFile.exists()) dbFile.delete()

    val sqliteDb = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(dbFile, null)
    sqliteDb.execSQL(
      """
      CREATE TABLE IF NOT EXISTS personnel (
        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
        fullName TEXT NOT NULL,
        fullNameLatin TEXT NOT NULL DEFAULT '',
        rank TEXT NOT NULL,
        registrationNumber TEXT NOT NULL,
        startDateMillis INTEGER NOT NULL,
        returnDateMillis INTEGER NOT NULL,
        isReturnedToDuty INTEGER NOT NULL,
        leaveType TEXT NOT NULL,
        wilaya TEXT NOT NULL,
        notes TEXT NOT NULL,
        addedAtMillis INTEGER NOT NULL DEFAULT 0,
        isPinned INTEGER NOT NULL DEFAULT 0,
        pinnedAtMillis INTEGER NOT NULL DEFAULT 0,
        isDeleted INTEGER NOT NULL DEFAULT 0,
        deletedAtMillis INTEGER NOT NULL DEFAULT 0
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
      INSERT INTO personnel (fullName, fullNameLatin, rank, registrationNumber, startDateMillis, returnDateMillis, isReturnedToDuty, leaveType, wilaya, notes, addedAtMillis, isPinned, pinnedAtMillis, isDeleted, deletedAtMillis)
      VALUES ('سمير بن صالح', 'Samir Ben Salah', 'نقيب - Capitaine', 'DZ-8989', 1000, 2000, 1, 'إجازة', '16 - الجزائر - Alger', '', 5000, 0, 0, 0, 0)
      """.trimIndent()
    )
    sqliteDb.execSQL(
      """
      INSERT INTO leave_records (personnelId, personnelName, rank, registrationNumber, leaveType, startDateMillis, returnDateMillis, durationDays, statusText, destinationWilaya, notes, createdAtMillis)
      VALUES (1, 'سمير بن صالح', 'نقيب - Capitaine', 'DZ-8989', 'إجازة', 1000, 2000, 10, 'مكتملة', '16 - الجزائر - Alger', '', 5000)
      """.trimIndent()
    )
    sqliteDb.version = 8
    sqliteDb.close()

    val repairedDb = Room.databaseBuilder(context, AppDatabase::class.java, "test_mig_8_9_repair.db")
      .addMigrations(AppDatabase.MIGRATION_8_9, AppDatabase.MIGRATION_9_10, AppDatabase.MIGRATION_10_11)
      .allowMainThreadQueries()
      .build()

    val personnel = runBlocking { repairedDb.personnelDao().getAllPersonnel().first() }
    val leaves = runBlocking { repairedDb.leaveRecordDao().getAllLeaves().first() }
    assertEquals(1, personnel.size)
    assertEquals("Samir Ben Salah", personnel[0].fullNameLatin)
    assertEquals(1, leaves.size)
    assertEquals("", leaves[0].personnelNameLatin)

    repairedDb.close()
    dbFile.delete()
  }

  @Test
  fun `verify MIGRATION_9_10 creates permanence_assignments table while preserving personnel and leaves`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbFile = context.getDatabasePath("test_mig_9_10.db")
    if (dbFile.exists()) dbFile.delete()

    val sqliteDb = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(dbFile, null)
    sqliteDb.execSQL(
      """
      CREATE TABLE IF NOT EXISTS personnel (
        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
        fullName TEXT NOT NULL,
        fullNameLatin TEXT NOT NULL DEFAULT '',
        rank TEXT NOT NULL,
        registrationNumber TEXT NOT NULL,
        startDateMillis INTEGER NOT NULL,
        returnDateMillis INTEGER NOT NULL,
        isReturnedToDuty INTEGER NOT NULL,
        leaveType TEXT NOT NULL,
        wilaya TEXT NOT NULL,
        notes TEXT NOT NULL,
        addedAtMillis INTEGER NOT NULL DEFAULT 0,
        isPinned INTEGER NOT NULL DEFAULT 0,
        pinnedAtMillis INTEGER NOT NULL DEFAULT 0,
        isDeleted INTEGER NOT NULL DEFAULT 0,
        deletedAtMillis INTEGER NOT NULL DEFAULT 0
      )
      """.trimIndent()
    )
    sqliteDb.execSQL(
      """
      CREATE TABLE IF NOT EXISTS leave_records (
        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
        personnelId INTEGER NOT NULL,
        personnelName TEXT NOT NULL,
        personnelNameLatin TEXT NOT NULL DEFAULT '',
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
      INSERT INTO personnel (fullName, fullNameLatin, rank, registrationNumber, startDateMillis, returnDateMillis, isReturnedToDuty, leaveType, wilaya, notes, addedAtMillis, isPinned, pinnedAtMillis, isDeleted, deletedAtMillis)
      VALUES ('يوسف بن ناصر', 'Youcef Bennacer', 'عريف أول - Caporal-Chef', 'DZ-9101', 1000, 2000, 1, 'إجازة', '16 - الجزائر - Alger', '', 5000, 0, 0, 0, 0)
      """.trimIndent()
    )
    sqliteDb.version = 9
    sqliteDb.close()

    val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, "test_mig_9_10.db")
      .addMigrations(AppDatabase.MIGRATION_9_10, AppDatabase.MIGRATION_10_11)
      .allowMainThreadQueries()
      .build()

    val personnel = runBlocking { migratedDb.personnelDao().getAllPersonnel().first() }
    assertEquals(1, personnel.size)
    assertEquals("يوسف بن ناصر", personnel[0].fullName)

    val assignments = runBlocking { migratedDb.permanenceDao().getAllAssignments().first() }
    assertEquals(0, assignments.size)

    migratedDb.close()
    dbFile.delete()
  }

  @Test
  fun `verify SettingsManager handles corrupted preference types without ClassCastException`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = context.getSharedPreferences("leave_tracker_prefs", Context.MODE_PRIVATE)
    prefs.edit()
      .putInt("pref_theme_mode", 999)
      .putString("pref_living_luxury_mode", "not_a_boolean")
      .putString("pref_duty_threshold", "not_an_int")
      .putString("pref_last_drive_backup_time", "not_a_long")
      .putInt("pref_recent_searches", 42)
      .commit()

    val settings = com.example.data.SettingsManager(context)
    assertEquals(com.example.data.AppThemeMode.LIGHT, settings.themeMode)
    assertTrue(!settings.isLivingLuxuryMode)
    assertEquals(com.example.data.SettingsManager.DEFAULT_DUTY_THRESHOLD, settings.dutyThresholdDays)
    assertEquals(0L, settings.lastGoogleDriveBackupTime)
    assertEquals(emptyList<String>(), settings.recentSearches)
  }

  @Test
  fun `verify bilingual fullName and fullNameLatin display and bidirectional fallback`() {
    val ar = com.example.util.AppLanguage.ARABIC
    val fr = com.example.util.AppLanguage.FRENCH
    val en = com.example.util.AppLanguage.ENGLISH

    // 1. Both names entered -> shows Arabic in AR, Latin in FR and EN
    val both = Personnel(
      id = 1L,
      fullName = "عبد الرحمن بلقاسمي",
      fullNameLatin = "Abderrahmane Belkacemi",
      rank = "نقيب - Capitaine",
      registrationNumber = "DZ-101",
      startDateMillis = 0L,
      returnDateMillis = 0L
    )
    assertEquals("عبد الرحمن بلقاسمي", both.getLocalizedName(ar))
    assertEquals("Abderrahmane Belkacemi", both.getLocalizedName(fr))
    assertEquals("Abderrahmane Belkacemi", both.getLocalizedName(en))

    // 2. Only Arabic entered -> FR & EN fall back to Arabic
    val onlyArabic = both.copy(id = 2L, fullNameLatin = "   ")
    assertEquals("عبد الرحمن بلقاسمي", onlyArabic.getLocalizedName(ar))
    assertEquals("عبد الرحمن بلقاسمي", onlyArabic.getLocalizedName(fr))
    assertEquals("عبد الرحمن بلقاسمي", onlyArabic.getLocalizedName(en))

    // 3. Only French/English entered -> AR falls back to Latin ("والعكس صحيح")
    val onlyLatin = both.copy(id = 3L, fullName = "")
    assertEquals("Abderrahmane Belkacemi", onlyLatin.getLocalizedName(ar))
    assertEquals("Abderrahmane Belkacemi", onlyLatin.getLocalizedName(fr))
    assertEquals("Abderrahmane Belkacemi", onlyLatin.getLocalizedName(en))

    // 4. Alphabetical sort uses the active language's localized name
    val aLatinZArabic = both.copy(id = 10L, fullName = "ياسين", fullNameLatin = "Adel")
    val zLatinAArabic = both.copy(id = 11L, fullName = "أمين", fullNameLatin = "Ziad")
    val sortedEn = com.example.ui.PersonnelViewModel.sortPersonnelPinnedFirst(
      listOf(zLatinAArabic, aLatinZArabic),
      com.example.ui.SortOption.NAME_ASC,
      en
    )
    assertEquals(listOf(10L, 11L), sortedEn.map { it.id })

    val sortedAr = com.example.ui.PersonnelViewModel.sortPersonnelPinnedFirst(
      listOf(aLatinZArabic, zLatinAArabic),
      com.example.ui.SortOption.NAME_ASC,
      ar
    )
    assertEquals(listOf(11L, 10L), sortedAr.map { it.id })

    // 5. FullBackupCodec preserves fullNameLatin across export/restore
    val json = com.example.data.FullBackupCodec.exportFullBackupJson(
      personnelList = listOf(both, onlyLatin),
      leaveRecords = emptyList(),
      stats = com.example.ui.DashboardStats(total = 2),
      dutyThresholdDays = 30,
      themeMode = com.example.data.AppThemeMode.LIGHT,
      themeEngineId = "",
      language = fr,
      isDynamicAnimationsEnabled = true,
      isLivingLuxuryMode = false,
      isBiometricEnabled = false,
      isNoScreenshotEnabled = false,
      isDriveSyncEnabled = false,
      lastDriveBackupTime = 0L,
      selectedAnalyticsYear = 2026,
      pinnedNotificationIds = emptySet(),
      dismissedNotificationIds = emptySet(),
      recentSearches = emptyList()
    )
    val parsed = com.example.data.FullBackupCodec.parseFullBackupJson(json, replaceAll = true)
    assertEquals(2, parsed.personnelList.size)
    assertEquals("Abderrahmane Belkacemi", parsed.personnelList[0].fullNameLatin)
    assertEquals("", parsed.personnelList[1].fullName)
    assertEquals("Abderrahmane Belkacemi", parsed.personnelList[1].fullNameLatin)
    assertEquals("Abderrahmane Belkacemi", parsed.personnelList[1].getLocalizedName(ar))
  }

  @Test
  fun `verify PersonnelViewModel savePersonnel on-duty records leave and updates Days Served from last return date`() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val vm = com.example.ui.PersonnelViewModel(app)
    val db = AppDatabase.getDatabase(app)

    val start15DaysAgo = getOffsetDateMillis(-15)
    val return6DaysAgo = getOffsetDateMillis(-6)
    val return2DaysAgo = getOffsetDateMillis(-2)

    vm.savePersonnel(
      fullName = "سفيان بن عمار",
      fullNameLatin = "Sofiane Benamar",
      rank = "نقيب - Capitaine",
      registrationNumber = "DZ-909090",
      startDateMillis = start15DaysAgo,
      returnDateMillis = return6DaysAgo,
      isReturnedToDuty = true,
      leaveType = "عطلة سنوية",
      wilaya = "16 - الجزائر - Alger",
      notes = ""
    )

    // Pump main looper so viewModelScope coroutines dispatch and complete Room writes
    var inserted: Personnel? = null
    for (i in 0 until 60) {
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      inserted = db.personnelDao().getAllPersonnel().first().firstOrNull { it.registrationNumber == "DZ-909090" }
      if (inserted != null) break
      kotlinx.coroutines.delay(50)
    }
    assertTrue(inserted != null)
    val person = inserted!!

    var leaves = db.leaveRecordDao().getAllLeaves().first()
    for (i in 0 until 60) {
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      leaves = db.leaveRecordDao().getAllLeaves().first()
      if (leaves.any { it.registrationNumber == "DZ-909090" }) break
      kotlinx.coroutines.delay(50)
    }
    assertEquals(1, leaves.count { it.registrationNumber == "DZ-909090" })
    assertEquals(6L, person.computeDutyReferenceInfo(leaves, getOffsetDateMillis(0)).daysSinceReference)

    // Edit returnDateMillis while still isReturnedToDuty = true -> Days Served must update to 2L
    vm.savePersonnel(
      id = person.id,
      fullName = person.fullName,
      fullNameLatin = person.fullNameLatin,
      rank = person.rank,
      registrationNumber = person.registrationNumber,
      startDateMillis = start15DaysAgo,
      returnDateMillis = return2DaysAgo,
      isReturnedToDuty = true,
      leaveType = person.leaveType,
      wilaya = person.wilaya,
      notes = ""
    )
    var updatedLeaves = db.leaveRecordDao().getAllLeaves().first()
    for (i in 0 until 60) {
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      updatedLeaves = db.leaveRecordDao().getAllLeaves().first()
      if (updatedLeaves.any { it.registrationNumber == "DZ-909090" && it.returnDateMillis == return2DaysAgo }) break
      kotlinx.coroutines.delay(50)
    }
    assertEquals(2L, person.computeDutyReferenceInfo(updatedLeaves, getOffsetDateMillis(0)).daysSinceReference)
  }

  @Test
  fun `verify Algerian Tamazight language formatting and name fallback`() {
    val tzm = AppLanguage.TAMAZIGHT
    assertEquals("tzm", tzm.code)
    assertEquals(false, tzm.isRtl)
    assertTrue(AppStrings.get("lang_tzm_sub", AppLanguage.ARABIC).contains("الأمازيغية"))
    assertEquals("ⵜⴰⵎⴰⵣⵉⵖⵜ • Tamazight", AppStrings.get("lang_tzm_title", tzm))
    assertEquals("Turagt", formatLeaveType("إجازة", tzm))
    assertEquals("Imuras n useggas", formatLeaveType("عطلة سنوية", tzm))
    assertEquals("Capitaine", formatRank("نقيب - Capitaine", tzm))

    val personBoth = Personnel(
      fullName = "كريم أوقاسي",
      fullNameLatin = "Karim Oukaci",
      rank = "نقيب - Capitaine",
      registrationNumber = "DZ-151515",
      startDateMillis = getOffsetDateMillis(-5),
      returnDateMillis = getOffsetDateMillis(5)
    )
    assertEquals("Karim Oukaci", personBoth.getLocalizedName(tzm))

    val personArabicOnly = Personnel(
      fullName = "كريم أوقاسي",
      fullNameLatin = "",
      rank = "نقيب - Capitaine",
      registrationNumber = "DZ-151516",
      startDateMillis = getOffsetDateMillis(-5),
      returnDateMillis = getOffsetDateMillis(5)
    )
    assertEquals("كريم أوقاسي", personArabicOnly.getLocalizedName(tzm))
  }

  @Test
  fun `computeDutyReferenceInfo guards zero returnDateMillis when not returned and UPCOMING countdown uses calendar days`() {
    val added5DaysAgo = getOffsetDateMillis(-5)
    val zeroDateUnreturned = Personnel(
      id = 77L,
      fullName = "سفيان بوزيد",
      rank = "جندي - Djoundi / Soldat",
      registrationNumber = "DZ-770077",
      startDateMillis = 0L,
      returnDateMillis = 0L,
      isReturnedToDuty = false,
      addedAtMillis = added5DaysAgo
    )
    val refInfo = zeroDateUnreturned.computeDutyReferenceInfo(emptyList(), getOffsetDateMillis(0))
    assertEquals(5L, refInfo.daysSinceReference)
    assertEquals(com.example.data.ReferenceDateSource.PERSONNEL_ADDED_DATE, refInfo.source)

    val upcomingIn3Days = Personnel(
      id = 78L,
      fullName = "وليد بن يحيى",
      rank = "رقيب - Sergent",
      registrationNumber = "DZ-780078",
      startDateMillis = getOffsetDateMillis(3),
      returnDateMillis = getOffsetDateMillis(10),
      isReturnedToDuty = false
    )
    assertEquals(LeaveStatus.UPCOMING, upcomingIn3Days.status)
    assertTrue(upcomingIn3Days.countdownTextAr.contains("3"))
    assertTrue(upcomingIn3Days.getCountdownText(AppLanguage.ENGLISH).contains("3"))
  }

  @Test
  fun `top bar theme cycle switches Light to Dark to Last Activated Custom Theme and back to Light`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val settings = com.example.data.SettingsManager(app)
    settings.themeMode = com.example.data.AppThemeMode.LIGHT
    settings.selectedThemeEngineId = ""
    settings.lastCustomThemeEngineId = ""

    val vm = com.example.ui.PersonnelViewModel(app)

    // Activate a custom theme first ("monokai_pro")
    vm.setThemeEngine("monokai_pro")
    assertEquals("monokai_pro", vm.selectedThemeEngineId.value)
    assertEquals("monokai_pro", vm.lastCustomThemeEngineId.value)

    // Cycle 1: From Custom Theme -> Light Mode (preserving lastCustomThemeEngineId)
    vm.cycleTopBarThemeMode()
    assertEquals("", vm.selectedThemeEngineId.value)
    assertEquals(false, vm.isDarkMode.value)
    assertEquals("monokai_pro", vm.lastCustomThemeEngineId.value)

    // Cycle 2: From Light Mode -> Dark Mode
    vm.cycleTopBarThemeMode()
    assertEquals("", vm.selectedThemeEngineId.value)
    assertEquals(true, vm.isDarkMode.value)
    assertEquals("monokai_pro", vm.lastCustomThemeEngineId.value)

    // Cycle 3: From Dark Mode -> Restores Last Activated Custom Theme ("monokai_pro")
    vm.cycleTopBarThemeMode()
    assertEquals("monokai_pro", vm.selectedThemeEngineId.value)
  }
}
