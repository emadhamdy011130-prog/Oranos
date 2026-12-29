package com.oranos.app.ui.dashboard

import android.app.Application
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.oranos.app.AppContainer
import com.oranos.app.OranosApp
import com.oranos.app.R
import com.oranos.app.data.local.ProjectEntity
import com.oranos.app.data.local.TaskEntity
import com.oranos.app.data.settings.AppSettings
import com.oranos.app.ui.components.EmptyState
import com.oranos.app.ui.components.OranosCard
import com.oranos.app.ui.components.SectionTitle
import com.oranos.app.ui.components.TaskRow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Date
import java.util.Locale

class DashboardViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as OranosApp).container

    val tasks = c.taskRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val notes = c.noteRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val projects = c.projectRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val settings = c.settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    fun toggle(task: TaskEntity) {
        viewModelScope.launch { c.taskRepository.setDone(task.id, !task.done) }
    }
}

@Composable
fun DashboardScreen(
    container: AppContainer,
    onOpenTasks: () -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenMemory: () -> Unit,
    onOpenProjects: () -> Unit,
    onNewTask: () -> Unit,
    onNewNote: () -> Unit,
    onOpenProject: (Long) -> Unit,
    onOpenHabits: () -> Unit,
    onOpenFinance: () -> Unit,
    onOpenFiles: () -> Unit,
    onOpenReports: () -> Unit,
    vm: DashboardViewModel = viewModel()
) {
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val projects by vm.projects.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    val open = tasks.filter { !it.done }
    val todayStart = remember { LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() }
    val todayEnd = remember { LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() }
    val dueToday = open.filter { it.dueAt != null && it.dueAt < todayEnd }
    val upcoming = open.filter { it.dueAt != null && it.dueAt >= todayEnd }.sortedBy { it.dueAt }.take(4)

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { Header(assistantName = settings.assistantName) }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(
                        value = dueToday.size.toString(),
                        label = stringResource(R.string.stat_tasks_today),
                        icon = Icons.Rounded.Today,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        value = open.size.toString(),
                        label = stringResource(R.string.stat_open_tasks),
                        icon = Icons.Rounded.TaskAlt,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(
                        value = notes.size.toString(),
                        label = stringResource(R.string.stat_notes),
                        icon = Icons.Rounded.StickyNote2,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        value = projects.size.toString(),
                        label = stringResource(R.string.stat_projects),
                        icon = Icons.Rounded.FolderOpen,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAction(
                        icon = Icons.Rounded.AddTask,
                        label = stringResource(R.string.quick_add_task),
                        onClick = onNewTask,
                        modifier = Modifier.weight(1f)
                    )
                    QuickAction(
                        icon = Icons.Rounded.EditNote,
                        label = stringResource(R.string.quick_new_note),
                        onClick = onNewNote,
                        modifier = Modifier.weight(1f)
                    )
                    QuickAction(
                        icon = Icons.Rounded.AutoAwesome,
                        label = stringResource(R.string.quick_ask_assistant),
                        onClick = onOpenAssistant,
                        modifier = Modifier.weight(1f)
                    )
                    QuickAction(
                        icon = Icons.Rounded.Psychology,
                        label = stringResource(R.string.quick_memory),
                        onClick = onOpenMemory,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAction(
                        icon = Icons.Rounded.Repeat,
                        label = stringResource(R.string.quick_habits),
                        onClick = onOpenHabits,
                        modifier = Modifier.weight(1f)
                    )
                    QuickAction(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        label = stringResource(R.string.quick_finance),
                        onClick = onOpenFinance,
                        modifier = Modifier.weight(1f)
                    )
                    QuickAction(
                        icon = Icons.Rounded.AttachFile,
                        label = stringResource(R.string.quick_files),
                        onClick = onOpenFiles,
                        modifier = Modifier.weight(1f)
                    )
                    QuickAction(
                        icon = Icons.Rounded.BarChart,
                        label = stringResource(R.string.quick_reports),
                        onClick = onOpenReports,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                SectionTitle(
                    text = stringResource(R.string.section_today),
                    trailing = {
                        Text(
                            text = stringResource(R.string.nav_tasks),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenTasks)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                )
            }

            if (dueToday.isEmpty()) {
                item {
                    EmptyState(icon = Icons.Rounded.TaskAlt, text = stringResource(R.string.empty_tasks))
                }
            } else {
                items(dueToday.size) { index ->
                    val task = dueToday[index]
                    TaskRow(
                        task = task,
                        onToggle = { vm.toggle(task) },
                        onClick = onOpenTasks
                    )
                }
            }

            if (upcoming.isNotEmpty()) {
                item { SectionTitle(text = stringResource(R.string.section_upcoming)) }
                items(upcoming.size) { index ->
                    val task = upcoming[index]
                    TaskRow(
                        task = task,
                        onToggle = { vm.toggle(task) },
                        onClick = onOpenTasks
                    )
                }
            }

            item {
                SectionTitle(
                    text = stringResource(R.string.section_projects),
                    trailing = {
                        Text(
                            text = stringResource(R.string.nav_spaces),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenProjects)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                )
            }

            if (projects.isEmpty()) {
                item {
                    EmptyState(icon = Icons.Rounded.FolderOpen, text = stringResource(R.string.empty_projects))
                }
            } else {
                items(projects.size) { index ->
                    val project = projects[index]
                    val projectTasks = tasks.filter { it.projectId == project.id }
                    ProjectPreviewCard(project, projectTasks, onClick = { onOpenProject(project.id) })
                }
            }
        }
    }
}

@Composable
private fun Header(assistantName: String) {
    val hour = remember { LocalTime.now().hour }
    val greetingRes = when {
        hour < 12 -> R.string.greeting_morning
        hour < 18 -> R.string.greeting_evening
        else -> R.string.greeting_night
    }
    val dateText = remember {
        SimpleDateFormat("EEEE، d MMMM", Locale.getDefault()).format(Date())
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(greetingRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = assistantName,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = dateText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.ic_oranos_mark),
                contentDescription = null,
                modifier = Modifier.size(38.dp)
            )
        }
    }
}

@Composable
private fun StatCard(value: String, label: String, icon: ImageVector, modifier: Modifier = Modifier) {
    OranosCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuickAction(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProjectPreviewCard(project: ProjectEntity, tasks: List<TaskEntity>, onClick: () -> Unit) {
    val done = tasks.count { it.done }
    val fraction = if (tasks.isEmpty()) 0f else done.toFloat() / tasks.size
    OranosCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = project.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "$done / ${tasks.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
