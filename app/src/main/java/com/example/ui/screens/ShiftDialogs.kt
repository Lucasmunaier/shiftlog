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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import com.example.ui.theme.BreakAmber
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.ShiftTimeUtils
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShiftEditorSheet(
    jobs: List<Job>,
    initialShift: Shift?,
    initialDateIso: String,
    defaultJob: Job?,
    currencySymbol: String,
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
    var hourlyRateText by remember {
        mutableStateOf(String.format(Locale.US, "%.2f", initialShift?.hourlyRate ?: selectedJob?.hourlyRate ?: 13.50))
    }
    var tipsText by remember {
        mutableStateOf(if ((initialShift?.tips ?: 0.0) > 0.0) String.format(Locale.US, "%.2f", initialShift!!.tips) else "")
    }
    var notes by remember { mutableStateOf(initialShift?.notes ?: "") }

    var showDatePicker by remember { mutableStateOf(false) }
    var pickingStartTime by remember { mutableStateOf(false) }
    var pickingEndTime by remember { mutableStateOf(false) }

    val (startMillis, endMillis) = ShiftTimeUtils.computeShiftEpochRange(dateIso, startTime, endTime)
    val rawMin = ((endMillis - startMillis).coerceAtLeast(0L)) / 60_000L
    val breakMin = breakMinutesText.toLongOrNull()?.coerceIn(0L, 480L) ?: 0L
    val paidMin = if (unpaidBreak) (rawMin - breakMin).coerceAtLeast(0L) else rawMin
    val rate = hourlyRateText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val tips = tipsText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val basePay = (paidMin / 60.0) * rate
    val totalPay = basePay + tips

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
                }) { Text("Confirmar") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancelar") }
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
            title = { Text(if (pickingStartTime) "Horário de entrada" else "Horário de saída") },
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
                }) { Text("Cancelar") }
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
                    text = if (initialShift == null) "Registrar Turno" else "Editar Turno",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (initialShift != null && onDelete != null) {
                    IconButton(onClick = { onDelete(initialShift.id) }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Excluir turno",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Job chips
            Text(
                text = "Local de trabalho",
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
                                if (initialShift == null) {
                                    hourlyRateText = String.format(Locale.US, "%.2f", job.hourlyRate)
                                    breakMinutesText = job.defaultBreakMinutes.toString()
                                    unpaidBreak = job.unpaidBreak
                                }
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
                Text("Data: $dateIso (${ShiftTimeUtils.shortWeekdayForIso(dateIso)})")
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
                    Text("Entrada: $startTime", fontFamily = JetBrainsMonoFamily)
                }
                OutlinedButton(
                    onClick = { pickingEndTime = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Saída: $endTime", fontFamily = JetBrainsMonoFamily)
                }
            }

            // Break presets + input
            Text(
                text = "Pausa para lanche (minutos)",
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
                        text = "Descontar pausa",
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
                    label = { Text("Valor/hora ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shift_hourly_rate_input")
                )
                OutlinedTextField(
                    value = tipsText,
                    onValueChange = { tipsText = it },
                    label = { Text("Tips ($currencySymbol)") },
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
                label = { Text("Observações (opcional)") },
                placeholder = { Text("Ex: Jantar movimentado, salão...") },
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
                        text = "Horas pagas: ${ShiftTimeUtils.formatDurationMinutes(paidMin)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Base ${ShiftTimeUtils.formatCurrency(basePay, currencySymbol)} + Tips ${ShiftTimeUtils.formatCurrency(tips, currencySymbol)}",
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
                    text = if (initialShift == null) "Salvar Turno" else "Atualizar Turno",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Composable
fun JobEditorDialog(
    initialJob: Job?,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (
        existingJobId: String?,
        name: String,
        hourlyRate: Double,
        defaultBreakMinutes: Long,
        unpaidBreak: Boolean,
        colorHex: Long
    ) -> Unit
) {
    var name by remember { mutableStateOf(initialJob?.name ?: "") }
    var rateText by remember {
        mutableStateOf(String.format(Locale.US, "%.2f", initialJob?.hourlyRate ?: 13.50))
    }
    var breakText by remember {
        mutableStateOf((initialJob?.defaultBreakMinutes ?: 30L).toString())
    }
    var unpaidBreak by remember { mutableStateOf(initialJob?.unpaidBreak ?: true) }
    var selectedColor by remember { mutableLongStateOf(initialJob?.colorHex ?: JOB_COLOR_PALETTE.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialJob == null) "Novo local de trabalho" else "Editar local") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Nome (ex: Coqbul)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("job_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = { Text("Valor/h ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = breakText,
                        onValueChange = { breakText = it.filter(Char::isDigit) },
                        label = { Text("Pausa (min)") },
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
                    Text("Pausa não remunerada (descontar)")
                    Switch(checked = unpaidBreak, onCheckedChange = { unpaidBreak = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    JOB_COLOR_PALETTE.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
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
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val rate = rateText.replace(",", ".").toDoubleOrNull() ?: 13.50
                    val brk = breakText.toLongOrNull() ?: 30L
                    onSave(initialJob?.id, name.trim(), rate, brk, unpaidBreak, selectedColor)
                },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("save_job_button")
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun ClockOutDialog(
    job: Job,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirmClockOut: (tips: Double, notes: String) -> Unit
) {
    var tipsText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Encerrar turno • ${job.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Informe as gorjetas (tips) recebidas hoje antes de salvar o turno.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = tipsText,
                    onValueChange = { tipsText = it },
                    label = { Text("Tips ($currencySymbol)") },
                    placeholder = { Text("0.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(300) },
                    label = { Text("Observações (opcional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val tips = tipsText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                onConfirmClockOut(tips, notes)
            }) {
                Text("Salvar Turno")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Voltar") }
        }
    )
}
