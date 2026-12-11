package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.BreakAmber
import com.example.ui.theme.ElectricAzure
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.ShiftTimeUtils
import com.example.util.YearMonthKey

enum class ReportPeriodFilterMode {
    MONTH,
    CUSTOM_RANGE
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReportScreen(
    workerName: String,
    selectedMonth: YearMonthKey,
    allShifts: List<Shift> = emptyList(),
    shiftsForMonth: List<Shift> = emptyList(),
    currencyCode: String,
    currencySymbol: String,
    language: String = "pt",
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onExportFeedback: (String) -> Unit
) {
    val strings = AppStrings.get(language)
    val context = LocalContext.current

    // Period filter mode: Month vs Custom Date Range
    var filterMode by remember { mutableStateOf(ReportPeriodFilterMode.MONTH) }

    val todayIso = remember { ShiftTimeUtils.todayIso() }
    val thirtyDaysAgoMillis = remember { System.currentTimeMillis() - (29L * 86_400_000L) }
    var customStartDateIso by remember {
        mutableStateOf(ShiftTimeUtils.millisToIsoDate(thirtyDaysAgoMillis))
    }
    var customEndDateIso by remember { mutableStateOf(todayIso) }

    var pickingCustomStartDate by remember { mutableStateOf(false) }
    var pickingCustomEndDate by remember { mutableStateOf(false) }

    // Date Picker for Custom Start Date
    if (pickingCustomStartDate) {
        val initialMillis = ShiftTimeUtils.parseIsoToCalendar(customStartDateIso)?.timeInMillis ?: System.currentTimeMillis()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { pickingCustomStartDate = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { picked ->
                        customStartDateIso = ShiftTimeUtils.millisToIsoDate(picked)
                    }
                    pickingCustomStartDate = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { pickingCustomStartDate = false }) { Text(strings.cancel) }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // Date Picker for Custom End Date
    if (pickingCustomEndDate) {
        val initialMillis = ShiftTimeUtils.parseIsoToCalendar(customEndDateIso)?.timeInMillis ?: System.currentTimeMillis()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { pickingCustomEndDate = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { picked ->
                        customEndDateIso = ShiftTimeUtils.millisToIsoDate(picked)
                    }
                    pickingCustomEndDate = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { pickingCustomEndDate = false }) { Text(strings.cancel) }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // Compute effective source shifts: prefer allShifts, fallback to shiftsForMonth
    val sourceShifts = remember(allShifts, shiftsForMonth) {
        if (allShifts.isNotEmpty()) allShifts else shiftsForMonth
    }

    // Compute active shifts according to filter mode
    val minCustomDate = minOf(customStartDateIso, customEndDateIso)
    val maxCustomDate = maxOf(customStartDateIso, customEndDateIso)

    val activeShifts = remember(filterMode, selectedMonth, sourceShifts, minCustomDate, maxCustomDate) {
        when (filterMode) {
            ReportPeriodFilterMode.MONTH -> {
                val prefix = selectedMonth.toIsoPrefix()
                sourceShifts.filter { it.dateIso.startsWith(prefix) }
            }
            ReportPeriodFilterMode.CUSTOM_RANGE -> {
                sourceShifts.filter { it.dateIso in minCustomDate..maxCustomDate }
            }
        }
    }

    // Compute human-readable period title and filename slug for export
    val activePeriodTitle = remember(filterMode, selectedMonth, minCustomDate, maxCustomDate, language) {
        when (filterMode) {
            ReportPeriodFilterMode.MONTH -> selectedMonth.displayTitle(language)
            ReportPeriodFilterMode.CUSTOM_RANGE -> {
                "${ShiftTimeUtils.formatDateWithWeekday(minCustomDate, language)} a ${ShiftTimeUtils.formatDateWithWeekday(maxCustomDate, language)}"
            }
        }
    }

    val activeFileSlug = remember(filterMode, selectedMonth, minCustomDate, maxCustomDate) {
        when (filterMode) {
            ReportPeriodFilterMode.MONTH -> selectedMonth.toIsoPrefix()
            ReportPeriodFilterMode.CUSTOM_RANGE -> "${minCustomDate}_a_${maxCustomDate}"
        }
    }

    val sortedShifts = remember(activeShifts) { activeShifts.sortedBy { it.startMillis } }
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
                        periodTitle = activePeriodTitle,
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
                    periodTitle = activePeriodTitle,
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
            // Period Selector & Navigation Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Segmented filter mode buttons: Month vs Custom Date Range
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val monthSelected = filterMode == ReportPeriodFilterMode.MONTH
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        if (monthSelected) MaterialTheme.colorScheme.primaryContainer
                                        else Color.Transparent
                                    )
                                    .clickable { filterMode = ReportPeriodFilterMode.MONTH }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarMonth,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = if (monthSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = strings.reportModeMonth,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (monthSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (monthSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            val customSelected = filterMode == ReportPeriodFilterMode.CUSTOM_RANGE
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        if (customSelected) MaterialTheme.colorScheme.primaryContainer
                                        else Color.Transparent
                                    )
                                    .clickable { filterMode = ReportPeriodFilterMode.CUSTOM_RANGE }
                                    .padding(vertical = 8.dp)
                                    .testTag("report_mode_custom_range_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DateRange,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = if (customSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = strings.reportModeCustom,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (customSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (customSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Content for MONTH mode: month navigation
                        if (filterMode == ReportPeriodFilterMode.MONTH) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.reportTitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = selectedMonth.displayTitle(language).replaceFirstChar { it.uppercase() },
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
                        } else {
                            // Content for CUSTOM_RANGE mode: interactive Start and End date pickers
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = strings.customRangeSelectPrompt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { pickingCustomStartDate = true },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("report_start_date_picker")
                                    ) {
                                        Column(horizontalAlignment = Alignment.Start) {
                                            Text(
                                                text = strings.customRangeStartDate,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Rounded.CalendarToday,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = ShiftTimeUtils.formatDateWithWeekday(minCustomDate, language),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = { pickingCustomEndDate = true },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("report_end_date_picker")
                                    ) {
                                        Column(horizontalAlignment = Alignment.Start) {
                                            Text(
                                                text = strings.customRangeEndDate,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Rounded.CalendarToday,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = ShiftTimeUtils.formatDateWithWeekday(maxCustomDate, language),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                }

                                // Quick presets chips
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            val now = System.currentTimeMillis()
                                            customStartDateIso = ShiftTimeUtils.millisToIsoDate(now - 13L * 86_400_000L)
                                            customEndDateIso = ShiftTimeUtils.millisToIsoDate(now)
                                        },
                                        label = { Text(strings.presetLast14Days) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                                        )
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            val now = System.currentTimeMillis()
                                            customStartDateIso = ShiftTimeUtils.millisToIsoDate(now - 29L * 86_400_000L)
                                            customEndDateIso = ShiftTimeUtils.millisToIsoDate(now)
                                        },
                                        label = { Text(strings.presetLast30Days) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                                        )
                                    )
                                }

                                // Information summary pill
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = String.format(
                                                strings.customPeriodLabel,
                                                ShiftTimeUtils.formatDateWithWeekday(minCustomDate, language),
                                                ShiftTimeUtils.formatDateWithWeekday(maxCustomDate, language)
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Empty state if no shifts match the selected period
            if (sortedShifts.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Nenhum turno no período selecionado",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Não foram encontrados turnos registrados entre as datas escolhidas.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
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
                                    text = "Total recebido no período ($currencyCode)",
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
                                    label = strings.baseEarningsReport,
                                    value = ShiftTimeUtils.formatCurrency(totalBasePay, currencySymbol),
                                    valueColor = ElectricAzure,
                                    modifier = Modifier.weight(1f)
                                )
                                KpiBox(
                                    label = strings.tipsReport,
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
                                    label = strings.paidHoursReport,
                                    value = ShiftTimeUtils.formatDurationMinutes(totalPaidMin),
                                    valueColor = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                KpiBox(
                                    label = strings.breakTimeReport,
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
                                    label = strings.shiftsWorkedLabel,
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
                                    val parts = dateIso.split("-")
                                    val label = if (parts.size == 3) "${parts[2]}/${parts[1]}" else dateIso.takeLast(2)
                                    Triple(
                                        label,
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
                                    dayTotals.take(12).forEach { (dayLabel, _, _) ->
                                        Text(
                                            text = dayLabel,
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
                                text = "Exportar relatório do período",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Gere um documento detalhado em PDF ou Planilha com todas as horas, pausas, tips e totais.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        savePdfLauncher.launch("ShiftLog_${activeFileSlug}.pdf")
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("export_save_pdf_button")
                                ) {
                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.btnSavePdf)
                                }
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            val intent = ReportExporter.createSharePdfIntent(
                                                context = context,
                                                workerName = workerName,
                                                periodTitle = activePeriodTitle,
                                                fileSlug = activeFileSlug,
                                                currencySymbol = currencySymbol,
                                                currencyCode = currencyCode,
                                                shifts = sortedShifts
                                            )
                                            context.startActivity(Intent.createChooser(intent, strings.btnSharePdf))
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
                                    Text(strings.btnSharePdf)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        saveCsvLauncher.launch("ShiftLog_${activeFileSlug}.csv")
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
                                    Text(strings.btnSaveCsv)
                                }
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            val intent = ReportExporter.createShareCsvIntent(
                                                context = context,
                                                workerName = workerName,
                                                periodTitle = activePeriodTitle,
                                                fileSlug = activeFileSlug,
                                                currencySymbol = currencySymbol,
                                                currencyCode = currencyCode,
                                                shifts = sortedShifts
                                            )
                                            context.startActivity(Intent.createChooser(intent, strings.btnShareCsv))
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
                                    Text(strings.btnShareCsv)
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
                                    text = strings.byWorkplaceTitle,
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
                                            text = ShiftTimeUtils.formatDateWithWeekday(dateIso, language),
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
