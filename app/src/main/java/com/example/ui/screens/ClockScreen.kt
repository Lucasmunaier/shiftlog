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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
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
import androidx.compose.runtime.remember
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
import com.example.ui.i18n.AppStrings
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
    language: String = "pt",
    onSelectJobClicked: () -> Unit,
    onCreateFirstJob: () -> Unit,
    onClockIn: (Job) -> Unit,
    onToggleBreak: () -> Unit,
    onClockOutClicked: (Job) -> Unit,
    onManualEntryClicked: () -> Unit,
    onScanRosterClicked: () -> Unit
) {
    val strings = AppStrings.get(language)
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

    val todayIso = remember { ShiftTimeUtils.todayIso() }
    val effectiveRate = activeJob?.getRateForDate(todayIso) ?: activeJob?.hourlyRate ?: 13.50
    val hasSpecialRateToday = activeJob != null && effectiveRate != activeJob.hourlyRate

    val estimatedEarnings = if (isClockedIn && activeJob != null) {
        (paidMillis / 3_600_000.0) * effectiveRate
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
                                text = strings.noJobsTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = strings.noJobsSubtitle,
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
                                Text(strings.btnAddFirstJob)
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
                                    text = "${ShiftTimeUtils.formatCurrency(effectiveRate, profile.currencySymbol)}/h",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldMint,
                                    fontFamily = JetBrainsMonoFamily
                                )
                                if (hasSpecialRateToday) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            // Banner for Sunday special rate or special day rate
                            if (hasSpecialRateToday) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                ) {
                                    Text(
                                        text = strings.sundayPremiumActive,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(20.dp))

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
                                        text = if (profile.isOnBreak) strings.statusOnBreak else strings.statusWorking,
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
                                val breakStatus = if (activeJob.unpaidBreak) strings.unpaidBreakLabel else strings.paidBreakLabel
                                val breakFormatted = String.format(strings.breakMinLabel, activeJob.defaultBreakMinutes)
                                Text(
                                    text = "$breakFormatted ($breakStatus)",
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
                                        text = strings.btnClockIn,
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
                                            text = if (profile.isOnBreak) strings.btnEndBreak else strings.btnStartBreak,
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
                                            text = strings.btnClockOut,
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
                                Text(strings.btnManualShift)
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
                                    text = strings.scanRoster,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = String.format(strings.rosterWorkerLabel, profile.workerName),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Button(
                            onClick = onScanRosterClicked,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("clock_scan_roster_button")
                        ) {
                            Text(strings.btnScanRoster)
                        }
                    }
                }
            }

            // Recent Shifts
            item {
                Text(
                    text = strings.recentShiftsTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (recentShifts.isEmpty()) {
                item {
                    Text(
                        text = strings.noRecentShifts,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(recentShifts.take(6), key = { it.id }) { shift ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "${ShiftTimeUtils.formatDateWithWeekday(shift.dateIso, language)}  •  ${shift.jobName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${shift.startTime} – ${shift.endTime}  •  ${ShiftTimeUtils.formatDurationMinutes(shift.paidMinutes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontFamily = JetBrainsMonoFamily
                                )
                            }
                            Text(
                                text = ShiftTimeUtils.formatCurrency(shift.totalPay, profile.currencySymbol),
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldMint,
                                fontFamily = JetBrainsMonoFamily
                            )
                        }
                    }
                }
            }
        }
    }
}
