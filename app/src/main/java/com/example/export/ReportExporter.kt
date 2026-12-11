package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.Shift
import com.example.util.ShiftTimeUtils
import com.example.util.YearMonthKey
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.Locale

object ReportExporter {

    fun buildCsvContent(
        workerName: String,
        periodTitle: String,
        currencySymbol: String,
        currencyCode: String,
        shifts: List<Shift>
    ): String {
        val sb = StringBuilder()
        // UTF-8 BOM so Excel / Google Sheets preserves € and Portuguese accents
        sb.append('\uFEFF')

        val sorted = shifts.sortedBy { it.startMillis }
        val totalPaidMin = sorted.sumOf { it.paidMinutes }
        val totalBreakMin = sorted.sumOf { it.breakMinutes }
        val totalBase = sorted.sumOf { it.basePay }
        val totalTips = sorted.sumOf { it.tips }
        val grandTotal = totalBase + totalTips
        val periodCapitalized = periodTitle.replaceFirstChar { it.uppercase() }

        // --- SEÇÃO 1: CABEÇALHO DO RELATÓRIO (Idêntico ao topo do PDF) ---
        sb.appendLine("ShiftLog • Relatório Mensal de Horas")
        sb.appendLine("Trabalhador;${csvEscape(workerName.ifBlank { "Não informado" })}")
        sb.appendLine("Período;$periodCapitalized")
        sb.appendLine("Moeda;$currencyCode ($currencySymbol)")
        sb.appendLine()

        // --- SEÇÃO 2: RESUMO DO PERÍODO (Idêntico ao quadro de Resumo do PDF) ---
        sb.appendLine("RESUMO DO PERÍODO")
        sb.appendLine("Indicador;Valor")
        sb.appendLine("Turnos Trabalhados;${sorted.size} turnos")
        sb.appendLine("Horas Pagas;${ShiftTimeUtils.formatDurationMinutes(totalPaidMin)}")
        sb.appendLine("Pausas para Lanche;${ShiftTimeUtils.formatDurationMinutes(totalBreakMin)}")
        sb.appendLine("Salário Base;${ShiftTimeUtils.formatCurrency(totalBase, currencySymbol)}")
        sb.appendLine("Tips (Gorjetas);${ShiftTimeUtils.formatCurrency(totalTips, currencySymbol)}")
        sb.appendLine("TOTAL RECEBIDO;${ShiftTimeUtils.formatCurrency(grandTotal, currencySymbol)}")
        sb.appendLine()

        // --- SEÇÃO 3: POR LOCAL DE TRABALHO (Idêntico à seção do PDF) ---
        val byJob = sorted.groupBy { it.jobName }
        if (byJob.isNotEmpty()) {
            sb.appendLine("POR LOCAL DE TRABALHO")
            sb.appendLine("Local;Turnos;Horas Pagas;Salário Base;Tips;Total")
            byJob.forEach { (jobName, jobShifts) ->
                val jMin = jobShifts.sumOf { it.paidMinutes }
                val jBase = jobShifts.sumOf { it.basePay }
                val jTips = jobShifts.sumOf { it.tips }
                val jTotal = jBase + jTips
                sb.appendLine(
                    listOf(
                        csvEscape(jobName),
                        "${jobShifts.size} turnos",
                        ShiftTimeUtils.formatDurationMinutes(jMin),
                        ShiftTimeUtils.formatCurrency(jBase, currencySymbol),
                        ShiftTimeUtils.formatCurrency(jTips, currencySymbol),
                        ShiftTimeUtils.formatCurrency(jTotal, currencySymbol)
                    ).joinToString(";")
                )
            }
            sb.appendLine()
        }

        // --- SEÇÃO 4: DETALHAMENTO DE TURNOS (Exatamente as colunas do PDF) ---
        sb.appendLine("DETALHAMENTO DE TURNOS")
        sb.appendLine("Data;Local;Horário;Pausa;Horas Pagas;Salário Base;Tips;Total;Observações")

        sorted.forEach { shift ->
            val formattedDate = ShiftTimeUtils.formatDateWithWeekday(shift.dateIso)
            val timeRange = "${shift.startTime} – ${shift.endTime}"
            val breakStr = "${shift.breakMinutes}m"
            val paidHoursStr = ShiftTimeUtils.formatDurationMinutes(shift.paidMinutes)
            val baseStr = ShiftTimeUtils.formatCurrency(shift.basePay, currencySymbol)
            val tipsStr = ShiftTimeUtils.formatCurrency(shift.tips, currencySymbol)
            val totalStr = ShiftTimeUtils.formatCurrency(shift.totalPay, currencySymbol)
            val notesStr = if (shift.notes.isNotBlank()) csvEscape(shift.notes) else "-"

            sb.appendLine(
                listOf(
                    formattedDate,
                    csvEscape(shift.jobName),
                    timeRange,
                    breakStr,
                    paidHoursStr,
                    baseStr,
                    tipsStr,
                    totalStr,
                    notesStr
                ).joinToString(";")
            )
        }

        // --- LINHA DE TOTAL GERAL ALINHADA RIGOROSAMENTE COM AS COLUNAS ---
        sb.appendLine(
            listOf(
                "TOTAL GERAL",
                "${sorted.size} turnos",
                "-",
                ShiftTimeUtils.formatDurationMinutes(totalBreakMin),
                ShiftTimeUtils.formatDurationMinutes(totalPaidMin),
                ShiftTimeUtils.formatCurrency(totalBase, currencySymbol),
                ShiftTimeUtils.formatCurrency(totalTips, currencySymbol),
                ShiftTimeUtils.formatCurrency(grandTotal, currencySymbol),
                "-"
            ).joinToString(";")
        )

        return sb.toString()
    }

