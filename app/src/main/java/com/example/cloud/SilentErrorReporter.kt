package com.example.cloud

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Silent, zero-PII diagnostic crash & error reporter.
 *
 * Safeguards:
 * - Never shows Toasts, dialogs, or UI interruptions to users.
 * - Scrubs emails, tokens, API keys, activation keys, UID paths, and long numeric IDs before persisting or uploading.
 * - Persists fatal crashes and offline errors to app-private storage (capped queue) and flushes silently when online and signed in.
 * - Deduplicates identical fingerprints in a 5-minute window (aggregating occurrenceCount) and enforces per-minute rate limits.
 * - Guards against recursive reporting loops (never reports failures originating from error_reports itself).
 */
object SilentErrorReporter {
    private const val TAG = "SilentErrorReporter"
    private const val QUEUE_FILE_NAME = "silent_error_queue.json"
    private const val MAX_QUEUE_SIZE = 30
    private const val DEDUPE_WINDOW_MS = 5 * 60 * 1000L
    private const val RATE_LIMIT_WINDOW_MS = 60 * 1000L
    private const val MAX_UPLOADS_PER_MINUTE = 12
    private const val MAX_MESSAGE_LEN = 500
    private const val MAX_STACK_LEN = 3500
    private const val MAX_TYPE_LEN = 120
    private const val MAX_SCREEN_LEN = 100
    private const val MAX_OP_LEN = 80
    private const val MAX_VERSION_LEN = 40
    private const val MAX_DEVICE_LEN = 120

    private val EMAIL_REGEX = Regex("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}")
    private val GOOGLE_API_KEY_REGEX = Regex("AIza[0-9A-Za-z_-]{10,}")
    private val OAUTH_TOKEN_REGEX = Regex("ya29\\.[0-9A-Za-z_-]+")
    private val JWT_REGEX = Regex("eyJ[0-9A-Za-z_.-]{20,}")
    private val ACTIVATION_KEY_REGEX = Regex("\\b[A-Z0-9]{4}-[A-Z0-9]{4}(?:-[A-Z0-9]{4}-[A-Z0-9]{4})?\\b")
    private val REG_NUMBER_REGEX = Regex("\\b\\d{1,3}\\.\\d{4}\\.\\d{3,}\\b")
    private val LONG_DIGITS_REGEX = Regex("\\b\\d{6,}\\b")
    private val USER_PATH_UID_REGEX = Regex("/users/[A-Za-z0-9_-]{8,}/")
    private val BARE_USER_PATH_UID_REGEX = Regex("users/[A-Za-z0-9_-]{8,}/")
    @SuppressLint("SdCardPath")
    private val FILE_PATH_USER_REGEX = Regex("/data/user/\\d+/")

    private val lock = Any()
    private val installedCrashHandler = AtomicBoolean(false)
    private val isFlushing = AtomicBoolean(false)
    private val isInsideReport = ThreadLocal<Boolean>()

    private val reporterScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var activeUserRole: String = "UNSELECTED"

    @Volatile
    private var activeScreen: String = "App"

    private val recentFingerprintTimestamps = LinkedHashMap<String, Long>()
    private val uploadTimestampsMillis = ArrayDeque<Long>()

    private fun isRobolectricRuntime(): Boolean =
        BuildConfig.DEBUG && Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

    fun init(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        installUncaughtExceptionHandlerIfNeeded()
        if (!isRobolectricRuntime()) {
            flushPendingReportsAsync()
        }
    }

    fun updateActiveContext(screen: String? = null, userRole: String? = null) {
        if (!screen.isNullOrBlank()) {
            activeScreen = sanitizeText(screen).take(MAX_SCREEN_LEN)
        }
        if (!userRole.isNullOrBlank()) {
            activeUserRole = when (userRole.uppercase(Locale.ROOT)) {
                "ADMINISTRATOR", "USER", "UNSELECTED" -> userRole.uppercase(Locale.ROOT)
                else -> "UNSELECTED"
            }
        }
    }

