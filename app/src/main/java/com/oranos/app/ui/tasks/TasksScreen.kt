package com.oranos.app.ui.tasks

import android.app.Application
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.oranos.app.AppContainer
import com.oranos.app.OranosApp
import com.oranos.app.R
import com.oranos.app.data.local.TaskEntity
import com.oranos.app.reminders.Reminders
import com.oranos.app.ui.components.EmptyState
import com.oranos.app.ui.components.TaskRow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TasksViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as OranosApp).container

    val tasks = c.taskRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val projects = c.projectRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    var filter by mutableStateOf(0)
        private set

    fun changeFilter(value: Int) {
        filter = value
    }

    fun save(task: TaskEntity) {
        viewModelScope.launch {
            val id = c.taskRepository.save(task)
            val saved = task.copy(id = if (task.id == 0L) id else task.id)
            val context = getApplication<Application>()
            if (saved.remind && saved.dueAt != null && !saved.done) {
                Reminders.schedule(context, saved)
            } else {
                Reminders.cancel(context, saved.id)
            }
            Reminders.createChannel(context)
        }
    }

    fun toggle(task: TaskEntity) {
        viewModelScope.launch {
            val nowDone = !task.done
            c.taskRepository.setDone(task.id, nowDone)
            val context = getApplication<Application>()
            if (nowDone) {
                Reminders.cancel(context, task.id)
            } else if (task.remind && task.dueAt != null) {
                Reminders.schedule(context, task.copy(done = false))
            }
        }
    }

    fun delete(task: TaskEntity) {
        viewModelScope.launch {
            Reminders.cancel(getApplication(), task.id)
            c.taskRepository.delete(task)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(
    container: AppContainer,
    vm: TasksViewModel = viewModel()
) {
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val projects by vm.projects.collectAsStateWithLifecycle()

    var editorOpen by remember { mutableStateOf(false) }
    var editorTask by remember { mutableStateOf<TaskEntity?>(null) }

    val filtered = when (vm.filter) {
        1 -> tasks.filter { !it.done }
        2 -> tasks.filter { it.done }
        else -> tasks
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tasks_title)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editorTask = null
                    editorOpen = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(imageVector = Icons.Rounded.Add, contentDescription = stringResource(R.string.task_new))
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(R.string.filter_all, R.string.filter_active, R.string.filter_done)
                        .forEachIndexed { index, labelRes ->
                            FilterChip(
                                selected = vm.filter == index,
                                onClick = { vm.changeFilter(index) },
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyState(icon = Icons.Rounded.TaskAlt, text = stringResource(R.string.empty_tasks))
                }
            } else {
                items(filtered.size) { index ->
                    val task = filtered[index]
                    TaskRow(
                        task = task,
                        onToggle = { vm.toggle(task) },
                        onClick = {
                            editorTask = task
                            editorOpen = true
                        }
                    )
                }
            }
        }
    }

    if (editorOpen) {
        TaskEditorSheet(
            task = editorTask,
            projects = projects,
            onDismiss = { editorOpen = false },
            onSave = { task ->
                vm.save(task)
                editorOpen = false
            },
            onDelete = { task ->
                vm.delete(task)
                editorOpen = false
            }
        )
    }
}
