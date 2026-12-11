package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.JOB_COLOR_PALETTE
import com.example.data.model.Job
import com.example.data.model.Shift
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.BreakAmber
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.ShiftTimeUtils
import java.util.Locale

private val WEEKDAY_KEYS = listOf(
    "SUNDAY",
    "SATURDAY",
    "FRIDAY",
    "THURSDAY",
    "WEDNESDAY",
    "TUESDAY",
    "MONDAY"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShiftEditorSheet(
    jobs: List<Job>,
    initialShift: Shift?,
    initialDateIso: String,
    defaultJob: Job?,
    currencySymbol: String,
    language: String = "pt",
    onDismiss: () -> Unit,
    onSave: (
        existingShiftId: String?,
        job: Job,
        dateIso: String,
        startTime: String,
        endTime: String,
        breakMinutes: Long,
        unpaidBreak: Boolean,
        hourlyRate: Double,
        tips: Double,
        notes: String
    ) -> Unit,
    onDelete: ((String) -> Unit)? = null
) {
    val strings = AppStrings.get(language)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedJob by remember {
        mutableStateOf(
            initialShift?.let { s -> jobs.firstOrNull { it.id == s.jobId } }
                ?: defaultJob
                ?: jobs.firstOrNull()
        )
    }
    var dateIso by remember { mutableStateOf(initialShift?.dateIso ?: initialDateIso) }
    var startTime by remember { mutableStateOf(initialShift?.startTime ?: "09:00") }
    var endTime by remember { mutableStateOf(initialShift?.endTime ?: "17:30") }
    var breakMinutesText by remember {
        mutableStateOf((initialShift?.breakMinutes ?: selectedJob?.defaultBreakMinutes ?: 30L).toString())
    }
    var unpaidBreak by remember {
        mutableStateOf(initialShift?.unpaidBreak ?: selectedJob?.unpaidBreak ?: true)
    }

    val initialCalculatedRate = remember(selectedJob, dateIso) {
        initialShift?.hourlyRate ?: selectedJob?.getRateForDate(dateIso) ?: 13.50
    }
    var hourlyRateText by remember {
        mutableStateOf(String.format(Locale.US, "%.2f", initialCalculatedRate))
    }
    var tipsText by remember {
        mutableStateOf(if ((initialShift?.tips ?: 0.0) > 0.0) String.format(Locale.US, "%.2f", initialShift!!.tips) else "")
    }
    var notes by remember { mutableStateOf(initialShift?.notes ?: "") }

    var showDatePicker by remember { mutableStateOf(false) }
    var pickingStartTime by remember { mutableStateOf(false) }
    var pickingEndTime by remember { mutableStateOf(false) }

    // When date or job changes, automatically update the rate for a new shift
    LaunchedEffect(selectedJob?.id, dateIso) {
        if (initialShift == null) {
            val job = selectedJob ?: return@LaunchedEffect
            val expectedRate = job.getRateForDate(dateIso)
            hourlyRateText = String.format(Locale.US, "%.2f", expectedRate)
            breakMinutesText = job.defaultBreakMinutes.toString()
            unpaidBreak = job.unpaidBreak
        }
    }

    val (startMillis, endMillis) = ShiftTimeUtils.computeShiftEpochRange(dateIso, startTime, endTime)
    val rawMin = ((endMillis - startMillis).coerceAtLeast(0L)) / 60_000L
    val breakMin = breakMinutesText.toLongOrNull()?.coerceIn(0L, 480L) ?: 0L
    val paidMin = if (unpaidBreak) (rawMin - breakMin).coerceAtLeast(0L) else rawMin
    val rate = hourlyRateText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val tips = tipsText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val basePay = (paidMin / 60.0) * rate
    val totalPay = basePay + tips

    val dayName = ShiftTimeUtils.dayOfWeekNameForIso(dateIso)
    val specialDayRate = selectedJob?.dayRates?.get(dayName)
    val isSpecialRateActive = specialDayRate != null && specialDayRate > 0.0 && specialDayRate != selectedJob?.hourlyRate

    if (showDatePicker) {
        val initialMillis = ShiftTimeUtils.parseIsoToCalendar(dateIso)?.timeInMillis ?: System.currentTimeMillis()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { picked ->
                        dateIso = ShiftTimeUtils.millisToIsoDate(picked)
                    }
                    showDatePicker = false
                }) { Text(strings.saveJob) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(strings.cancel) }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (pickingStartTime || pickingEndTime) {
        val currentStr = if (pickingStartTime) startTime else endTime
        val parts = currentStr.split(":").mapNotNull { it.toIntOrNull() }
        val timeState = rememberTimePickerState(
            initialHour = parts.getOrElse(0) { 9 },
            initialMinute = parts.getOrElse(1) { 0 },
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = {
                pickingStartTime = false
                pickingEndTime = false
            },
            title = { Text(if (pickingStartTime) strings.startTimeLabel else strings.endTimeLabel) },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    val formatted = String.format(Locale.US, "%02d:%02d", timeState.hour, timeState.minute)
                    if (pickingStartTime) startTime = formatted else endTime = formatted
                    pickingStartTime = false
                    pickingEndTime = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pickingStartTime = false
                    pickingEndTime = false
                }) { Text(strings.cancel) }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (initialShift == null) strings.registerShiftTitle else strings.editShiftTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (initialShift != null && onDelete != null) {
                    IconButton(onClick = { onDelete(initialShift.id) }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = strings.deleteShift,
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Job selection
            Text(
                text = strings.workplaceLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                jobs.forEach { job ->
                    val active = selectedJob?.id == job.id
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (active) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .border(
                                1.dp,
                                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                selectedJob = job
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "${job.initials} • ${job.name}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Date & Start/End Times
            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("${strings.dateLabel}: ${ShiftTimeUtils.formatDateWithWeekday(dateIso, language)}")
            }

            // Highlight special Sunday / day rate if active
            if (isSpecialRateActive && specialDayRate != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        val dowShort = ShiftTimeUtils.localizedWeekdayShort(ShiftTimeUtils.dayOfWeekForIso(dateIso), language)
                        Text(
                            text = String.format(strings.specialDayRateApplied, dowShort) +
                                    " (${ShiftTimeUtils.formatCurrency(specialDayRate, currencySymbol)}/h)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { pickingStartTime = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("${strings.startTimeLabel}: $startTime", fontFamily = JetBrainsMonoFamily)
                }
                OutlinedButton(
                    onClick = { pickingEndTime = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("${strings.endTimeLabel}: $endTime", fontFamily = JetBrainsMonoFamily)
                }
            }

            // Break presets + input
            Text(
                text = strings.breakMinutesLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(0, 15, 30, 45, 60).forEach { preset ->
                    val isPreset = breakMinutesText == preset.toString()
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isPreset) MaterialTheme.colorScheme.tertiaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable { breakMinutesText = preset.toString() }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "${preset}m",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isPreset) BreakAmber else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = breakMinutesText,
                    onValueChange = { breakMinutesText = it.filter(Char::isDigit) },
                    label = { Text("Pausa (min)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.weight(1.2f)
                ) {
                    Text(
                        text = strings.deductBreakSwitch,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(checked = unpaidBreak, onCheckedChange = { unpaidBreak = it })
                }
            }

            // Rate and Tips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = hourlyRateText,
                    onValueChange = { hourlyRateText = it },
                    label = { Text(String.format(strings.hourlyRateInputLabel, currencySymbol)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shift_hourly_rate_input")
                )
                OutlinedTextField(
                    value = tipsText,
                    onValueChange = { tipsText = it },
                    label = { Text(String.format(strings.tipsInputLabel, currencySymbol)) },
                    placeholder = { Text("0.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shift_tips_input")
                )
            }

            // Quick tip chips
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5.0, 10.0, 20.0, 30.0).forEach { addTip ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .clickable {
                                val curr = tipsText.replace(",", ".").toDoubleOrNull() ?: 0.0
                                tipsText = String.format(Locale.US, "%.2f", curr + addTip)
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "+$currencySymbol${addTip.toInt()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldMint
                        )
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(300) },
                label = { Text(strings.notesLabel) },
                placeholder = { Text(strings.notesPlaceholder) },
                modifier = Modifier.fillMaxWidth()
            )

            // Calculated shift summary
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = String.format(strings.paidHoursLabel, ShiftTimeUtils.formatDurationMinutes(paidMin)),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = String.format(
                            strings.basePayLabel,
                            ShiftTimeUtils.formatCurrency(basePay, currencySymbol),
                            ShiftTimeUtils.formatCurrency(tips, currencySymbol)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = ShiftTimeUtils.formatCurrency(totalPay, currencySymbol),
                    style = MaterialTheme.typography.titleLarge,
                    color = EmeraldMint,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                )
            }

            Button(
                onClick = {
                    val job = selectedJob ?: return@Button
                    onSave(
                        initialShift?.id,
                        job,
                        dateIso,
                        startTime,
                        endTime,
                        breakMin,
                        unpaidBreak,
                        rate,
                        tips,
                        notes
                    )
                },
                enabled = selectedJob != null,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_shift_button")
            ) {
                Text(
                    text = if (initialShift == null) strings.saveShift else strings.updateShift,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JobEditorDialog(
    initialJob: Job?,
    currencySymbol: String,
    language: String = "pt",
    onDismiss: () -> Unit,
    onSave: (
        existingJobId: String?,
        name: String,
        hourlyRate: Double,
        defaultBreakMinutes: Long,
        unpaidBreak: Boolean,
        colorHex: Long,
        dayRates: Map<String, Double>
    ) -> Unit
) {
    val strings = AppStrings.get(language)
    var name by remember { mutableStateOf(initialJob?.name ?: "") }
    var rateText by remember {
        mutableStateOf(String.format(Locale.US, "%.2f", initialJob?.hourlyRate ?: 13.50))
    }
    var breakText by remember {
        mutableStateOf((initialJob?.defaultBreakMinutes ?: 30L).toString())
    }
    var unpaidBreak by remember { mutableStateOf(initialJob?.unpaidBreak ?: true) }
    var selectedColor by remember { mutableLongStateOf(initialJob?.colorHex ?: JOB_COLOR_PALETTE.first()) }

    // Day rates state
    val dayRateTexts = remember {
        mutableStateMapOf<String, String>().apply {
            initialJob?.dayRates?.forEach { (day, rate) ->
                put(day.uppercase(), String.format(Locale.US, "%.2f", rate))
            }
        }
    }
    var enabledDays by remember {
        mutableStateOf(
            initialJob?.dayRates?.filter { it.value > 0.0 }?.keys?.map { it.uppercase() }?.toSet() ?: emptySet()
        )
    }

    fun getDayLabel(dayKey: String): String = when (dayKey) {
        "SUNDAY" -> strings.daySunday
        "SATURDAY" -> strings.daySaturday
        "FRIDAY" -> strings.dayFriday
        "THURSDAY" -> strings.dayThursday
        "WEDNESDAY" -> strings.dayWednesday
        "TUESDAY" -> strings.dayTuesday
        "MONDAY" -> strings.dayMonday
        else -> dayKey
    }

    fun getDayShort(dayKey: String): String = when (dayKey) {
        "SUNDAY" -> strings.daySunShort
        "SATURDAY" -> strings.daySatShort
        "FRIDAY" -> strings.dayFriShort
        "THURSDAY" -> strings.dayThuShort
        "WEDNESDAY" -> strings.dayWedShort
        "TUESDAY" -> strings.dayTueShort
        "MONDAY" -> strings.dayMonShort
        else -> dayKey.take(3)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initialJob == null) strings.newJobDialogTitle else strings.editJobDialogTitle)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text(strings.jobNameLabel) },
                    placeholder = { Text(strings.jobNamePlaceholder) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("job_name_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = { Text(String.format(strings.baseHourlyRateLabel, currencySymbol)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = breakText,
                        onValueChange = { breakText = it.filter(Char::isDigit) },
                        label = { Text(strings.defaultBreakLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.unpaidBreakSwitch,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = unpaidBreak, onCheckedChange = { unpaidBreak = it })
                }

                // Color picker
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    JOB_COLOR_PALETTE.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (selectedColor == hex) 3.dp else 0.dp,
                                    color = Color.White,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = hex }
                        )
                    }
                }

                // Day-of-week rates section (Ireland Sunday pay / Weekend rates)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.customDayRatesTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Text(
                            text = strings.customDayRatesHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Day chips
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            WEEKDAY_KEYS.forEach { dayKey ->
                                val isEnabled = enabledDays.contains(dayKey)
                                val isSunday = dayKey == "SUNDAY"
                                FilterChip(
                                    selected = isEnabled,
                                    onClick = {
                                        if (isEnabled) {
                                            enabledDays = enabledDays - dayKey
                                        } else {
                                            enabledDays = enabledDays + dayKey
                                            if (dayRateTexts[dayKey].isNullOrBlank()) {
                                                val base = rateText.replace(",", ".").toDoubleOrNull() ?: 13.50
                                                val suggested = if (isSunday) base + 3.00 else base + 1.50
                                                dayRateTexts[dayKey] = String.format(Locale.US, "%.2f", suggested)
                                            }
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = if (isSunday) "⭐ ${getDayShort(dayKey)}" else getDayShort(dayKey),
                                            fontWeight = if (isSunday) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                )
                            }
                        }

                        // Input fields for enabled days
                        WEEKDAY_KEYS.filter { enabledDays.contains(it) }.forEach { dayKey ->
                            val isSunday = dayKey == "SUNDAY"
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (isSunday) "⭐ ${getDayLabel(dayKey)}" else getDayLabel(dayKey),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSunday) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = dayRateTexts[dayKey] ?: "",
                                    onValueChange = { dayRateTexts[dayKey] = it },
                                    label = { Text("$currencySymbol/h") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.width(130.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val rate = rateText.replace(",", ".").toDoubleOrNull() ?: 13.50
                    val brk = breakText.toLongOrNull() ?: 30L
                    val parsedDayRates = enabledDays.mapNotNull { dayKey ->
                        val textVal = dayRateTexts[dayKey] ?: ""
                        val parsed = textVal.replace(",", ".").toDoubleOrNull()
                        if (parsed != null && parsed > 0.0) dayKey to parsed else null
                    }.toMap()

                    onSave(initialJob?.id, name.trim(), rate, brk, unpaidBreak, selectedColor, parsedDayRates)
                },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("save_job_button")
            ) {
                Text(strings.saveJob)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
fun ClockOutDialog(
    job: Job,
    currencySymbol: String,
    language: String = "pt",
    onDismiss: () -> Unit,
    onConfirmClockOut: (tips: Double, notes: String) -> Unit
) {
    val strings = AppStrings.get(language)
    var tipsText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(String.format(strings.clockOutDialogTitle, job.name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = strings.clockOutTipsHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = tipsText,
                    onValueChange = { tipsText = it },
                    label = { Text(String.format(strings.tipsInputLabel, currencySymbol)) },
                    placeholder = { Text("0.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(300) },
                    label = { Text(strings.notesLabel) },
                    placeholder = { Text(strings.notesPlaceholder) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val tips = tipsText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                onConfirmClockOut(tips, notes)
            }) {
                Text(strings.finishShiftButton)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.backButton) }
        }
    )
}
