package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.domain.BranchSettings
import com.example.domain.ClosedShift
import com.example.domain.CustomerWithTransactions
import com.example.domain.Expense
import com.example.domain.FuelFormatters
import com.example.domain.OpenShift
import com.example.domain.PumpMachine
import com.example.domain.TransactionKind
import com.example.domain.machineNameFromId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class DailyReportSummary(
    val date: String,
    val totalSales: Double,
    val creditSales: Double,
    val cashSales: Double,
    val customerPayments: Double,
    val expensesTotal: Double,
    val workerWagesTotal: Double,
    val deductWorkerWages: Boolean,
    val netCashInBox: Double,
    val totalCustomerDebt: Double,
    val petrolLiters: Double,
    val petrolAmount: Double,
    val dieselLiters: Double,
    val dieselAmount: Double,
    val closedShifts: List<ClosedShift>,
    val openShiftsOnDate: List<OpenShift>,
    val customerActivities: List<Pair<String, com.example.domain.CustomerTransaction>>,
    val expensesOnDate: List<Expense>,
    val signature: String
)

object PdfReportExporter {
    private const val PAGE_WIDTH = 595 // A4 width in points (72 dpi)
    private const val PAGE_HEIGHT = 842 // A4 height in points
    private const val MARGIN = 28f
    private const val CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN

    private const val TEAL = 0xFF0F4C5C.toInt()
    private const val DARK_TEXT = 0xFF13232B.toInt()
    private const val MUTED_TEXT = 0xFF5D6B73.toInt()
    private const val BORDER_COLOR = 0xFFC9D1D5.toInt()
    private const val RED_TEXT = 0xFFB42318.toInt()
    private const val LIGHT_BG = 0xFFF4F7F8.toInt()

    suspend fun exportDailyReportPdf(
        context: Context,
        branch: BranchSettings,
        machines: List<PumpMachine>,
        report: DailyReportSummary,
        allShiftsById: Map<Long, String>
    ): File = withContext(Dispatchers.IO) {
        val baseTypeface = try {
            ResourcesCompat.getFont(context, R.font.tajawal) ?: Typeface.DEFAULT
        } catch (_: Exception) {
            Typeface.DEFAULT
        }
        val boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)

