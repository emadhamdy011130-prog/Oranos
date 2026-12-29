package com.oranos.app.ui.projects

import android.app.Application
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.oranos.app.reminders.Reminders
import com.oranos.app.ui.components.EmptyState
import com.oranos.app.ui.components.OranosCard
import com.oranos.app.ui.components.SectionTitle
import com.oranos.app.ui.components.TaskRow
import com.oranos.app.ui.tasks.TaskEditorSheet
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ProjectsViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as OranosApp).container

    val projects = c.projectRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val tasks = c.taskRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun saveProject(name: String, description: String) {
        viewModelScope.launch {
            c.projectRepository.save(ProjectEntity(name = name.trim(), description = description.trim()))
        }
    }

    fun deleteProject(project: ProjectEntity) {
        viewModelScope.launch { c.projectRepository.delete(project) }
    }

    fun saveTask(task: TaskEntity) {
        viewModelScope.launch {
            val id = c.taskRepository.save(task)
            val saved = task.copy(id = if (task.id == 0L) id else task.id)
            val context = getApplication<Application>()
            if (saved.remind && saved.dueAt != null && !saved.done) {
                Reminders.schedule(context, saved)
            } else {
                Reminders.cancel(context, saved.id)
            }
        }
    }

    fun toggleTask(task: TaskEntity) {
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

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch {
            Reminders.cancel(getApplication(), task.id)
            c.taskRepository.delete(task)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectsScreen(
    container: AppContainer,
    onOpenProject: (Long) -> Unit,
    vm: ProjectsViewModel = viewModel()
) {
    val projects by vm.projects.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    var showNewDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.projects_title)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(imageVector = Icons.Rounded.Add, contentDescription = stringResource(R.string.project_new))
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
            if (projects.isEmpty()) {
                item {
                    EmptyState(icon = Icons.Rounded.FolderOpen, text = stringResource(R.string.empty_projects))
                }
            } else {
                items(projects.size) { index ->
                    val project = projects[index]
                    val projectTasks = tasks.filter { it.projectId == project.id }
                    val done = projectTasks.count { it.done }
                    val fraction = if (projectTasks.isEmpty()) 0f else done.toFloat() / projectTasks.size

                    OranosCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onOpenProject(project.id) }
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = project.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (project.description.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = project.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(12.dp))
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
                                text = "$done / ${projectTasks.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewDialog) {
        NewProjectDialog(
            onDismiss = { showNewDialog = false },
            onSave = { name, desc ->
                vm.saveProject(name, desc)
                showNewDialog = false
            }
        )
    }
}

@Composable
private fun NewProjectDialog(onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResource(R.string.project_new)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.project_name_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.project_desc_hint)) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, description) },
                enabled = name.isNotBlank(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(stringResource(R.string.add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectDetailScreen(
    container: AppContainer,
    projectId: Long,
    onBack: () -> Unit,
    vm: ProjectsViewModel = viewModel()
) {
    val projects by vm.projects.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val project = projects.firstOrNull { it.id == projectId }
    val projectTasks = tasks.filter { it.projectId == projectId }

    var editorOpen by remember { mutableStateOf(false) }
    var editorTask by remember { mutableStateOf<TaskEntity?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = project?.name ?: stringResource(R.string.projects_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                actions = {
                    if (project != null) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = stringResource(R.string.delete)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (project == null) {
                item { EmptyState(icon = Icons.Rounded.FolderOpen, text = stringResource(R.string.empty_projects)) }
            } else {
                if (project.description.isNotBlank()) {
                    item {
                        OranosCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = project.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                item {
                    val done = projectTasks.count { it.done }
                    val fraction = if (projectTasks.isEmpty()) 0f else done.toFloat() / projectTasks.size
                    OranosCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.project_progress),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${(fraction * 100).toInt()}%",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(5.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }
                item {
                    SectionTitle(
                        text = stringResource(R.string.project_tasks),
                        trailing = {
                            Text(
                                text = "${projectTasks.count { it.done }} / ${projectTasks.size}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    )
                }
                if (projectTasks.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Rounded.FolderOpen,
                            text = stringResource(R.string.project_empty_tasks)
                        )
                    }
                } else {
                    items(projectTasks.size) { index ->
                        val task = projectTasks[index]
                        TaskRow(
                            task = task,
                            onToggle = { vm.toggleTask(task) },
                            onClick = {
                                editorTask = task
                                editorOpen = true
                            }
                        )
                    }
                }
            }
        }
    }

    if (editorOpen) {
        TaskEditorSheet(
            task = editorTask,
            projects = projects,
            defaultProjectId = projectId,
            onDismiss = { editorOpen = false },
            onSave = { task ->
                vm.saveTask(task)
                editorOpen = false
            },
            onDelete = { task ->
                vm.deleteTask(task)
                editorOpen = false
            }
        )
    }

    if (confirmDelete && project != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.delete)) },
            text = { Text(project.name) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        vm.deleteProject(project)
                        onBack()
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}
