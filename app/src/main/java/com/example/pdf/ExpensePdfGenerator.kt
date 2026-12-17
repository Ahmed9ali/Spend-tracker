package com.example.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseEntity
import com.example.util.AppDate
import com.example.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PdfReportInfo(
    val file: File,
    val fileName: String,
    val createdAtMillis: Long,
    val sizeBytes: Long,
)

private data class WeeklySummaryRow(
    val weekIndex: Int,
    val weekStart: AppDate,
    val weekEnd: AppDate,
    val count: Int,
    val weeklyAmount: Double,
    val dailyAverage: Double,
)

private data class DailySummaryRow(
    val date: AppDate,
    val count: Int,
    val dailySpend: Double,
)

object ExpensePdfGenerator {

    private const val PAGE_WIDTH = 595 // A4 width in points (72 dpi)
    private const val PAGE_HEIGHT = 842 // A4 height in points
    private const val MARGIN_H = 36f
    private const val MARGIN_TOP = 36f
    private const val MARGIN_BOTTOM = 44f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN_H * 2

    private const val EMERALD_DARK = 0xFF0D5C4B.toInt()
    private const val MINT_LIGHT = 0xFFD9F7EB.toInt()
    private const val CREAM_ROW = 0xFFF7F3EC.toInt()
    private const val TOTAL_BAR_BG = 0xFFEAF6F0.toInt()
    private const val INK_PRIMARY = 0xFF181C1A.toInt()
    private const val INK_MUTED = 0xFF5A635E.toInt()
    private const val BORDER_LIGHT = 0xFFDCD5C9.toInt()
    private const val TERRACOTTA = 0xFFC45A28.toInt()

    fun reportsDirectory(context: Context): File {
        return File(context.filesDir, "reports").apply {
            if (!exists()) mkdirs()
        }
    }

    fun listReports(context: Context): List<PdfReportInfo> {
        val dir = reportsDirectory(context)
        return dir.listFiles { file -> file.isFile && file.extension.equals("pdf", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?.map { file ->
                PdfReportInfo(
                    file = file,
                    fileName = file.name,
                    createdAtMillis = file.lastModified(),
                    sizeBytes = file.length(),
                )
            }
            ?: emptyList()
    }

    fun deleteReport(file: File): Boolean = file.exists() && file.delete()

    fun getShareUri(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
    }

    fun buildShareIntent(context: Context, file: File): Intent {
        val uri = getShareUri(context, file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "SpeakSpend Expense Report - ${file.nameWithoutExtension}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun buildViewIntent(context: Context, file: File): Intent {
        val uri = getShareUri(context, file)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun copyToUri(context: Context, sourceFile: File, destinationUri: Uri): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(out)
                    }
                } ?: return@withContext false
                true
            }.getOrDefault(false)
        }