    private fun installUncaughtExceptionHandlerIfNeeded() {
        if (!installedCrashHandler.compareAndSet(false, true)) return
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                recordReportSynchronously(
                    throwable = throwable,
                    severity = ErrorReportSeverity.FATAL,
                    screen = activeScreen,
                    operation = "UNCAUGHT_${thread.name.take(30)}",
                    skipDedupe = true
                )
            } catch (_: Throwable) {
                // Never interfere with the crash lifecycle
            } finally {
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    fun reportNonFatal(
        throwable: Throwable,
        screen: String = activeScreen,
        operation: String = "",
        severity: ErrorReportSeverity = ErrorReportSeverity.ERROR,
        forceImmediateFlush: Boolean = true
    ) {
        if (throwable is CancellationException) return
        if (isInsideReport.get() == true) return
        isInsideReport.set(true)
        try {
            val recorded = recordReportSynchronously(
                throwable = throwable,
                severity = severity,
                screen = screen,
                operation = operation,
                skipDedupe = false
            )
            if (recorded && forceImmediateFlush && !isRobolectricRuntime()) {
                flushPendingReportsAsync()
            }
        } catch (_: Throwable) {
            // Silent by contract
        } finally {
            isInsideReport.set(false)
        }
    }

    fun reportFirestoreError(
        error: Exception,
        operation: String,
        path: String?
    ) {
        if (error is CancellationException) return
        // Critical loop guard: never report failures originating from the error_reports sink itself
        if (!path.isNullOrBlank() && path.contains("error_reports", ignoreCase = true)) return
        val sanitizedPath = path?.let { sanitizeText(it) }.orEmpty()
        val severity = when {
            sanitizedPath.contains("admin", ignoreCase = true) -> ErrorReportSeverity.ERROR
            error.message?.contains("UNAVAILABLE", ignoreCase = true) == true -> ErrorReportSeverity.WARNING
            error.message?.contains("NETWORK", ignoreCase = true) == true -> ErrorReportSeverity.WARNING
            else -> ErrorReportSeverity.ERROR
        }
        reportNonFatal(
            throwable = error,
            screen = sanitizedPath.ifBlank { "CloudSync" }.take(MAX_SCREEN_LEN),
            operation = operation.take(MAX_OP_LEN),
            severity = severity,
            forceImmediateFlush = true
        )
    }

    @SuppressLint("SdCardPath")
    fun sanitizeText(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw
            .replace(EMAIL_REGEX, "[EMAIL]")
            .replace(GOOGLE_API_KEY_REGEX, "[REDACTED]")
            .replace(OAUTH_TOKEN_REGEX, "[REDACTED]")
            .replace(JWT_REGEX, "[REDACTED]")
            .replace(ACTIVATION_KEY_REGEX, "[KEY]")
            .replace(REG_NUMBER_REGEX, "[REG]")
            .replace(USER_PATH_UID_REGEX, "/users/[UID]/")
            .replace(BARE_USER_PATH_UID_REGEX, "users/[UID]/")
            .replace(FILE_PATH_USER_REGEX, "/data/user/[X]/")
            .replace(LONG_DIGITS_REGEX, "[NUM]")
            .trim()
    }

    fun computeFingerprint(
        errorType: String,
        screen: String,
        topFrame: String
    ): String {
        val seed = "${errorType.trim().lowercase(Locale.ROOT)}|${screen.trim().lowercase(Locale.ROOT)}|${topFrame.trim()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    internal fun buildSanitizedEntry(
        throwable: Throwable,
        severity: ErrorReportSeverity,
        screen: String,
        operation: String,
        userRole: String,
        reporterUid: String = "",
        timestampMillis: Long = System.currentTimeMillis(),
        appVersion: String = safeAppVersion(),
        deviceModel: String = safeDeviceModel(),
        androidVersion: String = safeAndroidVersion()
    ): ErrorReportEntry {
        val errorType = sanitizeText(throwable::class.java.simpleName.ifBlank { "Exception" }).take(MAX_TYPE_LEN)
        val rawMessage = throwable.message ?: errorType
        val safeMessage = sanitizeText(rawMessage).take(MAX_MESSAGE_LEN)
        val rawStack = extractStackTrace(throwable)
        val safeStack = sanitizeText(rawStack).take(MAX_STACK_LEN)
        val safeScreen = sanitizeText(screen).ifBlank { "App" }.take(MAX_SCREEN_LEN)
        val safeOp = sanitizeText(operation).take(MAX_OP_LEN)
        val topFrame = rawStack
            .lineSequence()
            .firstOrNull { it.trimStart().startsWith("at com.example") }
            ?.trim()
            ?: rawStack.lineSequence().drop(1).firstOrNull()?.trim().orEmpty()
        val fingerprint = computeFingerprint(errorType, safeScreen, sanitizeText(topFrame))
        val docId = "err_${timestampMillis}_${UUID.randomUUID().toString().replace("-", "").take(10)}"

        return ErrorReportEntry(
            docId = docId,
            fingerprint = fingerprint,
            severity = severity,
            errorType = errorType,
            message = safeMessage,
            stackTrace = safeStack,
            screen = safeScreen,
            operation = safeOp,
            appVersion = appVersion.take(MAX_VERSION_LEN),
            deviceModel = deviceModel.take(MAX_DEVICE_LEN),
            androidVersion = androidVersion.take(MAX_VERSION_LEN),
            userRole = userRole,
            reporterUid = reporterUid.take(128),
            occurrenceCount = 1,
            status = ErrorReportStatus.OPEN,
            timestampMillis = timestampMillis.coerceAtLeast(0L)
        )
    }

    private fun extractStackTrace(throwable: Throwable): String {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        return sw.toString()
    }

    private fun safeAppVersion(): String = BuildConfig.VERSION_NAME.ifBlank { "unknown" }

    private fun safeDeviceModel(): String {
        val mfg = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        return listOf(mfg, model).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Android Device" }
    }

    private fun safeAndroidVersion(): String =
        "Android ${Build.VERSION.RELEASE.orEmpty().ifBlank { Build.VERSION.SDK_INT.toString() }} (API ${Build.VERSION.SDK_INT})"

    private fun queueFile(context: Context): File = File(context.filesDir, QUEUE_FILE_NAME)

    internal fun recordReportSynchronously(
        throwable: Throwable,
        severity: ErrorReportSeverity,
        screen: String,
        operation: String,
        skipDedupe: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val ctx = appContext ?: return false
        val entry = buildSanitizedEntry(
            throwable = throwable,
            severity = severity,
            screen = screen,
            operation = operation,
            userRole = activeUserRole,
            timestampMillis = nowMillis
        )
        synchronized(lock) {
            pruneOldFingerprints(nowMillis)
            val queue = loadQueueUnlocked(ctx).toMutableList()

            // If an identical report is already queued locally, bump its occurrenceCount instead of adding a duplicate
            val existingIdx = queue.indexOfFirst { it.fingerprint == entry.fingerprint && it.severity == entry.severity }
            if (existingIdx >= 0) {
                val prev = queue[existingIdx]
                queue[existingIdx] = prev.copy(
                    occurrenceCount = (prev.occurrenceCount + 1).coerceAtMost(10000),
                    timestampMillis = nowMillis,
                    message = entry.message
                )
                saveQueueUnlocked(ctx, queue)
                return false
            }

            if (!skipDedupe) {
                val lastSent = recentFingerprintTimestamps[entry.fingerprint]
                if (lastSent != null && (nowMillis - lastSent) < DEDUPE_WINDOW_MS) {
                    return false
                }
            }

            queue.add(entry)
            while (queue.size > MAX_QUEUE_SIZE) {
                queue.removeAt(0)
            }
            saveQueueUnlocked(ctx, queue)
            return true
        }
    }

    fun getQueuedReportsCount(context: Context? = appContext): Int {
        val ctx = context ?: return 0
        synchronized(lock) {
            return loadQueueUnlocked(ctx).size
        }
    }

    internal fun getQueuedReportsForTest(context: Context): List<ErrorReportEntry> {
        synchronized(lock) {
            return loadQueueUnlocked(context)
        }
    }

    internal fun clearQueueAndStateForTest(context: Context) {
        synchronized(lock) {
            recentFingerprintTimestamps.clear()
            uploadTimestampsMillis.clear()
            runCatching { queueFile(context).delete() }
        }
    }

    fun flushPendingReportsAsync() {
        val ctx = appContext ?: return
        if (isRobolectricRuntime()) return
        if (!isFlushing.compareAndSet(false, true)) return
        reporterScope.launch {
            try {
                flushPendingReportsInternal(ctx)
            } catch (_: Throwable) {
                // Silent by contract
            } finally {
                isFlushing.set(false)
            }
        }
    }

    private suspend fun flushPendingReportsInternal(context: Context) {
        val authUser = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return
        if (!authUser.isEmailVerified) return
        val db = runCatching {
            val dbId = context.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(dbId)
        }.getOrNull() ?: return

        val snapshot = synchronized(lock) { loadQueueUnlocked(context) }
        if (snapshot.isEmpty()) return

        val successfullyUploaded = mutableSetOf<String>()
        for (item in snapshot) {
            val now = System.currentTimeMillis()
            val allowedByRateLimit = synchronized(lock) {
                pruneRateLimitWindow(now)
                if (uploadTimestampsMillis.size >= MAX_UPLOADS_PER_MINUTE) {
                    false
                } else {
                    uploadTimestampsMillis.addLast(now)
                    true
                }
            }
            if (!allowedByRateLimit) break

            val safeEntry = item.copy(
                reporterUid = authUser.uid.take(128),
                status = ErrorReportStatus.OPEN
            )
            val safeDocId = item.docId
                .takeIf { Regex("^[A-Za-z0-9_-]{8,80}$").matches(it) }
                ?: "err_${now}_${UUID.randomUUID().toString().replace("-", "").take(10)}"
            try {
                db.collection("error_reports")
                    .document(safeDocId)
                    .set(FirestoreSyncMapper.errorReportToMap(safeEntry, includeCreatedAt = true))
                    .await()
                successfullyUploaded.add(item.docId)
                synchronized(lock) {
                    recentFingerprintTimestamps[item.fingerprint] = now
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Deferred silent error report upload: ${e::class.java.simpleName}")
                // Keep remaining items queued silently for next retry
                break
            }
        }

        if (successfullyUploaded.isNotEmpty()) {
            synchronized(lock) {
                val remaining = loadQueueUnlocked(context).filterNot { it.docId in successfullyUploaded }
                saveQueueUnlocked(context, remaining)
            }
        }
    }

    private fun pruneOldFingerprints(nowMillis: Long) {
        val iterator = recentFingerprintTimestamps.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if ((nowMillis - entry.value) >= DEDUPE_WINDOW_MS) {
                iterator.remove()
            }
        }
    }

    private fun pruneRateLimitWindow(nowMillis: Long) {
        while (uploadTimestampsMillis.isNotEmpty() && (nowMillis - uploadTimestampsMillis.first()) >= RATE_LIMIT_WINDOW_MS) {
            uploadTimestampsMillis.removeFirst()
        }
    }

    private fun loadQueueUnlocked(context: Context): List<ErrorReportEntry> {
        val file = queueFile(context)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val fp = obj.optString("fingerprint").trim()
                    val docId = obj.optString("docId").trim()
                    val errorType = obj.optString("errorType").trim()
                    if (fp.length != 32 || docId.isEmpty() || errorType.isEmpty()) continue
                    add(
                        ErrorReportEntry(
                            docId = docId,
                            fingerprint = fp,
                            severity = ErrorReportSeverity.fromCode(obj.optString("severity")),
                            errorType = errorType,
                            message = obj.optString("message"),
                            stackTrace = obj.optString("stackTrace"),
                            screen = obj.optString("screen"),
                            operation = obj.optString("operation"),
                            appVersion = obj.optString("appVersion"),
                            deviceModel = obj.optString("deviceModel"),
                            androidVersion = obj.optString("androidVersion"),
                            userRole = obj.optString("userRole", "UNSELECTED"),
                            reporterUid = "",
                            occurrenceCount = obj.optInt("occurrenceCount", 1).coerceIn(1, 10000),
                            status = ErrorReportStatus.OPEN,
                            timestampMillis = obj.optLong("timestampMillis", 0L).coerceAtLeast(0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveQueueUnlocked(context: Context, entries: List<ErrorReportEntry>) {
        runCatching {
            val file = queueFile(context)
            if (entries.isEmpty()) {
                if (file.exists()) file.delete()
                return
            }
            val arr = JSONArray()
            entries.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("docId", item.docId)
                        put("fingerprint", item.fingerprint)
                        put("severity", item.severity.code)
                        put("errorType", item.errorType)
                        put("message", item.message)
                        put("stackTrace", item.stackTrace)
                        put("screen", item.screen)
                        put("operation", item.operation)
                        put("appVersion", item.appVersion)
                        put("deviceModel", item.deviceModel)
                        put("androidVersion", item.androidVersion)
                        put("userRole", item.userRole)
                        put("occurrenceCount", item.occurrenceCount)
                        put("timestampMillis", item.timestampMillis)
                    }
                )
            }
            val tmpFile = File(context.filesDir, "$QUEUE_FILE_NAME.tmp")
            tmpFile.writeText(arr.toString(), Charsets.UTF_8)
            if (!tmpFile.renameTo(file)) {
                file.writeText(arr.toString(), Charsets.UTF_8)
                tmpFile.delete()
            }
        }
    }
}
