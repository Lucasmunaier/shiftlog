package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Shift
import com.example.export.ReportExporter
import com.example.ui.theme.BreakAmber
import com.example.ui.theme.ElectricAzure
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.ShiftTimeUtils
import com.example.util.YearMonthKey

@Composable
fun ReportScreen(
    workerName: String,
    selectedMonth: YearMonthKey,
    shiftsForMonth: List<Shift>,
    currencyCode: String,
    currencySymbol: String,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onExportFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val sortedShifts = remember(shiftsForMonth) { shiftsForMonth.sortedBy { it.startMillis } }
    val totalPaidMin = sortedShifts.sumOf { it.paidMinutes }
    val totalBreakMin = sortedShifts.sumOf { it.breakMinutes }
    val totalBasePay = sortedShifts.sumOf { it.basePay }
    val totalTips = sortedShifts.sumOf { it.tips }
    val grandTotal = totalBasePay + totalTips
    val effectiveHourly = if (totalPaidMin > 0) grandTotal / (totalPaidMin / 60.0) else 0.0

    val byWeek = remember(sortedShifts) {
        sortedShifts.groupBy { ShiftTimeUtils.weekOfMonthForIso(it.dateIso) }.toSortedMap()
    }
    val byDay = remember(sortedShifts) {
        sortedShifts.groupBy { it.dateIso }.toSortedMap()
    }
    val byJob = remember(sortedShifts) {
        sortedShifts.groupBy { it.jobName }
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    ReportExporter.writePdfReport(
                        outputStream = out,
                        workerName = workerName,
                        monthKey = selectedMonth,
                        currencySymbol = currencySymbol,
                        currencyCode = currencyCode,
                        shifts = sortedShifts
                    )
                }
            }.onSuccess {
                onExportFeedback("PDF salvo com sucesso.")
            }.onFailure {
                onExportFeedback("Erro ao salvar PDF: ${it.localizedMessage}")
            }
        }
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val csv = ReportExporter.buildCsvContent(
                    workerName = workerName,
                    periodTitle = selectedMonth.displayTitle(),
                    currencySymbol = currencySymbol,
                    currencyCode = currencyCode,
                    shifts = sortedShifts
                )
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onExportFeedback("Planilha CSV salva com sucesso.")
            }.onFailure {
                onExportFeedback("Erro ao salvar planilha: ${it.localizedMessage}")
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Month Header
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Resumo Mensal",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = selectedMonth.displayTitle(),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(onClick = onPreviousMonth) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Mês anterior")
                        }
                        IconButton(onClick = onNextMonth) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Próximo mês")
                        }
                    }
                }
            }

            // KPI Summary Grid
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column {
                            Text(
                                text = "Total recebido no mês ($currencyCode)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = ShiftTimeUtils.formatCurrency(grandTotal, currencySymbol),
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = EmeraldMint
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiBox(
                                label = "Salário Base",
                                value = ShiftTimeUtils.formatCurrency(totalBasePay, currencySymbol),
                                valueColor = ElectricAzure,
                                modifier = Modifier.weight(1f)
                            )
                            KpiBox(
                                label = "Tips (Gorjetas)",
                                value = ShiftTimeUtils.formatCurrency(totalTips, currencySymbol),
                                valueColor = EmeraldMint,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiBox(
                                label = "Horas Pagas",
                                value = ShiftTimeUtils.formatDurationMinutes(totalPaidMin),
                                valueColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            KpiBox(
                                label = "Pausas Lanche",
                                value = ShiftTimeUtils.formatDurationMinutes(totalBreakMin),
                                valueColor = BreakAmber,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiBox(
                                label = "Turnos",
                                value = "${sortedShifts.size}",
                                valueColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            KpiBox(
                                label = "Média Real/h",
                                value = "${ShiftTimeUtils.formatCurrency(effectiveHourly, currencySymbol)}/h",
                                valueColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Daily Earnings Stacked Canvas Chart
            if (byDay.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Ganhos por dia trabalhado",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    LegendDot(color = ElectricAzure, label = "Base")
                                    LegendDot(color = EmeraldMint, label = "Tips")
                                }
                            }

                            val dayTotals = byDay.entries.map { (dateIso, list) ->
                                Triple(
                                    dateIso.takeLast(2),
                                    list.sumOf { it.basePay }.toFloat(),
                                    list.sumOf { it.tips }.toFloat()
                                )
                            }
                            val maxVal = dayTotals.maxOf { it.second + it.third }.coerceAtLeast(1f)
                            val gridColor = MaterialTheme.colorScheme.outlineVariant

                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .padding(top = 6.dp)
                            ) {
                                val count = dayTotals.size.coerceAtLeast(1)
                                val slotW = size.width / count
                                val barW = (slotW * 0.56f).coerceIn(8f, 36f)
                                val chartH = size.height

                                // Subtle horizontal grid lines
                                for (step in 0..2) {
                                    val gy = chartH * (step / 2f)
                                    drawLine(
                                        color = gridColor,
                                        start = Offset(0f, gy),
                                        end = Offset(size.width, gy),
                                        strokeWidth = 1f
                                    )
                                }

                                dayTotals.forEachIndexed { idx, (_, base, tips) ->
                                    val left = idx * slotW + (slotW - barW) / 2f
                                    val baseH = (base / maxVal) * (chartH - 6f)
                                    val tipsH = (tips / maxVal) * (chartH - 6f)
                                    val totalH = (baseH + tipsH).coerceAtLeast(4f)
                                    val topY = chartH - totalH

                                    drawRoundRect(
                                        color = ElectricAzure,
                                        topLeft = Offset(left, chartH - baseH),
                                        size = Size(barW, baseH.coerceAtLeast(2f)),
                                        cornerRadius = CornerRadius(6f, 6f)
                                    )
                                    if (tips > 0f) {
                                        drawRoundRect(
                                            color = EmeraldMint,
                                            topLeft = Offset(left, topY),
                                            size = Size(barW, tipsH.coerceAtLeast(3f)),
                                            cornerRadius = CornerRadius(6f, 6f)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                dayTotals.take(12).forEach { (dayNum, _, _) ->
                                    Text(
                                        text = dayNum,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontFamily = JetBrainsMonoFamily
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Export PDF & CSV Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Exportar relatório mensal",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Gere um documento detalhado com todas as horas, pausas, tips e totais por semana/local.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    savePdfLauncher.launch("ShiftLog_${selectedMonth.toIsoPrefix()}.pdf")
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_save_pdf_button")
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Salvar PDF")
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val intent = ReportExporter.createSharePdfIntent(
                                            context = context,
                                            workerName = workerName,
                                            monthKey = selectedMonth,
                                            currencySymbol = currencySymbol,
                                            currencyCode = currencyCode,
                                            shifts = sortedShifts
                                        )
                                        context.startActivity(Intent.createChooser(intent, "Compartilhar PDF"))
                                    }.onFailure {
                                        onExportFeedback("Erro ao compartilhar PDF: ${it.localizedMessage}")
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_share_pdf_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Enviar PDF")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    saveCsvLauncher.launch("ShiftLog_${selectedMonth.toIsoPrefix()}.csv")
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_save_csv_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Planilha CSV")
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val intent = ReportExporter.createShareCsvIntent(
                                            context = context,
                                            workerName = workerName,
                                            monthKey = selectedMonth,
                                            currencySymbol = currencySymbol,
                                            currencyCode = currencyCode,
                                            shifts = sortedShifts
                                        )
                                        context.startActivity(Intent.createChooser(intent, "Compartilhar Planilha"))
                                    }.onFailure {
                                        onExportFeedback("Erro ao compartilhar planilha: ${it.localizedMessage}")
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_share_csv_button")
                            ) {
                                Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Enviar CSV")
                            }
                        }
                    }
                }
            }

            // Weekly Totals
            if (byWeek.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Total por semana",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            byWeek.forEach { (weekNum, weekShifts) ->
                                val wMin = weekShifts.sumOf { it.paidMinutes }
                                val wTotal = weekShifts.sumOf { it.totalPay }
                                val wTips = weekShifts.sumOf { it.tips }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Semana $weekNum",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${weekShifts.size} turnos • ${ShiftTimeUtils.formatDurationMinutes(wMin)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = ShiftTimeUtils.formatCurrency(wTotal, currencySymbol),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = EmeraldMint,
                                            fontFamily = JetBrainsMonoFamily
                                        )
                                        if (wTips > 0.0) {
                                            Text(
                                                text = "inclui ${ShiftTimeUtils.formatCurrency(wTips, currencySymbol)} tips",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = BreakAmber
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Breakdown by Job
            if (byJob.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Total por local de trabalho",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            byJob.forEach { (jobName, jobShifts) ->
                                val jMin = jobShifts.sumOf { it.paidMinutes }
                                val jTotal = jobShifts.sumOf { it.totalPay }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = jobName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${jobShifts.size} turnos • ${ShiftTimeUtils.formatDurationMinutes(jMin)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = ShiftTimeUtils.formatCurrency(jTotal, currencySymbol),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = EmeraldMint,
                                        fontFamily = JetBrainsMonoFamily
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Daily Breakdown List
            if (byDay.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Total por dia trabalhado",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            byDay.forEach { (dateIso, dayShifts) ->
                                val dMin = dayShifts.sumOf { it.paidMinutes }
                                val dTotal = dayShifts.sumOf { it.totalPay }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "$dateIso (${ShiftTimeUtils.shortWeekdayForIso(dateIso)})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${ShiftTimeUtils.formatDurationMinutes(dMin)} • ${ShiftTimeUtils.formatCurrency(dTotal, currencySymbol)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = EmeraldMint,
                                        fontFamily = JetBrainsMonoFamily
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiBox(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = valueColor,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