        val pdf = PdfDocument()
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
        var canvas = page.canvas
        var y = MARGIN

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEAL
            textSize = 18f
            typeface = boldTypeface
            textAlign = Paint.Align.RIGHT
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = DARK_TEXT
            textSize = 12f
            typeface = boldTypeface
            textAlign = Paint.Align.RIGHT
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = DARK_TEXT
            textSize = 9.5f
            typeface = baseTypeface
            textAlign = Paint.Align.RIGHT
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = DARK_TEXT
            textSize = 9.5f
            typeface = boldTypeface
            textAlign = Paint.Align.RIGHT
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MUTED_TEXT
            textSize = 8.5f
            typeface = baseTypeface
            textAlign = Paint.Align.RIGHT
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BORDER_COLOR
            strokeWidth = 0.8f
            style = Paint.Style.STROKE
        }
        val headerLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEAL
            strokeWidth = 2.2f
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = LIGHT_BG
            style = Paint.Style.FILL
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > PAGE_HEIGHT - 36f) {
                drawFooter(canvas, report.date, pageNum, report.signature, mutedPaint)
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
                canvas = page.canvas
                y = MARGIN
            }
        }

        // Header with Station Name, Date, Signature, and QR Code
        val rightEdge = PAGE_WIDTH - MARGIN
        val qrSize = 68f
        val qrBitmap = QrSignatureUtils.generateQrBitmap(
            QrSignatureUtils.buildVerificationLink(report.date, report.signature),
            200
        )
        if (qrBitmap != null) {
            val dst = RectF(MARGIN, y, MARGIN + qrSize, y + qrSize)
            canvas.drawBitmap(qrBitmap, null, dst, null)
        }

        val stationName = branch.stationTitle.ifBlank { branch.name.ifBlank { "محطة الوقود" } }
        canvas.drawText(stationName, rightEdge, y + 18f, titlePaint)
        canvas.drawText("التقرير اليومي للمبيعات والعمليات", rightEdge, y + 36f, subtitlePaint)
        canvas.drawText("${FuelFormatters.formatArabicDate(report.date)} (${report.date})", rightEdge, y + 51f, bodyPaint)
        canvas.drawText("رمز التوقيع الرقمي: ${report.signature}", rightEdge, y + 64f, mutedPaint)

        y += qrSize + 8f
        canvas.drawLine(MARGIN, y, rightEdge, y, headerLinePaint)
        y += 14f

        // KPI Grid (2 rows of 3 or 4 cards)
        val kpis = buildList {
            add("إجمالي المبيعات" to FuelFormatters.formatNum(report.totalSales))
            add("منها آجل" to FuelFormatters.formatNum(report.creditSales))
            add("مبيعات نقدية" to FuelFormatters.formatNum(report.cashSales))
            add("سداد العملاء" to FuelFormatters.formatNum(report.customerPayments))
            add("المصروفات" to FuelFormatters.formatNum(report.expensesTotal))
            if (report.workerWagesTotal > 0.0) {
                add("أجور العمال" to FuelFormatters.formatNum(report.workerWagesTotal))
            }
            add("صافي النقد" to FuelFormatters.formatNum(report.netCashInBox))
            add("المستحق على العملاء" to FuelFormatters.formatNum(report.totalCustomerDebt))
        }
        val cols = 4
        val gap = 6f
        val cardW = (CONTENT_WIDTH - gap * (cols - 1)) / cols
        val cardH = 38f
        kpis.chunked(cols).forEach { rowItems ->
            ensureSpace(cardH + 6f)
            rowItems.forEachIndexed { idx, (label, value) ->
                // Right-to-left order
                val rightX = rightEdge - idx * (cardW + gap)
                val leftX = rightX - cardW
                val rect = RectF(leftX, y, rightX, y + cardH)
                canvas.drawRoundRect(rect, 4f, 4f, fillPaint)
                canvas.drawRoundRect(rect, 4f, 4f, linePaint)
                canvas.drawText(label, rightX - 6f, y + 14f, mutedPaint)
                canvas.drawText(value, rightX - 6f, y + 30f, bodyBoldPaint)
            }
            y += cardH + 6f
        }
        y += 6f

        // Helper to draw section header + RTL table
        fun drawSectionTitle(title: String) {
            ensureSpace(26f)
            canvas.drawText(title, rightEdge, y + 12f, subtitlePaint)
            y += 18f
        }

        fun drawRtlTable(headers: List<Pair<String, Float>>, rows: List<List<String>>, boldLastRow: Boolean = false) {
            val rowH = 19f
            ensureSpace(rowH * 2)
            // Draw header background
            canvas.drawRect(MARGIN, y, rightEdge, y + rowH, fillPaint)
            canvas.drawLine(MARGIN, y + rowH, rightEdge, y + rowH, linePaint)
            var curRight = rightEdge
            headers.forEach { (hTitle, weight) ->
                val colW = CONTENT_WIDTH * weight
                canvas.drawText(hTitle, curRight - 4f, y + 13f, mutedPaint)
                curRight -= colW
            }
            y += rowH

            rows.forEachIndexed { rIdx, rowCells ->
                ensureSpace(rowH)
                val isTotal = boldLastRow && rIdx == rows.lastIndex
                val p = if (isTotal) bodyBoldPaint else bodyPaint
                if (isTotal) {
                    canvas.drawRect(MARGIN, y, rightEdge, y + rowH, fillPaint)
                }
                var rx = rightEdge
                headers.forEachIndexed { cIdx, (_, weight) ->
                    val colW = CONTENT_WIDTH * weight
                    val cellText = rowCells.getOrElse(cIdx) { "" }
                    canvas.drawText(cellText, rx - 4f, y + 13f, p)
                    rx -= colW
                }
                canvas.drawLine(MARGIN, y + rowH, rightEdge, y + rowH, linePaint)
                y += rowH
            }
            y += 10f
        }

        // 1. Fuel Totals Table
        drawSectionTitle("إجمالي المواد")
        drawRtlTable(
            headers = listOf("المادة" to 0.34f, "اللترات" to 0.33f, "المبلغ" to 0.33f),
            rows = listOf(
                listOf("بترول", FuelFormatters.formatNum(report.petrolLiters), FuelFormatters.formatNum(report.petrolAmount)),
                listOf("ديزل", FuelFormatters.formatNum(report.dieselLiters), FuelFormatters.formatNum(report.dieselAmount)),
                listOf(
                    "الإجمالي",
                    FuelFormatters.formatNum(report.petrolLiters + report.dieselLiters),
                    FuelFormatters.formatNum(report.petrolAmount + report.dieselAmount)
                )
            ),
            boldLastRow = true
        )

        // 2. Closed Shifts Table
        drawSectionTitle("الورديات المقفلة")
        if (report.closedShifts.isEmpty()) {
            ensureSpace(18f)
            canvas.drawText("لا توجد ورديات مقفلة في هذا اليوم", rightEdge, y + 10f, mutedPaint)
            y += 18f
        } else {
            val allTx = report.customerActivities.map { it.second }
            var ta = 0.0
            var tc = 0.0
            var tp = 0.0
            val shiftRows = report.closedShifts.map { sh ->
                val cr = allTx.filter { it.shiftId == sh.id && it.kind == TransactionKind.WITHDRAWAL }.sumOf { it.amount }
                val py = allTx.filter { it.shiftId == sh.id && it.kind == TransactionKind.PAYMENT }.sumOf { it.amount }
                ta += sh.totalAmount
                tc += cr
                tp += py
                listOf(
                    sh.workerName.ifBlank { "—" },
                    FuelFormatters.formatNum(sh.totalAmount),
                    FuelFormatters.formatNum(cr),
                    FuelFormatters.formatNum(py),
                    FuelFormatters.formatNum(sh.totalAmount - cr + py)
                )
            } + listOf(
                listOf(
                    "الإجمالي",
                    FuelFormatters.formatNum(ta),
                    FuelFormatters.formatNum(tc),
                    FuelFormatters.formatNum(tp),
                    FuelFormatters.formatNum(ta - tc + tp)
                )
            )
            drawRtlTable(
                headers = listOf("العامل" to 0.28f, "المبيعات" to 0.18f, "آجل" to 0.16f, "سداد" to 0.16f, "المطلوب منه" to 0.22f),
                rows = shiftRows,
                boldLastRow = true
            )
        }

        // 3. Nozzle Summary Table
        drawSectionTitle("ملخص الخراطيم")
        val nozzleRows = machines.map { m ->
            var l0 = 0.0; var a0 = 0.0
            var l1 = 0.0; var a1 = 0.0
            report.closedShifts.forEach { sh ->
                sh.nozzles[m.id + "0"]?.let { l0 += it.liters; a0 += it.amount }
                sh.nozzles[m.id + "1"]?.let { l1 += it.liters; a1 += it.amount }
            }
            listOf(
                m.shortName,
                "${FuelFormatters.formatNum(l0)} ل (${FuelFormatters.formatNum(a0)})",
                "${FuelFormatters.formatNum(l1)} ل (${FuelFormatters.formatNum(a1)})",
                "${FuelFormatters.formatNum(l0 + l1)} ل (${FuelFormatters.formatNum(a0 + a1)})"
            )
        }
        drawRtlTable(
            headers = listOf("الماكينة" to 0.22f, "خرطوم 1" to 0.26f, "خرطوم 2" to 0.26f, "الإجمالي" to 0.26f),
            rows = nozzleRows
        )

        // 4. Customer Activity Table
        drawSectionTitle("حركة العملاء")
        if (report.customerActivities.isEmpty()) {
            ensureSpace(18f)
            canvas.drawText("لا توجد حركات آجل في هذا اليوم", rightEdge, y + 10f, mutedPaint)
            y += 18f
        } else {
            var wTotal = 0.0
            var pTotal = 0.0
            val custRows = report.customerActivities.map { (custName, t) ->
                if (t.kind == TransactionKind.WITHDRAWAL) wTotal += t.amount else pTotal += t.amount
                val worker = t.shiftId?.let { allShiftsById[it] } ?: "—"
                val desc = if (t.kind == TransactionKind.WITHDRAWAL) {
                    val fLabel = t.fuelType?.labelAr ?: ""
                    val lText = if (t.liters > 0) " ${FuelFormatters.formatNum(t.liters)} ل" else ""
                    val mText = if (t.machineId.isNotBlank()) " (${machineNameFromId(t.machineId).removePrefix("ماكينة ")})" else ""
                    "سحب $fLabel$lText$mText — $worker"
                } else {
                    "سداد — $worker"
                }
                val amtStr = (if (t.kind == TransactionKind.PAYMENT) "+" else "") + FuelFormatters.formatNum(t.amount)
                listOf(custName, desc, amtStr)
            } + listOf(
                listOf("", "إجمالي السحب الآجل", FuelFormatters.formatNum(wTotal)),
                listOf("", "إجمالي السداد", FuelFormatters.formatNum(pTotal))
            )
            drawRtlTable(
                headers = listOf("العميل" to 0.28f, "البيان" to 0.50f, "المبلغ" to 0.22f),
                rows = custRows
            )
        }

        // 5. Expenses Table
        drawSectionTitle("جدول المصروفات")
        if (report.expensesOnDate.isEmpty()) {
            ensureSpace(18f)
            canvas.drawText("لا توجد مصروفات في هذا اليوم", rightEdge, y + 10f, mutedPaint)
            y += 18f
        } else {
            val expRows = report.expensesOnDate.mapIndexed { idx, ex ->
                listOf("${idx + 1}", ex.description, FuelFormatters.formatNum(ex.amount))
            } + listOf(
                listOf("", "الإجمالي", FuelFormatters.formatNum(report.expensesTotal))
            )
            drawRtlTable(
                headers = listOf("#" to 0.12f, "البيان" to 0.62f, "المبلغ" to 0.26f),
                rows = expRows,
                boldLastRow = true
            )
        }

        // Signatures block
        ensureSpace(64f)
        y += 24f
        val sigWidth = (CONTENT_WIDTH - 48f) / 2f
        val sigLeft1 = MARGIN
        val sigRight1 = sigLeft1 + sigWidth
        val sigLeft2 = sigRight1 + 48f
        val sigRight2 = rightEdge
        canvas.drawLine(sigLeft1, y, sigRight1, y, linePaint)
        canvas.drawLine(sigLeft2, y, sigRight2, y, linePaint)
        val centerPaint = Paint(bodyPaint).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText("اعتماد مدير المحطة", (sigLeft1 + sigRight1) / 2f, y + 15f, centerPaint)
        canvas.drawText("إعداد التقرير (المحاسب)", (sigLeft2 + sigRight2) / 2f, y + 15f, centerPaint)

        drawFooter(canvas, report.date, pageNum, report.signature, mutedPaint)
        pdf.finishPage(page)

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(exportDir, "daily-report-${report.date}.pdf")
        FileOutputStream(outFile).use { fos ->
            pdf.writeTo(fos)
        }
        pdf.close()
        outFile
    }

    private fun drawFooter(canvas: Canvas, date: String, pageNum: Int, signature: String, paint: Paint) {
        val footerPaint = Paint(paint).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText(
            "Daily report $date  |  Page $pageNum  |  Sig $signature",
            PAGE_WIDTH / 2f,
            PAGE_HEIGHT - 16f,
            footerPaint
        )
    }
}
