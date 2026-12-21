package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.cloud.ErrorReportEntry
import com.example.cloud.ErrorReportSeverity
import com.example.cloud.ErrorReportStatus
import com.example.cloud.FirestoreSyncMapper
import com.example.cloud.SilentErrorReporter
import com.example.ui.DashboardStats
import com.example.ui.components.SideNavigationDrawerContent
import com.example.ui.components.groupErrorReports
import com.example.ui.theme.MyApplicationTheme
import com.example.util.AppLanguage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp")
class SilentErrorReporterRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        SilentErrorReporter.init(context)
        SilentErrorReporter.clearQueueAndStateForTest(context)
    }

    @After
    fun tearDown() {
        SilentErrorReporter.clearQueueAndStateForTest(context)
    }

    @Test
    fun sanitizeText_redactsAllSensitiveIdentifiersAndTokens() {
        val raw = buildString {
            append("User charfeddine23aa@gmail.com failed at /users/abc123def456/personnel/123456789 ")
            append("with key AIzaSyD1234567890abcdef token ya29.a0AfH6SMBxYz ")
            append("jwt eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0 ")
            append("workspace ABCD-EFGH code 1234-5678-90AB-CDEF reg 1.2026.00501 ")
            append("path /data/user/0/com.example/files")
        }

        val clean = SilentErrorReporter.sanitizeText(raw)

        assertFalse("Email must be scrubbed", clean.contains("charfeddine23aa@gmail.com"))
        assertFalse("Google API key must be scrubbed", clean.contains("AIzaSyD1234567890abcdef"))
        assertFalse("OAuth token must be scrubbed", clean.contains("ya29.a0AfH6SMBxYz"))
        assertFalse("JWT must be scrubbed", clean.contains("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9"))
        assertFalse("Activation key must be scrubbed", clean.contains("ABCD-EFGH"))
        assertFalse("Long activation key must be scrubbed", clean.contains("1234-5678-90AB-CDEF"))
        assertFalse("Registration number must be scrubbed", clean.contains("1.2026.00501"))
        assertFalse("UID path must be scrubbed", clean.contains("abc123def456"))
        assertFalse("Long numeric ID must be scrubbed", clean.contains("123456789"))
        assertFalse("Data user index must be scrubbed", clean.contains("/data/user/0/"))

        assertTrue(clean.contains("[EMAIL]"))
        assertTrue(clean.contains("[REDACTED]"))
        assertTrue(clean.contains("[KEY]"))
        assertTrue(clean.contains("[REG]"))
        assertTrue(clean.contains("/users/[UID]/"))
        assertTrue(clean.contains("[NUM]"))
    }

    @Test
    fun queue_mergesDuplicateFingerprintsAndCapsAt30Fifo() {
        val ex = IllegalStateException("Crash on user@example.com")
        SilentErrorReporter.recordReportSynchronously(
            throwable = ex,
            severity = ErrorReportSeverity.ERROR,
            screen = "Dashboard",
            operation = "LOAD",
            nowMillis = 1000L
        )
        SilentErrorReporter.recordReportSynchronously(
            throwable = ex,
            severity = ErrorReportSeverity.ERROR,
            screen = "Dashboard",
            operation = "LOAD",
            nowMillis = 2000L
        )

        val afterDupes = SilentErrorReporter.getQueuedReportsForTest(context)
        assertEquals(1, afterDupes.size)
        assertEquals(2, afterDupes.first().occurrenceCount)
        assertFalse(afterDupes.first().message.contains("user@example.com"))

        // Fill past 30 unique entries
        for (i in 1..35) {
            SilentErrorReporter.recordReportSynchronously(
                throwable = RuntimeException("Unique failure #$i"),
                severity = ErrorReportSeverity.ERROR,
                screen = "Screen_$i",
                operation = "OP_$i",
                skipDedupe = true,
                nowMillis = 10_000L + i
            )
        }
        val capped = SilentErrorReporter.getQueuedReportsForTest(context)
        assertEquals(30, capped.size)
        // Oldest merged item should have been evicted (FIFO)
        assertFalse(capped.any { it.screen == "Dashboard" })
        assertTrue(capped.any { it.screen == "Screen_35" })
    }

    @Test
    fun reportFirestoreError_ignoresErrorReportsCollectionToPreventLoops() {
        SilentErrorReporter.reportFirestoreError(
            error = RuntimeException("PERMISSION_DENIED"),
            operation = "WRITE",
            path = "error_reports/err_12345678"
        )
        assertEquals(0, SilentErrorReporter.getQueuedReportsForTest(context).size)

        SilentErrorReporter.reportFirestoreError(
            error = RuntimeException("UNAVAILABLE"),
            operation = "WRITE",
            path = "users/abcdef123456/personnel/1"
        )
        val queued = SilentErrorReporter.getQueuedReportsForTest(context)
        assertEquals(1, queued.size)
        assertEquals(ErrorReportSeverity.WARNING, queued.first().severity)
        assertFalse(queued.first().screen.contains("abcdef123456"))
    }

    @Test
    fun errorReportToMap_matchesExactFirestoreRulesSchema() {
        val entry = ErrorReportEntry(
            docId = "err_1700000000000_abcd1234ef",
            fingerprint = "0123456789abcdef0123456789abcdef",
            severity = ErrorReportSeverity.FATAL,
            errorType = "NullPointerException",
            message = "Null value",
            stackTrace = "at com.example.MainActivity.onCreate(MainActivity.kt:240)",
            screen = "DASHBOARD",
            operation = "UNCAUGHT_main",
            appVersion = "2.5.0",
            deviceModel = "Samsung SM-S918B",
            androidVersion = "Android 14 (API 34)",
            userRole = "INVALID_ROLE",
            reporterUid = "uid_test_12345",
            occurrenceCount = 0,
            status = ErrorReportStatus.OPEN,
            timestampMillis = 1700000000000L
        )
        val map = FirestoreSyncMapper.errorReportToMap(entry, includeCreatedAt = true)
        val expectedKeys = setOf(
            "fingerprint",
            "severity",
            "errorType",
            "message",
            "stackTrace",
            "screen",
            "operation",
            "appVersion",
            "deviceModel",
            "androidVersion",
            "userRole",
            "reporterUid",
            "occurrenceCount",
            "status",
            "timestampMillis",
            "updatedAt",
            "createdAt"
        )
        assertEquals(expectedKeys, map.keys)
        assertEquals("UNSELECTED", map["userRole"])
        assertEquals(1, map["occurrenceCount"])
        assertEquals("FATAL", map["severity"])
        assertEquals("OPEN", map["status"])
    }

    @Test
    fun groupErrorReports_aggregatesCountsDevicesAndSeverity() {
        val fpA = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
        val fpB = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"
        val entries = listOf(
            ErrorReportEntry(
                docId = "err_1",
                fingerprint = fpA,
                severity = ErrorReportSeverity.ERROR,
                errorType = "IllegalStateException",
                deviceModel = "Pixel 8",
                occurrenceCount = 3,
                status = ErrorReportStatus.OPEN,
                timestampMillis = 100L
            ),
            ErrorReportEntry(
                docId = "err_2",
                fingerprint = fpA,
                severity = ErrorReportSeverity.FATAL,
                errorType = "IllegalStateException",
                deviceModel = "Galaxy S24",
                occurrenceCount = 2,
                status = ErrorReportStatus.OPEN,
                timestampMillis = 200L
            ),
            ErrorReportEntry(
                docId = "err_3",
                fingerprint = fpB,
                severity = ErrorReportSeverity.WARNING,
                errorType = "IOException",
                deviceModel = "Pixel 8",
                occurrenceCount = 1,
                status = ErrorReportStatus.RESOLVED,
                timestampMillis = 300L
            )
        )
        val groups = groupErrorReports(entries)
        assertEquals(2, groups.size)
        assertEquals(fpA, groups[0].fingerprint)
        assertEquals(5, groups[0].totalOccurrences)
        assertEquals(2, groups[0].distinctDevicesCount)
        assertEquals(ErrorReportSeverity.FATAL, groups[0].highestSeverity)
        assertTrue(groups[0].hasOpen)
        assertEquals(listOf("err_1", "err_2"), groups[0].docIds)

        assertEquals(fpB, groups[1].fingerprint)
        assertFalse(groups[1].hasOpen)
    }

    @Test
    fun superAdminConsole_errorsTabFiltersExpandsAndInvokesCallbacks() {
        val fpOpen = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
        val fpResolved = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"
        var resolvedIds: List<String>? = null
        var deletedIds: List<String>? = null
        var clearedResolved = false

        val reports = listOf(
            ErrorReportEntry(
                docId = "err_open_1",
                fingerprint = fpOpen,
                severity = ErrorReportSeverity.FATAL,
                errorType = "IllegalStateException",
                message = "Sanitized failure message",
                stackTrace = "at com.example.Sample.boom(Sample.kt:42)",
                screen = "DASHBOARD",
                operation = "LOAD",
                appVersion = "2.5",
                deviceModel = "Pixel 8",
                androidVersion = "Android 14 (API 34)",
                occurrenceCount = 4,
                status = ErrorReportStatus.OPEN,
                timestampMillis = 1700000000000L
            ),
            ErrorReportEntry(
                docId = "err_res_1",
                fingerprint = fpResolved,
                severity = ErrorReportSeverity.WARNING,
                errorType = "NetworkTimeout",
                message = "Transient timeout",
                screen = "SYNC",
                occurrenceCount = 1,
                status = ErrorReportStatus.RESOLVED,
                timestampMillis = 1699999000000L
            )
        )

        composeRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                SideNavigationDrawerContent(
                    currentLang = AppLanguage.ENGLISH,
                    isDarkMode = true,
                    lastUndo = null,
                    stats = DashboardStats(0, 0, 0, 0),
                    onSelectLanguage = {},
                    onUndo = {},
                    onCheckNotifications = {},
                    onExportPdf = {},
                    onOpenBackup = {},
                    onOpenRoomDatabase = {},
                    onToggleTheme = {},
                    onOpenDeveloper = {},
                    onResetSampleData = {},
                    isSuperAdmin = true,
                    isReadOnly = false,
                    errorReports = reports,
                    onSetErrorGroupStatus = { ids, status ->
                        if (status == ErrorReportStatus.RESOLVED) resolvedIds = ids
                    },
                    onDeleteErrorGroup = { ids -> deletedIds = ids },
                    onClearResolvedErrors = { clearedResolved = true }
                )
            }
        }

        // Open standalone Errors page below Developer Info in App Settings
        composeRule.onNodeWithTag("drawer_errors_item").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_errors_page").assertIsDisplayed()
        composeRule.onNodeWithTag("super_admin_error_card_$fpOpen").assertIsDisplayed()

        // Expand trace, resolve, delete
        composeRule.onNodeWithTag("super_admin_error_expand_$fpOpen").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("super_admin_error_copy_$fpOpen").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("super_admin_error_resolve_$fpOpen").performScrollTo().performClick()
        assertEquals(listOf("err_open_1"), resolvedIds)

        composeRule.onNodeWithTag("super_admin_error_delete_$fpOpen").performScrollTo().performClick()
        assertEquals(listOf("err_open_1"), deletedIds)

        // Switch to Resolved filter & clear resolved
        composeRule.onNodeWithTag("super_admin_errors_filter_resolved").performScrollTo().performClick()
        composeRule.onNodeWithTag("super_admin_error_card_$fpResolved").assertIsDisplayed()
        composeRule.onNodeWithTag("super_admin_errors_clear_resolved_btn").performScrollTo().performClick()
        assertTrue(clearedResolved)
    }
}
