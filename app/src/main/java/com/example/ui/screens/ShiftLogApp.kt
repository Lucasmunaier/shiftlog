package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.Job
import com.example.data.model.Shift
import com.example.data.model.UserProfile
import com.example.ui.DataState
import com.example.ui.MainTab
import com.example.ui.ShiftViewModel
import com.example.ui.i18n.AppStrings
import com.example.util.ShiftTimeUtils

@Composable
fun ShiftLogApp(
    viewModel: ShiftViewModel,
    userEmail: String?,
    fallbackName: String,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val jobsState by viewModel.jobsState.collectAsStateWithLifecycle()
    val shiftsState by viewModel.shiftsState.collectAsStateWithLifecycle()

    val selectedMonth by viewModel.selectedMonth.collectAsStateWithLifecycle()
    val selectedJobFilterId by viewModel.selectedJobFilterId.collectAsStateWithLifecycle()
    val calendarGridMode by viewModel.calendarGridMode.collectAsStateWithLifecycle()
    val darkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val nowMillis by viewModel.nowMillis.collectAsStateWithLifecycle()
    val ocrState by viewModel.ocrState.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        actionMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    when (val pState = profileState) {
        is DataState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return
        }

        is DataState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = pState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            return
        }

        is DataState.Success -> {
            val profile = pState.data ?: UserProfile(workerName = fallbackName)
            val effectiveLanguage = profile.language.ifBlank { language }
            val strings = AppStrings.get(effectiveLanguage)

            if (!profile.profileSetupComplete) {
                WorkerSetupScreen(
                    initialWorkerName = profile.workerName.ifBlank { fallbackName },
                    onCompleteSetup = { name, currency, jobName, rate, breakMin, lang ->
                        viewModel.completeOnboarding(name, currency, jobName, rate, breakMin, lang)
                    }
                )
                return
            }

            val jobs = (jobsState as? DataState.Success)?.data.orEmpty()
            val allShifts = (shiftsState as? DataState.Success)?.data.orEmpty()
            val selectedJob = jobs.firstOrNull { it.id == selectedJobFilterId }
                ?: jobs.firstOrNull { it.id == profile.defaultJobId }
                ?: jobs.firstOrNull()

            val filteredShifts = remember(allShifts, selectedJobFilterId) {
                if (selectedJobFilterId == null) allShifts
                else allShifts.filter { it.jobId == selectedJobFilterId }
            }
            val monthPrefix = selectedMonth.toIsoPrefix()
            val shiftsForMonth = remember(filteredShifts, monthPrefix) {
                filteredShifts.filter { it.dateIso.startsWith(monthPrefix) }
            }

            var editingJob by remember { mutableStateOf<Job?>(null) }
            var showJobEditor by remember { mutableStateOf(false) }

            var editingShift by remember { mutableStateOf<Shift?>(null) }
            var shiftEditorDateIso by remember { mutableStateOf(ShiftTimeUtils.todayIso()) }
            var showShiftEditor by remember { mutableStateOf(false) }

            var clockOutJob by remember { mutableStateOf<Job?>(null) }
            var showRosterScanner by remember { mutableStateOf(false) }

            var showJobDropdown by remember { mutableStateOf(false) }
            var showMoreMenu by remember { mutableStateOf(false) }

            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentDestination = backStackEntry?.destination

            fun navigateToTab(tab: MainTab) {
                navController.navigate(tab.route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 640.dp

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Job Switcher matching HoursLog screenshot ("CO Coqbul v")
                            val badgeInitials = selectedJob?.initials ?: "ALL"
                            val badgeName = if (selectedJobFilterId == null && jobs.size > 1) {
                                "${strings.allJobs} (${jobs.size})"
                            } else {
                                selectedJob?.name ?: strings.noJob
                            }
                            val badgeColor = selectedJob?.let { Color(it.colorHex) }
                                ?: MaterialTheme.colorScheme.primary

                            Box {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { showJobDropdown = true }
                                        .padding(vertical = 4.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                            .background(badgeColor.copy(alpha = 0.22f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = badgeInitials,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = badgeName,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = strings.allJobs,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                DropdownMenu(
                                    expanded = showJobDropdown,
                                    onDismissRequest = { showJobDropdown = false }
                                ) {
                                    if (jobs.size > 1) {
                                        DropdownMenuItem(
                                            text = { Text(strings.allJobs) },
                                            onClick = {
                                                viewModel.setJobFilter(null)
                                                showJobDropdown = false
                                            }
                                        )
                                    }
                                    jobs.forEach { job ->
                                        DropdownMenuItem(
                                            text = {
                                                Text("${job.initials} • ${job.name} (${ShiftTimeUtils.formatCurrency(job.hourlyRate, profile.currencySymbol)}/h)")
                                            },
                                            onClick = {
                                                viewModel.setJobFilter(job.id)
                                                showJobDropdown = false
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(strings.addNewJob) },
                                        onClick = {
                                            showJobDropdown = false
                                            editingJob = null
                                            showJobEditor = true
                                        }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            IconButton(
                                onClick = { showRosterScanner = true },
                                modifier = Modifier.testTag("topbar_ocr_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DocumentScanner,
                                    contentDescription = strings.scanRoster,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }

                            Box {
                                IconButton(onClick = { showMoreMenu = true }) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = "Menu",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                DropdownMenu(
                                    expanded = showMoreMenu,
                                    onDismissRequest = { showMoreMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(String.format(strings.rosterWorkerLabel, profile.workerName)) },
                                        onClick = {
                                            showMoreMenu = false
                                            navigateToTab(MainTab.SETTINGS)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.exportPdfSpreadsheet) },
                                        onClick = {
                                            showMoreMenu = false
                                            navigateToTab(MainTab.REPORT)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.signOut) },
                                        onClick = {
                                            showMoreMenu = false
                                            onSignOut()
                                        }
                                    )
                                }
                            }
                        }
                    },
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.navigationBarsPadding()
                            ) {
                                MainTab.entries.forEach { tab ->
                                    val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                                    val tabText = when (tab) {
                                        MainTab.CLOCK -> strings.tabClock
                                        MainTab.JOBS -> strings.tabJobs
                                        MainTab.CALENDAR -> strings.tabCalendar
                                        MainTab.REPORT -> strings.tabReport
                                        MainTab.SETTINGS -> strings.tabSettings
                                    }
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateToTab(tab) },
                                        icon = {
                                            Icon(
                                                imageVector = tabIcon(tab, selected),
                                                contentDescription = tabText
                                            )
                                        },
                                        label = { Text(tabText) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag("nav_tab_${tab.route}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                MainTab.entries.forEach { tab ->
                                    val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                                    val tabText = when (tab) {
                                        MainTab.CLOCK -> strings.tabClock
                                        MainTab.JOBS -> strings.tabJobs
                                        MainTab.CALENDAR -> strings.tabCalendar
                                        MainTab.REPORT -> strings.tabReport
                                        MainTab.SETTINGS -> strings.tabSettings
                                    }
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateToTab(tab) },
                                        icon = {
                                            Icon(
                                                imageVector = tabIcon(tab, selected),
                                                contentDescription = tabText
                                            )
                                        },
                                        label = { Text(tabText) }
                                    )
                                }
                            }
                        }

                        NavHost(
                            navController = navController,
                            startDestination = MainTab.CALENDAR.route,
                            modifier = Modifier.weight(1f)
                        ) {
                            composable(MainTab.CLOCK.route) {
                                ClockScreen(
                                    profile = profile,
                                    jobs = jobs,
                                    selectedJob = selectedJob,
                                    recentShifts = filteredShifts,
                                    nowMillis = nowMillis,
                                    language = effectiveLanguage,
                                    onSelectJobClicked = { showJobDropdown = true },
                                    onCreateFirstJob = {
                                        editingJob = null
                                        showJobEditor = true
                                    },
                                    onClockIn = { job -> viewModel.clockIn(job) },
                                    onToggleBreak = { viewModel.toggleBreak(profile) },
                                    onClockOutClicked = { job -> clockOutJob = job },
                                    onManualEntryClicked = {
                                        if (jobs.isEmpty()) {
                                            editingJob = null
                                            showJobEditor = true
                                        } else {
                                            editingShift = null
                                            shiftEditorDateIso = ShiftTimeUtils.todayIso()
                                            showShiftEditor = true
                                        }
                                    },
                                    onScanRosterClicked = { showRosterScanner = true }
                                )
                            }

                            composable(MainTab.JOBS.route) {
                                JobsScreen(
                                    jobs = jobs,
                                    shifts = allShifts,
                                    currencySymbol = profile.currencySymbol,
                                    language = effectiveLanguage,
                                    onAddJob = {
                                        editingJob = null
                                        showJobEditor = true
                                    },
                                    onEditJob = { job ->
                                        editingJob = job
                                        showJobEditor = true
                                    },
                                    onDeleteJob = { job -> viewModel.deleteJob(job.id) }
                                )
                            }

                            composable(MainTab.CALENDAR.route) {
                                CalendarScreen(
                                    selectedMonth = selectedMonth,
                                    shiftsForMonth = shiftsForMonth,
                                    currencySymbol = profile.currencySymbol,
                                    isGridMode = calendarGridMode,
                                    language = effectiveLanguage,
                                    onToggleGridMode = { viewModel.toggleCalendarGridMode() },
                                    onPreviousMonth = { viewModel.previousMonth() },
                                    onNextMonth = { viewModel.nextMonth() },
                                    onAddShiftForDate = { dateIso ->
                                        if (jobs.isEmpty()) {
                                            editingJob = null
                                            showJobEditor = true
                                        } else {
                                            editingShift = null
                                            shiftEditorDateIso = dateIso
                                            showShiftEditor = true
                                        }
                                    },
                                    onEditShift = { shift ->
                                        editingShift = shift
                                        shiftEditorDateIso = shift.dateIso
                                        showShiftEditor = true
                                    }
                                )
                            }

                            composable(MainTab.REPORT.route) {
                                ReportScreen(
                                    workerName = profile.workerName,
                                    selectedMonth = selectedMonth,
                                    allShifts = filteredShifts,
                                    shiftsForMonth = shiftsForMonth,
                                    currencyCode = profile.currencyCode,
                                    currencySymbol = profile.currencySymbol,
                                    language = effectiveLanguage,
                                    onPreviousMonth = { viewModel.previousMonth() },
                                    onNextMonth = { viewModel.nextMonth() },
                                    onExportFeedback = { msg ->
                                        viewModel.showMessage(msg)
                                    }
                                )
                            }

                            composable(MainTab.SETTINGS.route) {
                                SettingsScreen(
                                    profile = profile,
                                    userEmail = userEmail,
                                    darkTheme = darkTheme,
                                    onSaveWorkerName = { name -> viewModel.updateWorkerName(name) },
                                    onSelectCurrency = { currency -> viewModel.updateCurrency(currency) },
                                    onSelectLanguage = { lang -> viewModel.updateLanguage(lang) },
                                    onToggleDarkTheme = { enabled -> viewModel.setDarkTheme(enabled) },
                                    onSignOut = onSignOut
                                )
                            }
                        }
                    }
                }
            }

            if (showJobEditor) {
                JobEditorDialog(
                    initialJob = editingJob,
                    currencySymbol = profile.currencySymbol,
                    language = effectiveLanguage,
                    onDismiss = { showJobEditor = false },
                    onSave = { id, name, rate, brk, unpaid, color, dayRates ->
                        viewModel.addOrUpdateJob(id, name, rate, brk, unpaid, color, dayRates)
                        showJobEditor = false
                    }
                )
            }

            if (showShiftEditor && jobs.isNotEmpty()) {
                ShiftEditorSheet(
                    jobs = jobs,
                    initialShift = editingShift,
                    initialDateIso = shiftEditorDateIso,
                    defaultJob = selectedJob,
                    currencySymbol = profile.currencySymbol,
                    language = effectiveLanguage,
                    onDismiss = { showShiftEditor = false },
                    onSave = { existingId, job, dateIso, start, end, brk, unpaid, rate, tips, notes ->
                        viewModel.saveShift(existingId, job, dateIso, start, end, brk, unpaid, rate, tips, notes)
                        showShiftEditor = false
                    },
                    onDelete = { shiftId ->
                        viewModel.deleteShift(shiftId)
                        showShiftEditor = false
                    }
                )
            }

            clockOutJob?.let { job ->
                ClockOutDialog(
                    job = job,
                    currencySymbol = profile.currencySymbol,
                    language = effectiveLanguage,
                    onDismiss = { clockOutJob = null },
                    onConfirmClockOut = { tips, notes ->
                        viewModel.clockOut(profile, job, tips, notes)
                        clockOutJob = null
                    }
                )
            }

            if (showRosterScanner) {
                RosterScannerSheet(
                    workerName = profile.workerName,
                    jobs = jobs,
                    defaultJob = selectedJob,
                    ocrState = ocrState,
                    onDismiss = {
                        showRosterScanner = false
                    },
                    onScanImage = { uri, queryName, defaultBreak ->
                        viewModel.scanRosterImage(context, uri, queryName, defaultBreak)
                    },
                    onToggleShift = { tempId -> viewModel.toggleOcrShiftSelection(tempId) },
                    onUpdateShift = { item -> viewModel.updateOcrShiftItem(item) },
                    onConfirmImport = { job ->
                        viewModel.importConfirmedOcrShifts(job) {
                            showRosterScanner = false
                        }
                    },
                    onResetScan = { viewModel.resetOcrState() }
                )
            }
        }
    }
}

private fun tabIcon(tab: MainTab, selected: Boolean) = when (tab) {
    MainTab.CLOCK -> if (selected) Icons.Filled.Schedule else Icons.Outlined.Schedule
    MainTab.JOBS -> if (selected) Icons.Filled.Work else Icons.Outlined.WorkOutline
    MainTab.CALENDAR -> if (selected) Icons.Filled.CalendarMonth else Icons.Outlined.CalendarMonth
    MainTab.REPORT -> if (selected) Icons.Filled.Assessment else Icons.Outlined.Assessment
    MainTab.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
}
