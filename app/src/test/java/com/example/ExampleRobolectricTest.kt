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
class ExampleRobolectricTest : ExampleTestBase() {
  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Respite", appName)
  }

  @Test
  fun `verify exactly 16 military ranks bilingual as requested`() {
    assertEquals(16, algerianRanks.size)
    val expectedRanks = listOf(
      "عميد - Général / Brigadier",
      "عقيد - Colonel",
      "مقدم - Lieutenant-Colonel",
      "رائد - Commandant",
      "نقيب - Capitaine",
      "ملازم أول - Lieutenant",
      "ملازم - Sous-Lieutenant",
      "مرشح - Aspirant / Élève-Officier",
      "مساعد رئيسي - Adjudant-Major",
      "مساعد أول - Adjudant-Chef",
      "مساعد - Adjudant",
      "رقيب أول - Sergent-Chef",
      "رقيب - Sergent",
      "عريف أول - Caporal-Chef",
      "عريف - Caporal",
      "جندي - Djoundi / Soldat"
    )
    assertEquals(expectedRanks, algerianRanks)
  }

  @Test
  fun `verify exactly 69 Algerian wilayas with bilingual names`() {
    assertEquals(69, algerianWilayas.size)
    assertTrue(algerianWilayas.first().contains("أدرار"))
    assertTrue(algerianWilayas.first().contains("Adrar"))
    assertTrue(algerianWilayas.last().contains("الأبيض سيدي الشيخ"))
    assertTrue(algerianWilayas.last().contains("El Abiodh Sidi Cheikh"))
  }

  @Test
  fun `verify exactly 4 leave and vacation types`() {
    assertEquals(4, algerianLeaveTypes.size)
    val expectedTypes = listOf("إجازة", "إجازة قصيرة", "عطلة سنوية", "نقاهة")
    assertEquals(expectedTypes, algerianLeaveTypes)
  }

  @Test
  fun `calculate at home remaining days and all leave statuses`() {
    // 1. Person currently at home with 3 days remaining until return
    val pAtHome = Personnel(
      id = 1,
      fullName = "عبد الرحمن بلقاسمي",
      rank = "ملازم أول",
      registrationNumber = "DZ-160492",
      startDateMillis = getOffsetDateMillis(-7),
      returnDateMillis = getOffsetDateMillis(3),
      isReturnedToDuty = false
    )
    assertEquals(LeaveStatus.AT_HOME, pAtHome.status)
    assertEquals(3L, pAtHome.daysRemainingToReturn)
    assertTrue(pAtHome.isCurrentlyAtHome)
    assertTrue(pAtHome.countdownTextAr.contains("3 أيام"))

    // 2. Person returning today
    val pToday = Personnel(
      id = 2,
      fullName = "خالد بن عيسى",
      rank = "رقيب أول",
      registrationNumber = "DZ-254100",
      startDateMillis = getOffsetDateMillis(-10),
      returnDateMillis = getOffsetDateMillis(0),
      isReturnedToDuty = false
    )
    assertEquals(LeaveStatus.RETURNING_TODAY, pToday.status)
    assertEquals(0L, pToday.daysRemainingToReturn)

    // 3. Person overdue by 2 days
    val pOverdue = Personnel(
      id = 3,
      fullName = "ياسين صوالحي",
      rank = "مساعد أول",
      registrationNumber = "DZ-057812",
      startDateMillis = getOffsetDateMillis(-12),
      returnDateMillis = getOffsetDateMillis(-2),
      isReturnedToDuty = false
    )
    assertEquals(LeaveStatus.OVERDUE, pOverdue.status)
    assertEquals(2L, pOverdue.daysOverdue)
    assertTrue(pOverdue.countdownTextAr.contains("متأخر بيومين"))

    // 4. Person on duty (confirmed returned)
    val pOnDuty = Personnel(
      id = 4,
      fullName = "حمزة الماجري",
      rank = "عريف أول",
      registrationNumber = "DZ-194321",
      startDateMillis = getOffsetDateMillis(-45),
      returnDateMillis = getOffsetDateMillis(-35),
      isReturnedToDuty = true
    )
    assertEquals(LeaveStatus.ON_DUTY, pOnDuty.status)
    assertEquals(35L, pOnDuty.daysSinceDutyReturn)

    // 5. Person with upcoming leave in 4 days
    val pUpcoming = Personnel(
      id = 5,
      fullName = "فاروق لعريبي",
      rank = "نقيب",
      registrationNumber = "DZ-098871",
      startDateMillis = getOffsetDateMillis(4),
      returnDateMillis = getOffsetDateMillis(14),
      isReturnedToDuty = false
    )
    assertEquals(LeaveStatus.UPCOMING, pUpcoming.status)
  }

  @Test
  fun `verify custom duty threshold eligibility`() {
    val pDuty = Personnel(
      id = 10,
      fullName = "حمزة الماجري",
      rank = "عريف أول",
      registrationNumber = "DZ-194321",
      startDateMillis = getOffsetDateMillis(-70),
      returnDateMillis = getOffsetDateMillis(-50),
      isReturnedToDuty = true
    )
    // daysSinceDutyReturn is 50 days
    assertEquals(50L, pDuty.daysSinceDutyReturn)
    // With threshold 45 -> eligible
    assertTrue(pDuty.isEligibleForLeave(45))
    // With threshold 60 -> not yet eligible
    assertTrue(!pDuty.isEligibleForLeave(60))
    // With threshold 50 -> eligible
    assertTrue(pDuty.isEligibleForLeave(50))
  }

  @Test
  fun `verify Room database persistence for Personnel and LeaveRecord`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val inMemoryDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()

    val personnelDao = inMemoryDb.personnelDao()
    val leaveDao = inMemoryDb.leaveRecordDao()
    val repo = PersonnelRepository(personnelDao, leaveDao)

    // Test Personnel insertion and Flow query
    val p = Personnel(
      fullName = "أحمد القاسمي",
      rank = "ملازم",
      registrationNumber = "DZ-999000",
      startDateMillis = System.currentTimeMillis(),
      returnDateMillis = System.currentTimeMillis() + 10 * 86400000L,
      leaveType = "عطلة سنوية"
    )
    val insertedId = repo.insert(p)
    assertTrue(insertedId > 0)

    val list = repo.allPersonnel.first()
    assertEquals(1, list.size)
    assertEquals("أحمد القاسمي", list[0].fullName)

    // Test LeaveRecord insertion and Flow query
    val leave = LeaveRecord(
      personnelId = insertedId,
      personnelName = "أحمد القاسمي",
      rank = "ملازم",
      registrationNumber = "DZ-999000",
      leaveType = "عطلة سنوية",
      startDateMillis = System.currentTimeMillis(),
      returnDateMillis = System.currentTimeMillis() + 10 * 86400000L,
      durationDays = 10,
      statusText = "جارية (بالبيت)",
      destinationWilaya = "16 - الجزائر"
    )
    val leaveId = repo.insertLeave(leave)
    assertTrue(leaveId > 0)

    val leavesList = repo.allLeaves.first()
    assertEquals(1, leavesList.size)
    assertEquals("أحمد القاسمي", leavesList[0].personnelName)
    assertEquals(10L, leavesList[0].durationDays)

    inMemoryDb.close()
  }

  @Test
  fun `verify localized rank wilaya without code and countdown text`() {
    val rankRaw = "ملازم أول - Lieutenant"
    assertEquals("ملازم أول", formatRank(rankRaw, AppLanguage.ARABIC))
    assertEquals("Lieutenant", formatRank(rankRaw, AppLanguage.FRENCH))
    assertEquals("First Lieutenant", formatRank(rankRaw, AppLanguage.ENGLISH))

    val wilayaRaw = "16 - الجزائر - Alger"
    assertEquals("الجزائر", formatWilaya(wilayaRaw, AppLanguage.ARABIC, includeCode = false))
    assertEquals("Alger", formatWilaya(wilayaRaw, AppLanguage.FRENCH, includeCode = false))
    assertEquals("Alger", formatWilaya(wilayaRaw, AppLanguage.ENGLISH, includeCode = false))
    assertEquals("16 - الجزائر", formatWilaya(wilayaRaw, AppLanguage.ARABIC, includeCode = true))

    assertEquals("عطلة سنوية", formatLeaveType("عطلة سنوية", AppLanguage.ARABIC))
    assertEquals("Congé annuel", formatLeaveType("عطلة سنوية", AppLanguage.FRENCH))
    assertEquals("Annual Leave", formatLeaveType("عطلة سنوية", AppLanguage.ENGLISH))

    val pAtHome = Personnel(
      fullName = "Test",
      rank = rankRaw,
      registrationNumber = "DZ-100",
      startDateMillis = getOffsetDateMillis(-2),
      returnDateMillis = getOffsetDateMillis(4),
      isReturnedToDuty = false
    )
    assertTrue(pAtHome.getCountdownText(AppLanguage.ARABIC).contains("4"))
    assertTrue(pAtHome.getCountdownText(AppLanguage.FRENCH).contains("4 jours restants"))
    assertTrue(pAtHome.getCountdownText(AppLanguage.ENGLISH).contains("4 days remaining"))
  }

  @Test
  fun `verify MainActivity launches on SDK 34 without requestCode 16-bit crash`() {
    val controller = Robolectric.buildActivity(MainActivity::class.java)
    controller.create().start().resume()
    val activity = controller.get()
    assertTrue(!activity.isFinishing)
    controller.pause().stop().destroy()
  }

  @Test
  fun `verify AppUpdateManager version comparison and GitHub release parsing`() {
    assertTrue(AppUpdateManager.compareVersions("1.43.0", "1.42.4") > 0)
    assertTrue(AppUpdateManager.compareVersions("1.43.0", "1.42.99") > 0)
    assertTrue(AppUpdateManager.compareVersions("v2.0.0", "1.99.9") > 0)
    assertEquals(0, AppUpdateManager.compareVersions("v1.42.4", "1.42.4"))
    assertTrue(AppUpdateManager.compareVersions("1.42.3", "1.42.4") < 0)

    val releaseJson = JSONObject().apply {
      put("tag_name", "v1.43.0")
      put("name", "Respite Pulse v1.43.0")
      put("body", "Bug fixes and performance improvements")
      put(
        "assets",
        JSONArray().put(
          JSONObject().apply {
            put("name", "RespitePulse.v1.43.0.apk")
            put("browser_download_url", "https://github.com/charfeddine23/Respit/releases/download/v1.43.0/RespitePulse.v1.43.0.apk")
            put("size", 12_582_912L)
          }
        )
      )
    }

    val newerState = AppUpdateManager.parseReleaseObject(releaseJson, "1.42.4")
    assertTrue(newerState is AppUpdateState.UpdateAvailable)
    val available = newerState as AppUpdateState.UpdateAvailable
    assertEquals("1.43.0", available.versionName)
    assertEquals("RespitePulse.v1.43.0.apk", available.fileName)
    assertTrue(available.downloadUrl.startsWith("https://github.com/charfeddine23/Respit"))

    val sameVersionState = AppUpdateManager.parseReleaseObject(releaseJson, "1.43.0")
    assertTrue(sameVersionState is AppUpdateState.UpToDate)
  }

  @Test
  fun `verify LeaveNotificationHelper dispatches overdue and grouped notifications`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    org.robolectric.Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    val list = listOf(
      Personnel(
        id = 101,
        fullName = "أحمد منصور",
        rank = "نقيب - Capitaine",
        registrationNumber = "DZ-771100",
        startDateMillis = getOffsetDateMillis(-14),
        returnDateMillis = getOffsetDateMillis(-2),
        isReturnedToDuty = false,
        wilaya = "16 - الجزائر - Alger"
      ),
      Personnel(
        id = 102,
        fullName = "سليم بن علي",
        rank = "ملازم - Sous-Lieutenant",
        registrationNumber = "DZ-772200",
        startDateMillis = getOffsetDateMillis(-10),
        returnDateMillis = getOffsetDateMillis(0),
        isReturnedToDuty = false,
        wilaya = "31 - وهران - Oran"
      )
    )
    val sent = com.example.util.LeaveNotificationHelper.checkApproachingLeaves(app, list, "ar")
    assertEquals(2, sent)
  }

  @Test
  fun `verify leave records remain immutable even after personnel clearAndReset`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val inMemoryDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()

    val repo = PersonnelRepository(inMemoryDb.personnelDao(), inMemoryDb.leaveRecordDao())
    val start = getOffsetDateMillis(-5)
    val ret = getOffsetDateMillis(5)

    val p = Personnel(
      fullName = "كريم بن صالح",
      rank = "رائد - Commandant",
      registrationNumber = "DZ-551122",
      startDateMillis = start,
      returnDateMillis = ret,
      isReturnedToDuty = false,
      leaveType = "عطلة سنوية",
      wilaya = "16 - الجزائر - Alger"
    )
    val pid = repo.insert(p)
    repo.insertLeave(
      LeaveRecord(
        personnelId = pid,
        personnelName = p.fullName,
        rank = p.rank,
        registrationNumber = p.registrationNumber,
        leaveType = p.leaveType,
        startDateMillis = start,
        returnDateMillis = ret,
        durationDays = 10,
        statusText = "في إجازة",
        destinationWilaya = p.wilaya
      )
    )

    assertEquals(1, repo.countExactLeave(pid, start, ret))
    assertEquals(1, repo.countExactLeaveByReg("DZ-551122", start, ret))

    // Clearing personnel table or calling clearAndReset must NEVER wipe leave records
    repo.clearPersonnel()
    repo.clearAndReset(emptyList())
    val survivingLeaves = repo.allLeaves.first()
    assertEquals(1, survivingLeaves.size)
    assertEquals("كريم بن صالح", survivingLeaves[0].personnelName)

    inMemoryDb.close()
  }

  @Test
  fun `verify No Screenshot FLAG_SECURE disabled by default and toggleable`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val settings = com.example.data.SettingsManager(context)
    assertTrue(!settings.isNoScreenshotEnabled)

    val controller = Robolectric.buildActivity(MainActivity::class.java)
    controller.create().start().resume()
    val activity = controller.get()
    val hasSecureFlagInitially = (activity.window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE) != 0
    assertTrue(!hasSecureFlagInitially)
    controller.pause().stop().destroy()

    settings.isNoScreenshotEnabled = true
    assertTrue(settings.isNoScreenshotEnabled)

    val securedController = Robolectric.buildActivity(MainActivity::class.java)
    securedController.create().start().resume()
    val securedActivity = securedController.get()
    val hasSecureFlagWhenEnabled = (securedActivity.window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE) != 0
    assertTrue(hasSecureFlagWhenEnabled)
    securedController.pause().stop().destroy()

    settings.isNoScreenshotEnabled = false
    assertTrue(!settings.isNoScreenshotEnabled)
  }

  @Test
  fun `verify ExcelXlsxExporter generates valid A4 landscape xlsx workbook`() {
    val start = getOffsetDateMillis(-4)
    val ret = getOffsetDateMillis(6)
    val personnel = listOf(
      Personnel(
        id = 1L,
        fullName = "سفيان بلقاسم & <أمين>",
        rank = "نقيب - Capitaine",
        registrationNumber = "DZ-880112",
        startDateMillis = start,
        returnDateMillis = ret,
        isReturnedToDuty = false,
        leaveType = "عطلة سنوية",
        wilaya = "16 - الجزائر - Alger",
        notes = "ملاحظة اختبارية 🎖️\u0001\u000B"
      )
    )
    val leaves = listOf(
      LeaveRecord(
        id = 1L,
        personnelId = 1L,
        personnelName = "سفيان بلقاسم",
        rank = "نقيب - Capitaine",
        registrationNumber = "DZ-880112",
        leaveType = "عطلة سنوية",
        startDateMillis = start,
        returnDateMillis = ret,
        durationDays = 10L,
        statusText = "جارية (بالبيت)",
        destinationWilaya = "16 - الجزائر - Alger",
        notes = "نص & \"اقتباس\" 'مفرد'"
      )
    )

    val expectedWorkbookOrder = listOf("bookViews", "sheets")
    val expectedStylesOrder = listOf(
      "fonts", "fills", "borders", "cellStyleXfs", "cellXfs", "cellStyles", "dxfs", "tableStyles"
    )
    val expectedWorksheetOrder = listOf(
      "sheetPr", "dimension", "sheetViews", "sheetFormatPr", "cols",
      "sheetData", "autoFilter", "mergeCells", "pageMargins", "pageSetup", "headerFooter"
    )

    val dbf = javax.xml.parsers.DocumentBuilderFactory.newInstance().apply {
      isNamespaceAware = true
    }

    fun childElementNames(xml: String): List<String> {
      val doc = dbf.newDocumentBuilder().parse(org.xml.sax.InputSource(java.io.StringReader(xml)))
      val children = doc.documentElement.childNodes
      val names = mutableListOf<String>()
      for (i in 0 until children.length) {
        val node = children.item(i)
        if (node is org.w3c.dom.Element) {
          names.add(node.localName ?: node.nodeName)
        }
      }
      return names
    }

    AppLanguage.entries.forEach { lang ->
      listOf(
        personnel to leaves,
        emptyList<Personnel>() to emptyList()
      ).forEach { (pList, lList) ->
        val bytes = com.example.util.ExcelXlsxExporter.generateWorkbookBytes(
          personnelList = pList,
          leaveRecords = lList,
          lang = lang
        )
        assertTrue(bytes.isNotEmpty())

        val entries = mutableMapOf<String, String>()
        java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(bytes)).use { zis ->
          var entry = zis.nextEntry
          while (entry != null) {
            entries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
            entry = zis.nextEntry
          }
        }

        val requiredEntries = listOf(
          "[Content_Types].xml",
          "_rels/.rels",
          "xl/workbook.xml",
          "xl/_rels/workbook.xml.rels",
          "xl/styles.xml",
          "xl/worksheets/sheet1.xml",
          "xl/worksheets/sheet2.xml"
        )
        requiredEntries.forEach { key ->
          assertTrue("Missing $key", entries.containsKey(key))
          // Ensure every XML entry is well-formed XML 1.0
          dbf.newDocumentBuilder().parse(org.xml.sax.InputSource(java.io.StringReader(entries[key]!!)))
        }

        assertEquals(expectedWorkbookOrder, childElementNames(entries["xl/workbook.xml"]!!))
        assertEquals(expectedStylesOrder, childElementNames(entries["xl/styles.xml"]!!))

        val sheet1 = entries["xl/worksheets/sheet1.xml"]!!
        val sheet2 = entries["xl/worksheets/sheet2.xml"]!!
        assertEquals(expectedWorksheetOrder, childElementNames(sheet1))
        assertEquals(expectedWorksheetOrder, childElementNames(sheet2))

        val expectedRtl = if (lang.isRtl) "rightToLeft=\"1\"" else "rightToLeft=\"0\""
        assertTrue(sheet1.contains("paperSize=\"9\""))
        assertTrue(sheet1.contains("orientation=\"landscape\""))
        assertTrue(sheet1.contains("fitToWidth=\"1\""))
        assertTrue(sheet1.contains(expectedRtl))
        assertTrue(sheet1.contains("<selection pane=\"bottomLeft\" activeCell=\"A4\" sqref=\"A4\"/>"))

        assertTrue(sheet2.contains("paperSize=\"9\""))
        assertTrue(sheet2.contains("orientation=\"landscape\""))
        assertTrue(sheet2.contains("fitToWidth=\"1\""))
        assertTrue(sheet2.contains(expectedRtl))

        if (pList.isNotEmpty()) {
          assertTrue(sheet1.contains("DZ-880112"))
          assertTrue(sheet1.contains("&amp; &lt;أمين&gt;"))
          assertTrue(sheet1.contains("🎖️"))
          assertTrue(!sheet1.contains("\u0001"))
          assertTrue(!sheet1.contains("\u000B"))
          assertTrue(sheet2.contains("DZ-880112"))
        }
      }
    }
  }
}
