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
        sb.appendLine("Relatório Mensal de Horas - ShiftLog")
        sb.appendLine("Trabalhador,${csvEscape(workerName.ifBlank { "Não definido" })}")
        sb.appendLine("Período,${csvEscape(periodTitle)}")
        sb.appendLine("Moeda,${csvEscape("$currencyCode ($currencySymbol)")}")
        sb.appendLine()
        sb.appendLine("Data,Dia,Local,Início,Fim,Pausa (min),Pausa Não Paga,Horas Pagas,Valor/Hora ($currencySymbol),Salário Base ($currencySymbol),Tips ($currencySymbol),Total ($currencySymbol),Origem,Notas")

        val sorted = shifts.sortedBy { it.startMillis }
        sorted.forEach { shift ->
            sb.appendLine(
                listOf(
                    shift.dateIso,
                    ShiftTimeUtils.shortWeekdayForIso(shift.dateIso),
                    csvEscape(shift.jobName),
                    shift.startTime,
                    shift.endTime,
                    shift.breakMinutes.toString(),
                    if (shift.unpaidBreak) "Sim" else "Não",
                    String.format(Locale.US, "%.2f", shift.paidHours),
                    String.format(Locale.US, "%.2f", shift.hourlyRate),
                    String.format(Locale.US, "%.2f", shift.basePay),
                    String.format(Locale.US, "%.2f", shift.tips),
                    String.format(Locale.US, "%.2f", shift.totalPay),
                    shift.source,
                    csvEscape(shift.notes)
                ).joinToString(",")
            )
        }

        val totalMinutes = sorted.sumOf { it.paidMinutes }
        val totalBreakMin = sorted.sumOf { it.breakMinutes }
        val totalBase = sorted.sumOf { it.basePay }
        val totalTips = sorted.sumOf { it.tips }
        val grandTotal = totalBase + totalTips

        sb.appendLine()
        sb.appendLine(
            "TOTAL,,,,,$totalBreakMin,,${String.format(Locale.US, "%.2f", totalMinutes / 60.0)},,${String.format(Locale.US, "%.2f", totalBase)},${String.format(Locale.US, "%.2f", totalTips)},${String.format(Locale.US, "%.2f", grandTotal)},,"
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
        val periodLabel = monthKey.displayTitle().replaceFirstChar { it.uppercase() }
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
    ): Intent {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "ShiftLog_${monthKey.toIsoPrefix()}.pdf")
        FileOutputStream(file).use { out ->
            writePdfReport(out, workerName, monthKey, currencySymbol, currencyCode, shifts)
        }
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "ShiftLog Relatório ${monthKey.displayTitle()}")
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
    ): Intent {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "ShiftLog_${monthKey.toIsoPrefix()}.csv")
        val csv = buildCsvContent(workerName, monthKey.displayTitle(), currencySymbol, currencyCode, shifts)
        file.writeText(csv, Charsets.UTF_8)
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "ShiftLog Planilha ${monthKey.displayTitle()}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun csvEscape(value: String): String {
        val clean = value.replace("\n", " ").replace("\r", " ")
        return if (clean.contains(",") || clean.contains("\"")) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }
}