    suspend fun generateReport(
        context: Context,
        reportTitle: String,
        filePrefix: String,
        expenses: List<ExpenseEntity>,
        currencySymbol: String,
        daysInPeriod: Int,
    ): File = withContext(Dispatchers.IO) {
        val sortedExpenses = expenses.sortedWith(
            compareBy<ExpenseEntity> { it.expenseDateEpochDay }.thenBy { it.createdAtMillis },
        )
        val totalSpend = sortedExpenses.sumOf { it.cost }
        val activeDays = sortedExpenses.map { it.expenseDateEpochDay }.distinct().size.coerceAtLeast(1)
        val avgPerDay = if (daysInPeriod > 0) totalSpend / daysInPeriod else totalSpend / activeDays

        val weeklyRows = buildWeeklySummary(sortedExpenses)
        val avgPerWeek = if (weeklyRows.isNotEmpty()) totalSpend / weeklyRows.size else totalSpend
        val dailyRows = buildDailySummary(sortedExpenses)

        val categoryTotals: List<Pair<ExpenseCategory, Double>> = sortedExpenses
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.cost } }
            .entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }

        val document = PdfDocument()
        val paints = PdfPaints()

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas
        var y = MARGIN_TOP

        fun startNewPage() {
            drawFooter(canvas, pageNumber, paints)
            document.finishPage(page)
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            y = MARGIN_TOP
        }

        fun ensureSpace(neededHeight: Float): Boolean {
            if (y + neededHeight > PAGE_HEIGHT - MARGIN_BOTTOM) {
                startNewPage()
                return true
            }
            return false
        }

        // --- Header Banner ---
        val headerRect = RectF(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + 74f)
        paints.fill.color = EMERALD_DARK
        canvas.drawRoundRect(headerRect, 12f, 12f, paints.fill)

        paints.titleWhite.textSize = 20f
        canvas.drawText("SpeakSpend", MARGIN_H + 18f, y + 29f, paints.titleWhite)

        paints.subtitleMint.textSize = 10.5f
        canvas.drawText("OFFLINE EXPENSE STATEMENT", MARGIN_H + 18f, y + 48f, paints.subtitleMint)

        val dateStamp = SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault()).format(Date())
        paints.rightWhite.textSize = 15f
        canvas.drawText(reportTitle, PAGE_WIDTH - MARGIN_H - 18f, y + 30f, paints.rightWhite)
        paints.rightMint.textSize = 9.5f
        canvas.drawText("Generated $dateStamp", PAGE_WIDTH - MARGIN_H - 18f, y + 48f, paints.rightMint)

        y += 88f

        // --- KPI Summary Cards (4 columns) ---
        val cardGap = 10f
        val cardWidth = (CONTENT_WIDTH - cardGap * 3) / 4f
        val cardHeight = 56f
        val kpis = listOf(
            "TOTAL SPEND" to FormatUtils.formatCurrency(totalSpend, currencySymbol),
            "DAILY AVG" to FormatUtils.formatCurrency(avgPerDay, currencySymbol),
            "WEEKLY AVG" to FormatUtils.formatCurrency(avgPerWeek, currencySymbol),
            "ENTRIES" to "${sortedExpenses.size} items",
        )

        kpis.forEachIndexed { index, (label, value) ->
            val left = MARGIN_H + index * (cardWidth + cardGap)
            val rect = RectF(left, y, left + cardWidth, y + cardHeight)
            paints.fill.color = CREAM_ROW
            canvas.drawRoundRect(rect, 9f, 9f, paints.fill)
            paints.stroke.color = BORDER_LIGHT
            paints.stroke.strokeWidth = 1f
            canvas.drawRoundRect(rect, 9f, 9f, paints.stroke)

            canvas.drawText(label, left + 10f, y + 19f, paints.kpiLabel)
            val truncatedVal = ellipsize(value, paints.kpiValue, cardWidth - 20f)
            canvas.drawText(truncatedVal, left + 10f, y + 41f, paints.kpiValue)
        }

        y += cardHeight + 18f

        // --- Section 1: Weekly Amount Summary ---
        if (weeklyRows.isNotEmpty()) {
            ensureSpace(56f)
            canvas.drawText("Weekly Amount Summary", MARGIN_H, y, paints.sectionHeading)
            y += 10f

            fun drawWeeklyHeader(): Float {
                val box = RectF(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + 22f)
                paints.fill.color = MINT_LIGHT
                canvas.drawRoundRect(box, 6f, 6f, paints.fill)
                val ty = y + 14.5f
                canvas.drawText("WEEK", MARGIN_H + 8f, ty, paints.tableHeader)
                canvas.drawText("DATE RANGE", MARGIN_H + 92f, ty, paints.tableHeader)
                canvas.drawText("ITEMS", MARGIN_H + 295f, ty, paints.tableHeader)
                canvas.drawText("DAILY AVG", MARGIN_H + 425f, ty, paints.tableHeaderRight)
                canvas.drawText("WEEKLY AMOUNT", PAGE_WIDTH - MARGIN_H - 8f, ty, paints.tableHeaderRight)
                return y + 24f
            }

            y = drawWeeklyHeader()
            weeklyRows.forEachIndexed { idx, row ->
                if (ensureSpace(22f)) {
                    y = drawWeeklyHeader()
                }
                if (idx % 2 == 1) {
                    paints.fill.color = CREAM_ROW
                    canvas.drawRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + 20f, paints.fill)
                }
                val ty = y + 13.5f
                val rangeStr = "${row.weekStart.formatShortMonthDay()} – ${row.weekEnd.formatShortMonthDay()}"
                canvas.drawText("Week ${row.weekIndex}", MARGIN_H + 8f, ty, paints.bodyBold)
                canvas.drawText(rangeStr, MARGIN_H + 92f, ty, paints.bodyRegular)
                canvas.drawText("${row.count}", MARGIN_H + 295f, ty, paints.bodyMuted)
                canvas.drawText(
                    FormatUtils.formatCurrency(row.dailyAverage, currencySymbol),
                    MARGIN_H + 425f,
                    ty,
                    paints.bodyRight,
                )
                canvas.drawText(
                    FormatUtils.formatCurrency(row.weeklyAmount, currencySymbol),
                    PAGE_WIDTH - MARGIN_H - 8f,
                    ty,
                    paints.bodyRightBold,
                )
                paints.stroke.color = BORDER_LIGHT
                paints.stroke.strokeWidth = 0.5f
                canvas.drawLine(MARGIN_H, y + 20f, PAGE_WIDTH - MARGIN_H, y + 20f, paints.stroke)
                y += 20f
            }

            ensureSpace(24f)
            drawTableTotalBar(
                canvas = canvas,
                y = y,
                label = "WEEKLY TOTAL (${weeklyRows.size} ${if (weeklyRows.size == 1) "week" else "weeks"})",
                amountText = FormatUtils.formatCurrency(totalSpend, currencySymbol),
                paints = paints,
            )
            y += 32f
        }

        // --- Section 2: Daily Spend Summary ---
        if (dailyRows.isNotEmpty()) {
            ensureSpace(56f)
            canvas.drawText("Daily Spend Summary", MARGIN_H, y, paints.sectionHeading)
            y += 10f

            fun drawDailyHeader(): Float {
                val box = RectF(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + 22f)
                paints.fill.color = MINT_LIGHT
                canvas.drawRoundRect(box, 6f, 6f, paints.fill)
                val ty = y + 14.5f
                canvas.drawText("DATE", MARGIN_H + 8f, ty, paints.tableHeader)
                canvas.drawText("DAY", MARGIN_H + 135f, ty, paints.tableHeader)
                canvas.drawText("ITEMS", MARGIN_H + 295f, ty, paints.tableHeader)
                canvas.drawText("DAILY SPEND", PAGE_WIDTH - MARGIN_H - 8f, ty, paints.tableHeaderRight)
                return y + 24f
            }

            y = drawDailyHeader()
            dailyRows.forEachIndexed { idx, row ->
                if (ensureSpace(22f)) {
                    y = drawDailyHeader()
                }
                if (idx % 2 == 1) {
                    paints.fill.color = CREAM_ROW
                    canvas.drawRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + 20f, paints.fill)
                }
                val ty = y + 13.5f
                canvas.drawText(row.date.formatMonthDayYear(), MARGIN_H + 8f, ty, paints.bodyRegular)
                canvas.drawText(row.date.formatDayOfWeekFull(), MARGIN_H + 135f, ty, paints.bodyMuted)
                canvas.drawText(
                    "${row.count} ${if (row.count == 1) "item" else "items"}",
                    MARGIN_H + 295f,
                    ty,
                    paints.bodyMuted,
                )
                canvas.drawText(
                    FormatUtils.formatCurrency(row.dailySpend, currencySymbol),
                    PAGE_WIDTH - MARGIN_H - 8f,
                    ty,
                    paints.bodyRightBold,
                )
                paints.stroke.color = BORDER_LIGHT
                paints.stroke.strokeWidth = 0.5f
                canvas.drawLine(MARGIN_H, y + 20f, PAGE_WIDTH - MARGIN_H, y + 20f, paints.stroke)
                y += 20f
            }

            ensureSpace(24f)
            drawTableTotalBar(
                canvas = canvas,
                y = y,
                label = "TOTAL DAILY SPEND (${dailyRows.size} ${if (dailyRows.size == 1) "day" else "days"})",
                amountText = FormatUtils.formatCurrency(totalSpend, currencySymbol),
                paints = paints,
            )
            y += 32f
        }

        // --- Section 3: Category Breakdown ---
        if (categoryTotals.isNotEmpty()) {
            ensureSpace(44f)
            canvas.drawText("Category Breakdown", MARGIN_H, y, paints.sectionHeading)
            y += 12f

            val barMaxW = CONTENT_WIDTH - 220f
            categoryTotals.forEach { (category, amount) ->
                ensureSpace(22f)
                val pct = if (totalSpend > 0.0) (amount / totalSpend) else 0.0
                val barY = y + 3f

                paints.fill.color = category.pdfColorInt
                canvas.drawCircle(MARGIN_H + 5f, barY + 5f, 4.5f, paints.fill)
                canvas.drawText(category.displayName, MARGIN_H + 16f, barY + 8.5f, paints.bodyBold)

                val barStartX = MARGIN_H + 118f
                val trackRect = RectF(barStartX, barY + 1f, barStartX + barMaxW, barY + 9f)
                paints.fill.color = CREAM_ROW
                canvas.drawRoundRect(trackRect, 4f, 4f, paints.fill)

                val fillW = (barMaxW * pct.toFloat()).coerceAtLeast(if (amount > 0) 4f else 0f)
                val fillRect = RectF(barStartX, barY + 1f, barStartX + fillW, barY + 9f)
                paints.fill.color = category.pdfColorInt
                canvas.drawRoundRect(fillRect, 4f, 4f, paints.fill)

                val pctStr = String.format(Locale.getDefault(), "%.0f%%", pct * 100)
                val amountStr = "${FormatUtils.formatCurrency(amount, currencySymbol)} ($pctStr)"
                canvas.drawText(amountStr, PAGE_WIDTH - MARGIN_H, barY + 8.5f, paints.bodyRight)

                y += 19f
            }
            y += 14f
        }

        // --- Section 4: Itemized Expenses Table ---
        ensureSpace(54f)
        canvas.drawText("Itemized Expenses", MARGIN_H, y, paints.sectionHeading)
        y += 10f

        fun drawItemizedHeader(): Float {
            val headerBox = RectF(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + 24f)
            paints.fill.color = MINT_LIGHT
            canvas.drawRoundRect(headerBox, 6f, 6f, paints.fill)

            val textY = y + 15.5f
            canvas.drawText("DATE", 44f, textY, paints.tableHeader)
            canvas.drawText("DAY", 100f, textY, paints.tableHeader)
            canvas.drawText("ITEM", 136f, textY, paints.tableHeader)
            canvas.drawText("QTY", 320f, textY, paints.tableHeaderRight)
            canvas.drawText("UNIT", 332f, textY, paints.tableHeader)
            canvas.drawText("CATEGORY", 378f, textY, paints.tableHeader)
            canvas.drawText("PRICE", PAGE_WIDTH - MARGIN_H - 8f, textY, paints.tableHeaderRight)
            return y + 26f
        }

        y = drawItemizedHeader()

        if (sortedExpenses.isEmpty()) {
            canvas.drawText("No expenses recorded for this period.", MARGIN_H + 8f, y + 18f, paints.bodyMuted)
        } else {
            sortedExpenses.forEachIndexed { index, expense ->
                val rowHeight = 21f
                if (ensureSpace(rowHeight)) {
                    y = drawItemizedHeader()
                }

                if (index % 2 == 1) {
                    paints.fill.color = CREAM_ROW
                    canvas.drawRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + rowHeight, paints.fill)
                }

                val textY = y + 14f
                val appDate = AppDate.fromEpochDay(expense.expenseDateEpochDay)
                val dateLabel = appDate.formatShortMonthDay()
                val dayLabel = appDate.formatDayOfWeekShort()
                val itemLabel = ellipsize(expense.itemName, paints.bodyRegular, 144f)
                val qtyLabel = FormatUtils.formatQuantityOnly(expense.quantity) ?: "—"
                val unitLabel = expense.unit?.takeIf { it.isNotBlank() } ?: "—"
                val catLabel = ellipsize(expense.category.displayName, paints.bodyMuted, 92f)
                val priceLabel = FormatUtils.formatCurrency(expense.cost, currencySymbol)

                canvas.drawText(dateLabel, 44f, textY, paints.bodyMuted)
                canvas.drawText(dayLabel, 100f, textY, paints.bodyMuted)
                canvas.drawText(itemLabel, 136f, textY, paints.bodyRegular)
                canvas.drawText(ellipsize(qtyLabel, paints.bodyRight, 34f), 320f, textY, paints.bodyRight)
                canvas.drawText(ellipsize(unitLabel, paints.bodyMuted, 40f), 332f, textY, paints.bodyMuted)
                canvas.drawText(catLabel, 378f, textY, paints.bodyMuted)
                canvas.drawText(priceLabel, PAGE_WIDTH - MARGIN_H - 8f, textY, paints.bodyRightBold)

                paints.stroke.color = BORDER_LIGHT
                paints.stroke.strokeWidth = 0.5f
                canvas.drawLine(MARGIN_H, y + rowHeight, PAGE_WIDTH - MARGIN_H, y + rowHeight, paints.stroke)

                y += rowHeight
            }

            // Grand Total Banner Row
            ensureSpace(32f)
            y += 4f
            drawTableTotalBar(
                canvas = canvas,
                y = y,
                label = "GRAND TOTAL (${sortedExpenses.size} ${if (sortedExpenses.size == 1) "item" else "items"})",
                amountText = FormatUtils.formatCurrency(totalSpend, currencySymbol),
                paints = paints,
            )
        }

        drawFooter(canvas, pageNumber, paints)
        document.finishPage(page)

        val safePrefix = filePrefix.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(reportsDirectory(context), "${safePrefix}_$stamp.pdf")
        FileOutputStream(outFile).use { fos ->
            document.writeTo(fos)
        }
        document.close()
        outFile
    }

    private fun buildWeeklySummary(sortedExpenses: List<ExpenseEntity>): List<WeeklySummaryRow> {
        if (sortedExpenses.isEmpty()) return emptyList()
        return sortedExpenses
            .groupBy { AppDate.fromEpochDay(it.expenseDateEpochDay).weekStartMonday() }
            .entries
            .sortedBy { it.key }
            .mapIndexed { idx, (weekStart, items) ->
                val sum = items.sumOf { it.cost }
                val activeDays = items.map { it.expenseDateEpochDay }.distinct().size.coerceAtLeast(1)
                WeeklySummaryRow(
                    weekIndex = idx + 1,
                    weekStart = weekStart,
                    weekEnd = weekStart.weekEndSunday(),
                    count = items.size,
                    weeklyAmount = sum,
                    dailyAverage = sum / activeDays,
                )
            }
    }

    private fun buildDailySummary(sortedExpenses: List<ExpenseEntity>): List<DailySummaryRow> {
        if (sortedExpenses.isEmpty()) return emptyList()
        return sortedExpenses
            .groupBy { it.expenseDateEpochDay }
            .entries
            .sortedBy { it.key }
            .map { (epochDay, items) ->
                DailySummaryRow(
                    date = AppDate.fromEpochDay(epochDay),
                    count = items.size,
                    dailySpend = items.sumOf { it.cost },
                )
            }
    }

    private fun drawTableTotalBar(
        canvas: Canvas,
        y: Float,
        label: String,
        amountText: String,
        paints: PdfPaints,
    ) {
        val barRect = RectF(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + 24f)
        paints.fill.color = TOTAL_BAR_BG
        canvas.drawRoundRect(barRect, 6f, 6f, paints.fill)
        paints.stroke.color = EMERALD_DARK
        paints.stroke.strokeWidth = 1f
        canvas.drawLine(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y, paints.stroke)

        val textY = y + 16f
        canvas.drawText(label, MARGIN_H + 8f, textY, paints.totalLabel)
        canvas.drawText(amountText, PAGE_WIDTH - MARGIN_H - 8f, textY, paints.totalValue)
    }

    private fun drawFooter(canvas: Canvas, pageNumber: Int, paints: PdfPaints) {
        val footerY = PAGE_HEIGHT - 20f
        paints.stroke.color = BORDER_LIGHT
        paints.stroke.strokeWidth = 0.75f
        canvas.drawLine(MARGIN_H, footerY - 12f, PAGE_WIDTH - MARGIN_H, footerY - 12f, paints.stroke)
        canvas.drawText("SpeakSpend • 100% On-Device Offline Expense Ledger", MARGIN_H, footerY, paints.footer)
        canvas.drawText("Page $pageNumber", PAGE_WIDTH - MARGIN_H, footerY, paints.footerRight)
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }

    private class PdfPaints {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

        val titleWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitleMint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFB7F3DC.toInt()
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rightWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rightMint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFD9F7EB.toInt()
            textAlign = Paint.Align.RIGHT
        }
        val kpiLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_MUTED
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val kpiValue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_PRIMARY
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val sectionHeading = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = EMERALD_DARK
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val tableHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = EMERALD_DARK
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val tableHeaderRight = Paint(tableHeader).apply {
            textAlign = Paint.Align.RIGHT
        }
        val bodyRegular = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_PRIMARY
            textSize = 9.5f
        }
        val bodyBold = Paint(bodyRegular).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_MUTED
            textSize = 9f
        }
        val bodyRight = Paint(bodyRegular).apply {
            textAlign = Paint.Align.RIGHT
        }
        val bodyRightBold = Paint(bodyBold).apply {
            textAlign = Paint.Align.RIGHT
        }
        val totalLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = EMERALD_DARK
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val totalValue = Paint(totalLabel).apply {
            color = TERRACOTTA
            textAlign = Paint.Align.RIGHT
            textSize = 11.5f
        }
        val footer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_MUTED
            textSize = 8.5f
        }
        val footerRight = Paint(footer).apply {
            textAlign = Paint.Align.RIGHT
        }
    }
}
