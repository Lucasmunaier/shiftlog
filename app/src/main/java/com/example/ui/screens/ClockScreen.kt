package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Job
import com.example.data.model.Shift
import com.example.data.model.UserProfile
import com.example.ui.theme.BreakAmber
import com.example.ui.theme.BreakAmberContainer
import com.example.ui.theme.DangerRose
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.ShiftTimeUtils

@Composable
fun ClockScreen(
    profile: UserProfile,
    jobs: List<Job>,
    selectedJob: Job?,
    recentShifts: List<Shift>,
    nowMillis: Long,
    onSelectJobClicked: () -> Unit,
    onCreateFirstJob: () -> Unit,
    onClockIn: (Job) -> Unit,
    onToggleBreak: () -> Unit,
    onClockOutClicked: (Job) -> Unit,
    onManualEntryClicked: () -> Unit,
    onScanRosterClicked: () -> Unit
) {
    val activeJob = jobs.firstOrNull { it.id == profile.activeClockJobId } ?: selectedJob
    val isClockedIn = profile.isClockedIn && activeJob != null
    val elapsedMillis = if (isClockedIn) (nowMillis - profile.activeClockStartMillis).coerceAtLeast(0L) else 0L
    val liveBreakExtraMillis = if (profile.isOnBreak) (nowMillis - profile.activeBreakStartMillis).coerceAtLeast(0L) else 0L
    val totalBreakMinutes = profile.activeClockBreakMinutes + (liveBreakExtraMillis / 60_000L)
    val paidMillis = if (isClockedIn && activeJob != null) {
        if (activeJob.unpaidBreak) {
            (elapsedMillis - (totalBreakMinutes * 60_000L)).coerceAtLeast(0L)
        } else {
            elapsedMillis
        }
    } else 0L
    val estimatedEarnings = if (isClockedIn && activeJob != null) {
        (paidMillis / 3_600_000.0) * activeJob.hourlyRate
    } else 0.0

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
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        if (isClockedIn) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                        else Color.Transparent,
                                        Color.Transparent
                                    )
                                )
                            )
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (activeJob == null) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Adicione seu primeiro trabalho",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Defina o nome do restaurante, valor por hora e tempo de pausa para bater o ponto ou importar sua escala.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = onCreateFirstJob,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("clock_add_first_job_button")
                            ) {
                                Text("Cadastrar trabalho")
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable(enabled = !isClockedIn) { onSelectJobClicked() }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(Color(activeJob.colorHex)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = activeJob.initials,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = activeJob.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${ShiftTimeUtils.formatCurrency(activeJob.hourlyRate, profile.currencySymbol)}/h",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldMint,
                                    fontFamily = JetBrainsMonoFamily
                                )
                            }

                            Spacer(modifier = Modifier.height(22.dp))

                            Text(
                                text = ShiftTimeUtils.formatStopwatch(elapsedMillis),
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 44.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (profile.isOnBreak) BreakAmber else MaterialTheme.colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            AnimatedVisibility(visible = isClockedIn) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (profile.isOnBreak) "Em pausa de lanche" else "Turno em andamento",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (profile.isOnBreak) BreakAmber else EmeraldMint
                                    )
                                    Text(
                                        text = "Pausa: ${totalBreakMinutes}m",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontFamily = JetBrainsMonoFamily
                                    )
                                    Text(
                                        text = ShiftTimeUtils.formatCurrency(estimatedEarnings, profile.currencySymbol),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = EmeraldMint,
                                        fontFamily = JetBrainsMonoFamily
                                    )
                                }
                            }

                            if (!isClockedIn) {
                                Text(
                                    text = "Pausa padrão: ${activeJob.defaultBreakMinutes}m (${if (activeJob.unpaidBreak) "não paga" else "paga"})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.height(22.dp))

                            if (!isClockedIn) {
                                Button(
                                    onClick = { onClockIn(activeJob) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("clock_in_button")
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Iniciar Turno (Clock In)",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = onToggleBreak,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = if (profile.isOnBreak) BreakAmberContainer else MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = if (profile.isOnBreak) BreakAmber else MaterialTheme.colorScheme.onSurface
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(52.dp)
                                            .testTag("clock_break_button")
                                    ) {
                                        Icon(Icons.Rounded.Coffee, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (profile.isOnBreak) "Voltar" else "Pausa",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }

                                    Button(
                                        onClick = { onClockOutClicked(activeJob) },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = DangerRose,
                                            contentColor = Color(0xFF280609)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(52.dp)
                                            .testTag("clock_out_button")
                                    ) {
                                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Encerrar",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedButton(
                                onClick = onManualEntryClicked,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("clock_manual_entry_button")
                            ) {
                                Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Registrar turno manualmente")
                            }
                        }
                    }
                }
            }

            // AI Roster OCR Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DocumentScanner,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Ler Escala do Restaurante (OCR)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Buscando turnos para: ${profile.workerName.ifBlank { "Defina seu nome" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Text(
                            text = "Envie uma foto da escala impressa ou da tela. O app localiza seu nome automaticamente e extrai apenas os seus horários.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onScanRosterClicked,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("scan_roster_ocr_button")
                        ) {
                            Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Enviar foto da escala")
                        }
                    }
                }
            }

            // Recent shifts preview
            if (recentShifts.isNotEmpty()) {
                item {
                    Text(
                        text = "Últimos turnos registrados",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(recentShifts.take(3).size) { index ->
                    val shift = recentShifts[index]
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${shift.dateIso} • ${shift.jobName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${shift.startTime} - ${shift.endTime}  •  Pausa ${shift.breakMinutes}m  •  Pagas ${ShiftTimeUtils.formatDurationMinutes(shift.paidMinutes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = ShiftTimeUtils.formatCurrency(shift.totalPay, profile.currencySymbol),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = EmeraldMint,
                                    fontFamily = JetBrainsMonoFamily
                                )
                                if (shift.tips > 0.0) {
                                    Text(
                                        text = "+${ShiftTimeUtils.formatCurrency(shift.tips, profile.currencySymbol)} tips",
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
}
