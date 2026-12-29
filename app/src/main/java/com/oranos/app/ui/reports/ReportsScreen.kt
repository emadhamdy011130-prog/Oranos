package com.oranos.app.ui.reports

import android.app.Application
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.oranos.app.AppContainer
import com.oranos.app.OranosApp
import com.oranos.app.R
import com.oranos.app.ui.components.OranosCard
import com.oranos.app.ui.components.SectionTitle
import com.oranos.app.ui.finance.formatMoney
import com.oranos.app.ui.habits.habitStreak
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.ZoneId

class ReportsViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as OranosApp).container

    val tasks = c.taskRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val projects = c.projectRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val habits = c.habitRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val logs = c.habitRepository.observeLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val transactions = c.financeRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val notes = c.noteRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    vm: ReportsViewModel = viewModel()
) {
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val projects by vm.projects.collectAsStateWithLifecycle()
    val habits by vm.habits.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()

    var monthly by remember { mutableStateOf(false) }

    val zone = ZoneId.systemDefault()
    val today = LocalDate.now()
    val startDate = if (monthly) today.withDayOfMonth(1) else today.minusDays(6)
    val startMillis = startDate.atStartOfDay(zone).toInstant().toEpochMilli()
    val endMillis = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

    val tasksDone = tasks.count { it.done && it.completedAt != null && it.completedAt in startMillis until endMillis }
    val tasksCreated = tasks.count { it.createdAt in startMillis until endMillis }

    val periodLogs = logs.filter { it.date >= startDate.toEpochDay() && it.date <= today.toEpochDay() }
    val todayEpoch = today.toEpochDay()
    val bestStreak = habits.maxOfOrNull { habit ->
        habitStreak(
            logs.filter { it.habitId == habit.id }.map { it.date }.toSet(),
            todayEpoch
        )
    } ?: 0
    val periodDays = if (monthly) today.dayOfMonth else 7
    val possible = (habits.size * periodDays).coerceAtLeast(1)
    val habitRate = if (habits.isEmpty()) 0 else (periodLogs.size * 100 / possible).coerceAtMost(100)

    val periodTx = transactions.filter { it.date in startMillis until endMillis }
    val income = periodTx.filter { it.type == "income" }.sumOf { it.amount }
    val expense = periodTx.filter { it.type == "expense" }.sumOf { it.amount }
    val notesUpdated = notes.count { it.updatedAt in startMillis until endMillis }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.reports_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !monthly,
                        onClick = { monthly = false },
                        label = { Text(stringResource(R.string.reports_week)) }
                    )
                    FilterChip(
                        selected = monthly,
                        onClick = { monthly = true },
                        label = { Text(stringResource(R.string.reports_month)) }
                    )
                }
            }

            item {
                SectionTitle(text = stringResource(R.string.reports_tasks))
                Spacer(Modifier.height(8.dp))
                ReportCard {
                    ReportRow(stringResource(R.string.reports_tasks_done), tasksDone.toString())
                    ReportRow(stringResource(R.string.reports_tasks_created), tasksCreated.toString())
                    ReportRow(stringResource(R.string.stat_open_tasks), tasks.count { !it.done }.toString())
                }
            }

            item {
                SectionTitle(text = stringResource(R.string.reports_habits))
                Spacer(Modifier.height(8.dp))
                ReportCard {
                    ReportRow(stringResource(R.string.reports_habits_done), periodLogs.size.toString())
                    ReportRow(stringResource(R.string.reports_habits_rate), "$habitRate%")
                    ReportRow(stringResource(R.string.reports_best_streak), stringResource(R.string.habit_streak_days, bestStreak))
                }
            }

            item {
                SectionTitle(text = stringResource(R.string.reports_finance))
                Spacer(Modifier.height(8.dp))
                ReportCard {
                    ReportRow(stringResource(R.string.reports_income), formatMoney(income))
                    ReportRow(stringResource(R.string.reports_expense), formatMoney(expense))
                    ReportRow(
                        stringResource(R.string.reports_net),
                        formatMoney(income - expense),
                        highlight = true
                    )
                }
            }

            item {
                SectionTitle(text = stringResource(R.string.reports_notes))
                Spacer(Modifier.height(8.dp))
                ReportCard {
                    ReportRow(stringResource(R.string.reports_notes_updated), notesUpdated.toString())
                    ReportRow(stringResource(R.string.stat_notes), notes.size.toString())
                }
            }

            if (projects.isNotEmpty()) {
                item {
                    SectionTitle(text = stringResource(R.string.reports_projects))
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        projects.forEach { project ->
                            val projectTasks = tasks.filter { it.projectId == project.id }
                            val done = projectTasks.count { it.done }
                            val fraction = if (projectTasks.isEmpty()) 0f else done.toFloat() / projectTasks.size
                            OranosCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = project.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "$done / ${projectTasks.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    LinearProgressIndicator(
                                        progress = { fraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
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

@Composable
private fun ReportCard(content: @Composable ColumnScope.() -> Unit) {
    OranosCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
private fun ReportRow(label: String, value: String, highlight: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}
