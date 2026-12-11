package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Job
import com.example.data.model.Shift
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.ShiftTimeUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JobsScreen(
    jobs: List<Job>,
    shifts: List<Shift>,
    currencySymbol: String,
    language: String = "pt",
    onAddJob: () -> Unit,
    onEditJob: (Job) -> Unit,
    onDeleteJob: (Job) -> Unit
) {
    val strings = AppStrings.get(language)

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddJob,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("add_job_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = strings.btnAddJob)
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            if (jobs.isEmpty()) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WorkOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = strings.noJobsTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.noJobsSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = onAddJob,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("empty_add_job_button")
                    ) {
                        Text(strings.btnAddFirstJob)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(jobs, key = { it.id }) { job ->
                        val jobShifts = shifts.filter { it.jobId == job.id }
                        val totalHoursMin = jobShifts.sumOf { it.paidMinutes }
                        val totalEarned = jobShifts.sumOf { it.totalPay }
                        val specialRates = job.getSpecialDayRates()

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(Color(job.colorHex)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = job.initials,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = job.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        val breakStatus = if (job.unpaidBreak) strings.unpaidBreakLabel else strings.paidBreakLabel
                                        val breakFormatted = String.format(strings.breakMinLabel, job.defaultBreakMinutes)
                                        Text(
                                            text = "${ShiftTimeUtils.formatCurrency(job.hourlyRate, currencySymbol)}/h  •  $breakFormatted ($breakStatus)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onEditJob(job) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = strings.editJob,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeleteJob(job) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = strings.deleteJob,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }

                                // Show special day rates pill badges (e.g. Sunday pay / Saturday pay)
                                if (specialRates.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        specialRates.forEach { (dayKey, dayRate) ->
                                            val isSunday = dayKey.equals("SUNDAY", ignoreCase = true)
                                            val label = when (dayKey.uppercase()) {
                                                "SUNDAY" -> strings.daySunShort
                                                "SATURDAY" -> strings.daySatShort
                                                "FRIDAY" -> strings.dayFriShort
                                                "THURSDAY" -> strings.dayThuShort
                                                "WEDNESDAY" -> strings.dayWedShort
                                                "TUESDAY" -> strings.dayTueShort
                                                "MONDAY" -> strings.dayMonShort
                                                else -> dayKey.take(3)
                                            }

                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (isSunday) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                                else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Star,
                                                        contentDescription = null,
                                                        tint = if (isSunday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = "$label: ${ShiftTimeUtils.formatCurrency(dayRate, currencySymbol)}/h",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Medium,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = String.format(strings.shiftsCount, jobShifts.size),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = ShiftTimeUtils.formatDurationMinutes(totalHoursMin),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontFamily = JetBrainsMonoFamily
                                    )
                                    Text(
                                        text = ShiftTimeUtils.formatCurrency(totalEarned, currencySymbol),
                                        style = MaterialTheme.typography.labelLarge,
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
    }
}
