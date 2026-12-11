package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarViewMonth
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Shift
import com.example.data.model.ShiftSource
import com.example.ui.theme.BreakAmber
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SaturdayBlue
import com.example.ui.theme.SundayRose
import com.example.util.ShiftTimeUtils
import com.example.util.YearMonthKey
import java.util.Calendar
import java.util.Locale

@Composable
fun CalendarScreen(
    selectedMonth: YearMonthKey,
    shiftsForMonth: List<Shift>,
    currencySymbol: String,
    isGridMode: Boolean,
    language: String = "pt",
    onToggleGridMode: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onAddShiftForDate: (String) -> Unit,
    onEditShift: (Shift) -> Unit
) {
    val totalMonthMinutes = shiftsForMonth.sumOf { it.paidMinutes }
    val totalMonthEarnings = shiftsForMonth.sumOf { it.totalPay }
    val shiftsByDate = remember(shiftsForMonth) { shiftsForMonth.groupBy { it.dateIso } }

    val daysInMonth = selectedMonth.daysInMonth()
    val todayIso = remember { ShiftTimeUtils.todayIso() }
    val currentMonthKey = remember { YearMonthKey.current() }
    val maxDayToShowInList = remember(selectedMonth, daysInMonth) {
        if (selectedMonth == currentMonthKey) {
            Calendar.getInstance().get(Calendar.DAY_OF_MONTH).coerceAtMost(daysInMonth)
        } else {
            daysInMonth
        }
    }
    var selectedGridDateIso by remember(selectedMonth) {
        mutableStateOf(
            if (selectedMonth == currentMonthKey) todayIso
            else ShiftTimeUtils.formatIsoDate(selectedMonth.year, selectedMonth.monthZeroBased, 1)
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    val defaultDate = if (isGridMode) selectedGridDateIso
                    else if (selectedMonth == currentMonthKey) todayIso
                    else ShiftTimeUtils.formatIsoDate(selectedMonth.year, selectedMonth.monthZeroBased, daysInMonth)
                    onAddShiftForDate(defaultDate)
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("calendar_add_shift_fab")
            ) {
                Icon(Icons.Rounded.EditCalendar, contentDescription = "Adicionar turno")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // HoursLog-style Month Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedMonth.displayTitle(language),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${ShiftTimeUtils.formatCurrency(totalMonthEarnings, currencySymbol)} · ${ShiftTimeUtils.formatDurationMinutes(totalMonthMinutes)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontFamily = JetBrainsMonoFamily
                            )
                        }

                        IconButton(
                            onClick = onToggleGridMode,
                            modifier = Modifier.testTag("toggle_calendar_view_button")
                        ) {
                            Icon(
                                imageVector = if (isGridMode) Icons.Rounded.ViewAgenda else Icons.Rounded.CalendarViewMonth,
                                contentDescription = if (isGridMode) "Modo lista" else "Modo calendário",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onPreviousMonth,
                            modifier = Modifier.testTag("previous_month_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "Mês anterior",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onNextMonth,
                            modifier = Modifier.testTag("next_month_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Próximo mês",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (!isGridMode) {
                        // HoursLog-style Daily Timeline List (descending days)
                        val daysDesc = remember(selectedMonth, maxDayToShowInList) {
                            (maxDayToShowInList downTo 1).toList()
                        }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 84.dp)
                        ) {
                            items(daysDesc, key = { "${selectedMonth.toIsoPrefix()}-$it" }) { day ->
                                val dateIso = ShiftTimeUtils.formatIsoDate(
                                    selectedMonth.year,
                                    selectedMonth.monthZeroBased,
                                    day
                                )
                                val dayShifts = shiftsByDate[dateIso].orEmpty().sortedBy { it.startMillis }
                                TimelineDayRow(
                                    day = day,
                                    dateIso = dateIso,
                                    shifts = dayShifts,
                                    currencySymbol = currencySymbol,
                                    language = language,
                                    onAddForDay = { onAddShiftForDate(dateIso) },
                                    onEditShift = onEditShift
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            }
                        }
                    } else {
                        // Integrated Monthly Grid + Selected Day Details
                        Column(modifier = Modifier.fillMaxSize()) {
                            MonthGridView(
                                monthKey = selectedMonth,
                                daysInMonth = daysInMonth,
                                shiftsByDate = shiftsByDate,
                                selectedDateIso = selectedGridDateIso,
                                todayIso = todayIso,
                                language = language,
                                onSelectDate = { selectedGridDateIso = it }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            val dayShifts = shiftsByDate[selectedGridDateIso].orEmpty().sortedBy { it.startMillis }
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(14.dp, 12.dp, 14.dp, 88.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Turnos de $selectedGridDateIso",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onAddShiftForDate(selectedGridDateIso) }
                                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Adicionar",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                                if (dayShifts.isEmpty()) {
                                    item {
                                        Text(
                                            text = "Nenhum turno registrado neste dia.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    items(dayShifts, key = { it.id }) { shift ->
                                        CompactShiftCard(
                                            shift = shift,
                                            currencySymbol = currencySymbol,
                                            onClick = { onEditShift(shift) }
                                        )
                                    }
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
private fun TimelineDayRow(
    day: Int,
    dateIso: String,
    shifts: List<Shift>,
    currencySymbol: String,
    language: String = "pt",
    onAddForDay: () -> Unit,
    onEditShift: (Shift) -> Unit
) {
    val dow = ShiftTimeUtils.dayOfWeekForIso(dateIso)
    val weekdayShort = ShiftTimeUtils.localizedWeekdayShort(dow, language)
    val dayTextColor = when (dow) {
        Calendar.SUNDAY -> SundayRose
        Calendar.SATURDAY -> SaturdayBlue
        else -> MaterialTheme.colorScheme.onSurface
    }
    val hasShifts = shifts.isNotEmpty()
    val dayTotal = shifts.sumOf { it.totalPay }
    val dayMinutes = shifts.sumOf { it.paidMinutes }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onAddForDay() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Vertical left indicator bar matching HoursLog screenshot
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(if (hasShifts) 54.dp else 38.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(
                    if (hasShifts) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.width(42.dp)) {
            Text(
                text = weekdayShort,
                style = MaterialTheme.typography.labelLarge,
                color = dayTextColor
            )
            Text(
                text = String.format(Locale.US, "%02d", day),
                style = MaterialTheme.typography.titleSmall,
                color = dayTextColor,
                fontFamily = JetBrainsMonoFamily
            )
        }

        if (!hasShifts) {
            Spacer(modifier = Modifier.weight(1f))
        } else {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = ShiftTimeUtils.formatDurationMinutes(dayMinutes),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontFamily = JetBrainsMonoFamily
                    )
                    Text(
                        text = ShiftTimeUtils.formatCurrency(dayTotal, currencySymbol),
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldMint,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    )
                }
                shifts.forEach { shift ->
                    CompactShiftCard(
                        shift = shift,
                        currencySymbol = currencySymbol,
                        onClick = { onEditShift(shift) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactShiftCard(
    shift: Shift,
    currencySymbol: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = shift.jobInitials,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${shift.startTime} – ${shift.endTime}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontFamily = JetBrainsMonoFamily
                )
                if (shift.source == ShiftSource.OCR.name) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "OCR",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = shift.jobName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (shift.breakMinutes > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Coffee,
                            contentDescription = null,
                            tint = BreakAmber,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "${shift.breakMinutes}m",
                            style = MaterialTheme.typography.labelSmall,
                            color = BreakAmber
                        )
                    }
                }
                if (shift.tips > 0.0) {
                    Text(
                        text = "+${ShiftTimeUtils.formatCurrency(shift.tips, currencySymbol)} tips",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldMint
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = ShiftTimeUtils.formatCurrency(shift.totalPay, currencySymbol),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontFamily = JetBrainsMonoFamily
            )
            Text(
                text = ShiftTimeUtils.formatDurationMinutes(shift.paidMinutes),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = JetBrainsMonoFamily
            )
        }
    }
}

@Composable
private fun MonthGridView(
    monthKey: YearMonthKey,
    daysInMonth: Int,
    shiftsByDate: Map<String, List<Shift>>,
    selectedDateIso: String,
    todayIso: String,
    language: String = "pt",
    onSelectDate: (String) -> Unit
) {
    val weekHeaders = when (language.lowercase()) {
        "en" -> listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        "es" -> listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")
        else -> listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
    }
    val leadingBlanks = monthKey.firstDayOfWeekMondayFirst()
    val totalCells = leadingBlanks + daysInMonth
    val rows = (totalCells + 6) / 7

    Column(modifier = Modifier.padding(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            weekHeaders.forEachIndexed { idx, label ->
                Text(
                    text = label,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = when (idx) {
                        5 -> SaturdayBlue
                        6 -> SundayRose
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        for (r in 0 until rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (c in 0 until 7) {
                    val index = r * 7 + c
                    val dayNum = index - leadingBlanks + 1
                    if (dayNum in 1..daysInMonth) {
                        val dateIso = ShiftTimeUtils.formatIsoDate(monthKey.year, monthKey.monthZeroBased, dayNum)
                        val dayShifts = shiftsByDate[dateIso].orEmpty()
                        val isSelected = dateIso == selectedDateIso
                        val isToday = dateIso == todayIso

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .padding(vertical = 2.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        isSelected -> MaterialTheme.colorScheme.primaryContainer
                                        dayShifts.isNotEmpty() -> MaterialTheme.colorScheme.surfaceVariant
                                        else -> Color.Transparent
                                    }
                                )
                                .border(
                                    width = if (isToday) 1.5.dp else 0.dp,
                                    color = if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onSelectDate(dateIso) },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = dayNum.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = when {
                                        c == 5 -> SaturdayBlue
                                        c == 6 -> SundayRose
                                        isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    fontWeight = if (dayShifts.isNotEmpty() || isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                                if (dayShifts.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(EmeraldMint)
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