    fun writePdfReport(
        outputStream: OutputStream,
        workerName: String,
        monthKey: YearMonthKey,
        currencySymbol: String,
        currencyCode: String,
        shifts: List<Shift>
    ) = writePdfReport(outputStream, workerName, monthKey.displayTitle(), currencySymbol, currencyCode, shifts)

    fun writePdfReport(
        outputStream: OutputStream,
        workerName: String,
        periodTitle: String,
        currencySymbol: String,
        currencyCode: String,
        shifts: List<Shift>
    ) {
        val document = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f
        val sorted = shifts.sortedBy { it.startMillis }

        val titlePaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#475569")
            textSize = 11f
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#1E3A8A")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.5f
            isAntiAlias = true
        }
        val boldBodyPaint = Paint(bodyPaint).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boxFillPaint = Paint().apply {
            color = Color.parseColor("#F1F5F9")
            style = Paint.Style.FILL
        }
        val headerFillPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            style = Paint.Style.FILL
        }
        val headerTextPaint = Paint().apply {
            color = Color.WHITE
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.8f
        }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = 44f

        // Header
        canvas.drawText("ShiftLog • Relatório Mensal de Horas", margin, y, titlePaint)
        y += 18f
        val periodLabel = periodTitle.replaceFirstChar { it.uppercase() }
        canvas.drawText(
            "Trabalhador: ${workerName.ifBlank { "Não informado" }}   |   Período: $periodLabel   |   Moeda: $currencyCode ($currencySymbol)",
            margin,
            y,
            subtitlePaint
        )
        y += 18f

        // Summary KPI Box
        val totalPaidMin = sorted.sumOf { it.paidMinutes }
        val totalBreakMin = sorted.sumOf { it.breakMinutes }
        val totalBase = sorted.sumOf { it.basePay }
        val totalTips = sorted.sumOf { it.tips }
        val grandTotal = totalBase + totalTips

        canvas.drawRoundRect(margin, y, pageWidth - margin, y + 66f, 8f, 8f, boxFillPaint)
        canvas.drawText("RESUMO DO PERÍODO", margin + 12f, y + 18f, sectionPaint)
        canvas.drawText(
            "Turnos: ${sorted.size}    |    Horas pagas: ${ShiftTimeUtils.formatDurationMinutes(totalPaidMin)}    |    Pausas: ${ShiftTimeUtils.formatDurationMinutes(totalBreakMin)}",
            margin + 12f,
            y + 36f,
            bodyPaint
        )
        canvas.drawText(
            "Base: ${ShiftTimeUtils.formatCurrency(totalBase, currencySymbol)}    |    Tips: ${ShiftTimeUtils.formatCurrency(totalTips, currencySymbol)}    |    TOTAL RECEBIDO: ${ShiftTimeUtils.formatCurrency(grandTotal, currencySymbol)}",
            margin + 12f,
            y + 53f,
            boldBodyPaint
        )
        y += 84f

        // Breakdown by Job
        val byJob = sorted.groupBy { it.jobName }
        if (byJob.isNotEmpty()) {
            canvas.drawText("POR LOCAL DE TRABALHO", margin, y, sectionPaint)
            y += 14f
            byJob.forEach { (jobName, jobShifts) ->
                val jMin = jobShifts.sumOf { it.paidMinutes }
                val jBase = jobShifts.sumOf { it.basePay }
                val jTips = jobShifts.sumOf { it.tips }
                canvas.drawText(
                    "• $jobName: ${jobShifts.size} turnos | ${ShiftTimeUtils.formatDurationMinutes(jMin)} | Base ${ShiftTimeUtils.formatCurrency(jBase, currencySymbol)} | Tips ${ShiftTimeUtils.formatCurrency(jTips, currencySymbol)} | Total ${ShiftTimeUtils.formatCurrency(jBase + jTips, currencySymbol)}",
                    margin + 6f,
                    y,
                    bodyPaint
                )
                y += 14f
            }
            y += 8f
        }

        fun drawTableHeader(currentY: Float): Float {
            canvas.drawRect(margin, currentY, pageWidth - margin, currentY + 20f, headerFillPaint)
            val ty = currentY + 13f
            canvas.drawText("Data", margin + 6f, ty, headerTextPaint)
            canvas.drawText("Local", margin + 74f, ty, headerTextPaint)
            canvas.drawText("Horário", margin + 178f, ty, headerTextPaint)
            canvas.drawText("Pausa", margin + 258f, ty, headerTextPaint)
            canvas.drawText("Pagas", margin + 308f, ty, headerTextPaint)
            canvas.drawText("Base", margin + 368f, ty, headerTextPaint)
            canvas.drawText("Tips", margin + 432f, ty, headerTextPaint)
            canvas.drawText("Total", margin + 488f, ty, headerTextPaint)
            return currentY + 26f
        }

        canvas.drawText("DETALHAMENTO DE TURNOS", margin, y, sectionPaint)
        y += 8f
        y = drawTableHeader(y)

        sorted.forEach { shift ->
            if (y > pageHeight - 56f) {
                document.finishPage(page)
                pageNumber++
                page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = 44f
                y = drawTableHeader(y)
            }
            val dayAbbr = ShiftTimeUtils.shortWeekdayForIso(shift.dateIso)
            canvas.drawText("${shift.dateIso.substring(5)} $dayAbbr", margin + 6f, y, bodyPaint)
            canvas.drawText(shift.jobName.take(18), margin + 74f, y, bodyPaint)
            canvas.drawText("${shift.startTime}-${shift.endTime}", margin + 178f, y, bodyPaint)
            canvas.drawText("${shift.breakMinutes}m", margin + 258f, y, bodyPaint)
            canvas.drawText(ShiftTimeUtils.formatDurationMinutes(shift.paidMinutes), margin + 308f, y, bodyPaint)
            canvas.drawText(ShiftTimeUtils.formatCurrency(shift.basePay, currencySymbol), margin + 368f, y, bodyPaint)
            canvas.drawText(ShiftTimeUtils.formatCurrency(shift.tips, currencySymbol), margin + 432f, y, bodyPaint)
            canvas.drawText(ShiftTimeUtils.formatCurrency(shift.totalPay, currencySymbol), margin + 488f, y, boldBodyPaint)
            canvas.drawLine(margin, y + 5f, pageWidth - margin, y + 5f, linePaint)
            y += 18f
        }

        document.finishPage(page)
        document.writeTo(outputStream)
        document.close()
    }

    fun createSharePdfIntent(
        context: Context,
        workerName: String,
        monthKey: YearMonthKey,
        currencySymbol: String,
        currencyCode: String,
        shifts: List<Shift>
    ): Intent = createSharePdfIntent(
        context = context,
        workerName = workerName,
        periodTitle = monthKey.displayTitle(),
        fileSlug = monthKey.toIsoPrefix(),
        currencySymbol = currencySymbol,
        currencyCode = currencyCode,
        shifts = shifts
    )

    fun createSharePdfIntent(
        context: Context,
        workerName: String,
        periodTitle: String,
        fileSlug: String,
        currencySymbol: String,
        currencyCode: String,
        shifts: List<Shift>
    ): Intent {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "ShiftLog_${fileSlug}.pdf")
        FileOutputStream(file).use { out ->
            writePdfReport(out, workerName, periodTitle, currencySymbol, currencyCode, shifts)
        }
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "ShiftLog Relatório $periodTitle")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun createShareCsvIntent(
        context: Context,
        workerName: String,
        monthKey: YearMonthKey,
        currencySymbol: String,
        currencyCode: String,
        shifts: List<Shift>
    ): Intent = createShareCsvIntent(
        context = context,
        workerName = workerName,
        periodTitle = monthKey.displayTitle(),
        fileSlug = monthKey.toIsoPrefix(),
        currencySymbol = currencySymbol,
        currencyCode = currencyCode,
        shifts = shifts
    )

    fun createShareCsvIntent(
        context: Context,
        workerName: String,
        periodTitle: String,
        fileSlug: String,
        currencySymbol: String,
        currencyCode: String,
        shifts: List<Shift>
    ): Intent {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "ShiftLog_${fileSlug}.csv")
        val csv = buildCsvContent(workerName, periodTitle, currencySymbol, currencyCode, shifts)
        file.writeText(csv, Charsets.UTF_8)
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "ShiftLog Planilha $periodTitle")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun csvEscape(value: String): String {
        val clean = value.replace("\n", " ").replace("\r", " ").trim()
        return if (clean.contains(";") || clean.contains(",") || clean.contains("\"")) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }
}
