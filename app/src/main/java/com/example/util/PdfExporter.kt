package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.LeaveStatus
import com.example.data.PermanenceMonthSummary
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.data.formatWilaya
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object PdfExporter {

    private fun ellipsizeText(text: String, paint: Paint, maxWidthPx: Float): String {
        if (text.isEmpty() || maxWidthPx <= 4f) return ""
        val tp = TextPaint(paint)
        return TextUtils.ellipsize(text, tp, maxWidthPx, TextUtils.TruncateAt.END).toString()
    }

    fun buildPdfFile(
        context: Context,
        personnelList: List<Personnel>,
        lang: AppLanguage = AppLanguage.ARABIC
    ): File {
        val pdfDocument = PdfDocument()
        try {
            // A4 page: 595 x 842 points
            val pageWidth = 595
            val pageHeight = 842
            var pageNumber = 1
            val isRtl = lang.isRtl
            val defaultTextAlign = if (isRtl) Paint.Align.RIGHT else Paint.Align.LEFT

            val titlePaint = Paint().apply {
                color = Color.rgb(15, 23, 42)
                textSize = 17f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                this.textAlign = Paint.Align.CENTER
            }

            val subTitlePaint = Paint().apply {
                color = Color.rgb(2, 132, 199)
                textSize = 10.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                this.textAlign = Paint.Align.CENTER
            }

            val metaPaint = Paint().apply {
                color = Color.rgb(71, 85, 105)
                textSize = 8.5f
                this.textAlign = defaultTextAlign
            }

            val headerBgPaint = Paint().apply {
                color = Color.rgb(241, 245, 249)
                style = Paint.Style.FILL
            }

            val headerTextPaint = Paint().apply {
                color = Color.rgb(15, 23, 42)
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                this.textAlign = defaultTextAlign
            }

            val rowTextPaint = Paint().apply {
                color = Color.rgb(30, 41, 59)
                textSize = 8f
                this.textAlign = defaultTextAlign
            }

            val borderPaint = Paint().apply {
                color = Color.rgb(203, 213, 225)
                style = Paint.Style.STROKE
                strokeWidth = 0.7f
            }

            val overduePaint = Paint().apply {
                color = Color.rgb(220, 38, 38)
                textSize = 8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                this.textAlign = defaultTextAlign
            }

            val atHomePaint = Paint().apply {
                color = Color.rgb(2, 132, 199)
                textSize = 8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                this.textAlign = defaultTextAlign
            }

            val todayPaint = Paint().apply {
                color = Color.rgb(217, 119, 6)
                textSize = 8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                this.textAlign = defaultTextAlign
            }

            val dutyPaint = Paint().apply {
                color = Color.rgb(5, 150, 105)
                textSize = 8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                this.textAlign = defaultTextAlign
            }

            val itemsPerPage = 22
            val chunks = personnelList.chunked(itemsPerPage)
            val totalPages = if (chunks.isEmpty()) 1 else chunks.size
            val printDate = DateFormats.formatDateTimeMinute(System.currentTimeMillis())

            val titleText = "Respite Pulse - ${AppStrings.get("pdf_export_title", lang)}"
            val subtitleText = AppStrings.get("pdf_export_subtitle", lang)
            val colRank = AppStrings.get("pdf_col_rank", lang)
            val colName = AppStrings.get("pdf_col_name", lang)
            val colWilaya = AppStrings.get("pdf_col_wilaya", lang)
            val colReg = AppStrings.get("pdf_col_reg", lang)
            val colStart = AppStrings.get("pdf_col_start", lang)
            val colReturn = AppStrings.get("pdf_col_return", lang)
            val colStatus = AppStrings.get("pdf_col_status", lang)

            val tableRight = (pageWidth - 25).toFloat()
            val tableLeft = 25f
            val metaMaxWidth = (tableRight - tableLeft) * 0.46f

            val xRank = if (isRtl) tableRight - 5f else tableLeft + 5f
            val xName = if (isRtl) tableRight - 72f else tableLeft + 75f
            val xWilaya = if (isRtl) tableRight - 170f else tableLeft + 170f
            val xReg = if (isRtl) tableRight - 245f else tableLeft + 245f
            val xStart = if (isRtl) tableRight - 315f else tableLeft + 315f
            val xReturn = if (isRtl) tableRight - 378f else tableLeft + 378f
            val xStatus = if (isRtl) tableRight - 442f else tableLeft + 442f

            val wRank = 63f
            val wName = 91f
            val wWilaya = 71f
            val wReg = 66f
            val wStart = 59f
            val wReturn = 60f
            val wStatus = (tableRight - tableLeft) - 446f

            for ((index, pageItems) in (if (chunks.isEmpty()) listOf(emptyList()) else chunks).withIndex()) {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                val page = pdfDocument.startPage(pageInfo)
                val canvas: Canvas = page.canvas

                canvas.drawText(ellipsizeText(titleText, titlePaint, pageWidth - 50f), pageWidth / 2f, 38f, titlePaint)
                canvas.drawText(ellipsizeText(subtitleText, subTitlePaint, pageWidth - 50f), pageWidth / 2f, 54f, subTitlePaint)

                val metaLeft = ellipsizeText("${AppStrings.get("pdf_extracted_at", lang)} $printDate", metaPaint, metaMaxWidth)
                val metaRight = ellipsizeText(
                    "${AppStrings.get("pdf_total_records", lang)} ${personnelList.size} | ${AppStrings.get("pdf_page", lang)} ${index + 1} ${AppStrings.get("pdf_of", lang)} $totalPages",
                    metaPaint,
                    metaMaxWidth
                )

                if (isRtl) {
                    canvas.drawText(metaLeft, tableRight, 75f, metaPaint)
                    canvas.drawText(metaRight, tableLeft + metaMaxWidth, 75f, metaPaint)
                } else {
                    canvas.drawText(metaLeft, tableLeft, 75f, metaPaint)
                    canvas.drawText(metaRight, tableRight - metaMaxWidth, 75f, metaPaint)
                }

                val startY = 92f
                val rowHeight = 28f

                canvas.drawRect(tableLeft, startY, tableRight, startY + rowHeight, headerBgPaint)
                canvas.drawRect(tableLeft, startY, tableRight, startY + rowHeight, borderPaint)

                val headerY = startY + 18f
                canvas.drawText(ellipsizeText(colRank, headerTextPaint, wRank), xRank, headerY, headerTextPaint)
                canvas.drawText(ellipsizeText(colName, headerTextPaint, wName), xName, headerY, headerTextPaint)
                canvas.drawText(ellipsizeText(colWilaya, headerTextPaint, wWilaya), xWilaya, headerY, headerTextPaint)
                canvas.drawText(ellipsizeText(colReg, headerTextPaint, wReg), xReg, headerY, headerTextPaint)
                canvas.drawText(ellipsizeText(colStart, headerTextPaint, wStart), xStart, headerY, headerTextPaint)
                canvas.drawText(ellipsizeText(colReturn, headerTextPaint, wReturn), xReturn, headerY, headerTextPaint)
                canvas.drawText(ellipsizeText(colStatus, headerTextPaint, wStatus), xStatus, headerY, headerTextPaint)

                var currentY = startY + rowHeight

                pageItems.forEachIndexed { i, p ->
                    val bg = if (i % 2 == 1) Color.rgb(248, 250, 252) else Color.WHITE
                    val rowBgPaint = Paint().apply { color = bg; style = Paint.Style.FILL }
                    canvas.drawRect(tableLeft, currentY, tableRight, currentY + rowHeight, rowBgPaint)
                    canvas.drawRect(tableLeft, currentY, tableRight, currentY + rowHeight, borderPaint)

                    val textY = currentY + 18f
                    canvas.drawText(ellipsizeText(formatRank(p.rank, lang), rowTextPaint, wRank), xRank, textY, rowTextPaint)
                    canvas.drawText(ellipsizeText(p.getLocalizedName(lang), rowTextPaint, wName), xName, textY, rowTextPaint)
                    canvas.drawText(ellipsizeText(formatWilaya(p.wilaya, lang, includeCode = false), rowTextPaint, wWilaya), xWilaya, textY, rowTextPaint)
                    canvas.drawText(ellipsizeText(p.registrationNumber, rowTextPaint, wReg), xReg, textY, rowTextPaint)
                    canvas.drawText(ellipsizeText(p.formattedStartDate, rowTextPaint, wStart), xStart, textY, rowTextPaint)
                    canvas.drawText(ellipsizeText(p.formattedReturnDate, rowTextPaint, wReturn), xReturn, textY, rowTextPaint)

                    val (statusText, statusPaint) = when (p.status) {
                        LeaveStatus.AT_HOME -> p.getCountdownText(lang) to atHomePaint
                        LeaveStatus.RETURNING_TODAY -> p.status.getCompactBadgeLabel(lang) to todayPaint
                        LeaveStatus.OVERDUE -> p.getCountdownText(lang) to overduePaint
                        LeaveStatus.ON_DUTY -> p.status.getCompactBadgeLabel(lang) to dutyPaint
                        LeaveStatus.UPCOMING -> p.getCountdownText(lang) to atHomePaint
                    }
                    canvas.drawText(ellipsizeText(statusText, statusPaint, wStatus), xStatus, textY, statusPaint)

                    currentY += rowHeight
                }

                val footerPaint = Paint().apply {
                    color = Color.rgb(148, 163, 184)
                    textSize = 8f
                    this.textAlign = Paint.Align.CENTER
                }
                canvas.drawText(ellipsizeText(AppStrings.get("pdf_footer", lang), footerPaint, pageWidth - 50f), pageWidth / 2f, pageHeight - 25f, footerPaint)

                pdfDocument.finishPage(page)
                pageNumber++
            }

            val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val pdfFile = File(reportsDir, "respite_pulse_report_${lang.code}.pdf")
            FileOutputStream(pdfFile).use { out ->
                pdfDocument.writeTo(out)
            }
            return pdfFile
        } finally {
            pdfDocument.close()
        }
    }

    fun sharePdfFile(
        context: Context,
        pdfFile: File,
        lang: AppLanguage = AppLanguage.ARABIC
    ) {
        runCatching {
            val titleText = "Respite Pulse - ${AppStrings.get("pdf_export_title", lang)}"
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, titleText)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(shareIntent, AppStrings.get("pdf_share_chooser", lang))
            if (context !is android.app.Activity) {
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }.onFailure { err ->
            Toast.makeText(
                context,
                err.localizedMessage ?: AppStrings.get("pdf_share_chooser", lang),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun generateAndSharePdf(
        context: Context,
        personnelList: List<Personnel>,
        lang: AppLanguage = AppLanguage.ARABIC
    ) {
        val fileResult = runCatching { buildPdfFile(context, personnelList, lang) }
        fileResult.onSuccess { pdfFile ->
            sharePdfFile(context, pdfFile, lang)
        }.onFailure { err ->
            Toast.makeText(
                context,
                err.localizedMessage ?: AppStrings.get("pdf_share_chooser", lang),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    internal interface PermanencePdfAdapter {
        fun startPage(width: Int, height: Int, pageNumber: Int): Canvas
        fun finishPage()
        fun writeTo(file: File)
        fun close()
    }

    private class AndroidPdfDocumentAdapter : PermanencePdfAdapter {
        private val doc = PdfDocument()
        private var currentPage: PdfDocument.Page? = null

        override fun startPage(width: Int, height: Int, pageNumber: Int): Canvas {
            val info = PdfDocument.PageInfo.Builder(width, height, pageNumber).create()
            val page = doc.startPage(info)
            currentPage = page
            return page.canvas
        }

        override fun finishPage() {
            currentPage?.let { doc.finishPage(it) }
            currentPage = null
        }

        override fun writeTo(file: File) {
            FileOutputStream(file).use { fos ->
                doc.writeTo(fos)
            }
        }

        override fun close() {
            doc.close()
        }
    }

    fun buildPermanencePdfFile(
        context: Context,
        summary: PermanenceMonthSummary,
        lang: AppLanguage = AppLanguage.ARABIC
    ): File = buildPermanencePdfFileWithAdapter(context, summary, lang, AndroidPdfDocumentAdapter())

    internal fun buildPermanencePdfFileWithAdapter(
        context: Context,
        summary: PermanenceMonthSummary,
        lang: AppLanguage = AppLanguage.ARABIC,
        pdfAdapter: PermanencePdfAdapter
    ): File {
        try {
            val pageWidth = 595
            val pageHeight = 842
            val isRtl = lang.isRtl
            val textAlign = if (isRtl) Paint.Align.RIGHT else Paint.Align.LEFT

            val titlePaint = Paint().apply {
                color = Color.rgb(15, 23, 42)
                textSize = 16.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                this.textAlign = Paint.Align.CENTER
            }
            val subPaint = Paint().apply {
                color = Color.rgb(13, 148, 136)
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                this.textAlign = Paint.Align.CENTER
            }
            val headerPaint = Paint().apply {
                color = Color.rgb(15, 23, 42)
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                this.textAlign = textAlign
            }
            val rowPaint = Paint().apply {
                color = Color.rgb(30, 41, 59)
                textSize = 8.2f
                this.textAlign = textAlign
            }
            val weekendRowBg = Paint().apply {
                color = Color.rgb(240, 253, 250)
                style = Paint.Style.FILL
            }
            val headerBg = Paint().apply {
                color = Color.rgb(241, 245, 249)
                style = Paint.Style.FILL
            }
            val borderPaint = Paint().apply {
                color = Color.rgb(203, 213, 225)
                style = Paint.Style.STROKE
                strokeWidth = 0.7f
            }

            val dayFmt = SimpleDateFormat(
                "EEEE dd/MM/yyyy",
                when (lang) {
                    AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
                    AppLanguage.FRENCH, AppLanguage.TAMAZIGHT -> Locale.FRENCH
                    AppLanguage.ENGLISH -> Locale.ENGLISH
                }
            )
            val monthTitleFmt = SimpleDateFormat(
                "MMMM yyyy",
                when (lang) {
                    AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
                    AppLanguage.FRENCH, AppLanguage.TAMAZIGHT -> Locale.FRENCH
                    AppLanguage.ENGLISH -> Locale.ENGLISH
                }
            )
            val monthCal = Calendar.getInstance().apply {
                set(Calendar.YEAR, summary.year)
                set(Calendar.MONTH, summary.monthZeroBased)
                set(Calendar.DAY_OF_MONTH, 1)
            }
            val monthLabel = monthTitleFmt.format(monthCal.time)

            val itemsPerPage = 31
            val chunks = summary.dayEvaluations.chunked(itemsPerPage).ifEmpty { listOf(emptyList()) }

            val pdfTitle = AppStrings.get("permanence_pdf_title", lang)
            val colDate = AppStrings.get("permanence_pdf_col_date", lang)
            val colPerson = AppStrings.get("permanence_pdf_col_person", lang)
            val colRank = AppStrings.get("permanence_pdf_col_rank", lang)
            val colType = AppStrings.get("permanence_pdf_col_type", lang)

            chunks.forEachIndexed { pageIdx, rows ->
                val canvas: Canvas = pdfAdapter.startPage(pageWidth, pageHeight, pageIdx + 1)

                canvas.drawText(ellipsizeText(pdfTitle, titlePaint, 520f), pageWidth / 2f, 40f, titlePaint)
                canvas.drawText(
                    ellipsizeText("$monthLabel  •  ${summary.totalAssignedDays}/${summary.daysInMonth}", subPaint, 520f),
                    pageWidth / 2f,
                    58f,
                    subPaint
                )

                val margin = 24f
                val tableTop = 76f
                val rowHeight = 22f

                canvas.drawRect(margin, tableTop, pageWidth - margin, tableTop + 24f, headerBg)
                canvas.drawRect(margin, tableTop, pageWidth - margin, tableTop + 24f, borderPaint)

                if (isRtl) {
                    canvas.drawText(ellipsizeText(colDate, headerPaint, 150f), 564f, tableTop + 16f, headerPaint)
                    canvas.drawText(ellipsizeText(colPerson, headerPaint, 180f), 400f, tableTop + 16f, headerPaint)
                    canvas.drawText(ellipsizeText(colRank, headerPaint, 110f), 210f, tableTop + 16f, headerPaint)
                    canvas.drawText(ellipsizeText(colType, headerPaint, 72f), 96f, tableTop + 16f, headerPaint)
                } else {
                    canvas.drawText(ellipsizeText(colDate, headerPaint, 150f), 30f, tableTop + 16f, headerPaint)
                    canvas.drawText(ellipsizeText(colPerson, headerPaint, 180f), 192f, tableTop + 16f, headerPaint)
                    canvas.drawText(ellipsizeText(colRank, headerPaint, 110f), 382f, tableTop + 16f, headerPaint)
                    canvas.drawText(ellipsizeText(colType, headerPaint, 72f), 498f, tableTop + 16f, headerPaint)
                }

                var y = tableTop + 24f
                rows.forEach { dayEval ->
                    if (dayEval.isWeekendDay) {
                        canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, weekendRowBg)
                    }
                    canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, borderPaint)

                    val dateText = dayFmt.format(Date(dayEval.dateMillis))
                    val nameText = dayEval.assignedPersonnel?.getLocalizedName(lang) ?: "-"
                    val rankText = dayEval.assignedPersonnel?.let { formatRank(it.rank, lang) } ?: "-"
                    val typeText = if (dayEval.isWeekendDay) {
                        AppStrings.get("permanence_weekend_badge", lang)
                    } else {
                        AppStrings.get("permanence_weekday_badge", lang)
                    }

                    val textY = y + 14.5f
                    if (isRtl) {
                        canvas.drawText(ellipsizeText(dateText, rowPaint, 150f), 564f, textY, rowPaint)
                        canvas.drawText(ellipsizeText(nameText, rowPaint, 180f), 400f, textY, rowPaint)
                        canvas.drawText(ellipsizeText(rankText, rowPaint, 110f), 210f, textY, rowPaint)
                        canvas.drawText(ellipsizeText(typeText, rowPaint, 72f), 96f, textY, rowPaint)
                    } else {
                        canvas.drawText(ellipsizeText(dateText, rowPaint, 150f), 30f, textY, rowPaint)
                        canvas.drawText(ellipsizeText(nameText, rowPaint, 180f), 192f, textY, rowPaint)
                        canvas.drawText(ellipsizeText(rankText, rowPaint, 110f), 382f, textY, rowPaint)
                        canvas.drawText(ellipsizeText(typeText, rowPaint, 72f), 498f, textY, rowPaint)
                    }
                    y += rowHeight
                }

                pdfAdapter.finishPage()
            }

            if (summary.rosterStats.isNotEmpty()) {
                val canvas = pdfAdapter.startPage(pageWidth, pageHeight, chunks.size + 1)

                canvas.drawText(
                    ellipsizeText(AppStrings.get("permanence_pdf_col_roster", lang), titlePaint, 520f),
                    pageWidth / 2f,
                    40f,
                    titlePaint
                )
                canvas.drawText(
                    ellipsizeText("$monthLabel  •  ${summary.rosterStats.size}", subPaint, 520f),
                    pageWidth / 2f,
                    58f,
                    subPaint
                )

                val margin = 24f
                val tableTop = 76f
                val rowHeight = 22f
                canvas.drawRect(margin, tableTop, pageWidth - margin, tableTop + 24f, headerBg)
                canvas.drawRect(margin, tableTop, pageWidth - margin, tableTop + 24f, borderPaint)

                val colName = AppStrings.get("pdf_col_name", lang)
                val colRank = AppStrings.get("pdf_col_rank", lang)
                val colTotal = AppStrings.get("permanence_pdf_col_total", lang)
                val colWknd = AppStrings.get("permanence_pdf_col_weekend", lang)
                val colWkdy = AppStrings.get("permanence_pdf_col_weekday", lang)

                if (isRtl) {
                    canvas.drawText(ellipsizeText(colName, headerPaint, 165f), 564f, tableTop + 16f, headerPaint)
                    canvas.drawText(ellipsizeText(colRank, headerPaint, 110f), 388f, tableTop + 16f, headerPaint)
                    canvas.drawText(ellipsizeText(colTotal, headerPaint, 64f), 264f, tableTop + 16f, headerPaint)
                    canvas.drawText(ellipsizeText(colWknd, headerPaint, 82f), 190f, tableTop + 16f, headerPaint)
                    canvas.drawText(ellipsizeText(colWkdy, headerPaint, 82f), 98f, tableTop + 16f, headerPaint)
                } else {
                    canvas.drawText(ellipsizeText(colName, headerPaint, 165f), 30f, tableTop + 16f, headerPaint)
                    canvas.drawText(ellipsizeText(colRank, headerPaint, 110f), 205f, tableTop + 16f, headerPaint)
                    canvas.drawText(ellipsizeText(colTotal, headerPaint, 64f), 325f, tableTop + 16f, headerPaint)
                    canvas.drawText(ellipsizeText(colWknd, headerPaint, 82f), 398f, tableTop + 16f, headerPaint)
                    canvas.drawText(ellipsizeText(colWkdy, headerPaint, 82f), 490f, tableTop + 16f, headerPaint)
                }

                var y = tableTop + 24f
                summary.rosterStats.take(30).forEachIndexed { idx, stat ->
                    if (idx % 2 == 1) {
                        canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, headerBg)
                    }
                    canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, borderPaint)
                    val textY = y + 14.5f
                    val nameStr = stat.personnel.getLocalizedName(lang)
                    val rankStr = formatRank(stat.personnel.rank, lang)
                    val totalStr = stat.totalDaysCount.toString()
                    val wkndStr = stat.weekendDaysCount.toString()
                    val wkdyStr = stat.weekdayCount.toString()
                    if (isRtl) {
                        canvas.drawText(ellipsizeText(nameStr, rowPaint, 165f), 564f, textY, rowPaint)
                        canvas.drawText(ellipsizeText(rankStr, rowPaint, 110f), 388f, textY, rowPaint)
                        canvas.drawText(totalStr, 264f, textY, rowPaint)
                        canvas.drawText(wkndStr, 190f, textY, rowPaint)
                        canvas.drawText(wkdyStr, 98f, textY, rowPaint)
                    } else {
                        canvas.drawText(ellipsizeText(nameStr, rowPaint, 165f), 30f, textY, rowPaint)
                        canvas.drawText(ellipsizeText(rankStr, rowPaint, 110f), 205f, textY, rowPaint)
                        canvas.drawText(totalStr, 325f, textY, rowPaint)
                        canvas.drawText(wkndStr, 398f, textY, rowPaint)
                        canvas.drawText(wkdyStr, 490f, textY, rowPaint)
                    }
                    y += rowHeight
                }
                pdfAdapter.finishPage()
            }

            val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val pdfFile = File(reportsDir, "permanence_du_bureau_${summary.yearMonth}.pdf")
            pdfAdapter.writeTo(pdfFile)
            return pdfFile
        } finally {
            pdfAdapter.close()
        }
    }
}
