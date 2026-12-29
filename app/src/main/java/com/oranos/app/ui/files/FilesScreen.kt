package com.oranos.app.ui.files

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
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
import com.oranos.app.data.local.AttachmentEntity
import com.oranos.app.data.local.NoteEntity
import com.oranos.app.data.local.ProjectEntity
import com.oranos.app.ui.components.EmptyState
import com.oranos.app.ui.components.OranosCard
import com.oranos.app.ui.components.formatDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

class FilesViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as OranosApp).container

    val files = c.attachmentRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val projects = c.projectRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val notes = c.noteRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val resolver = getApplication<Application>().contentResolver
            uris.forEach { uri ->
                try {
                    resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: Exception) {
                    // Some providers do not grant persistable access; the file stays usable while granted.
                }
                var name = uri.lastPathSegment ?: "file"
                var size = 0L
                try {
                    resolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                        null,
                        null,
                        null
                    )?.use { cur ->
                        if (cur.moveToFirst()) {
                            val nameIdx = cur.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeIdx = cur.getColumnIndex(OpenableColumns.SIZE)
                            if (nameIdx >= 0) cur.getString(nameIdx)?.let { name = it }
                            if (sizeIdx >= 0 && !cur.isNull(sizeIdx)) size = cur.getLong(sizeIdx)
                        }
                    }
                } catch (_: Exception) {
                }
                val mime = try { resolver.getType(uri) ?: "" } catch (_: Exception) { "" }
                c.attachmentRepository.add(
                    AttachmentEntity(name = name, uri = uri.toString(), mime = mime, size = size)
                )
            }
        }
    }

    fun linkProject(file: AttachmentEntity, projectId: Long?) {
        viewModelScope.launch { c.attachmentRepository.update(file.copy(projectId = projectId)) }
    }

    fun linkNote(file: AttachmentEntity, noteId: Long?) {
        viewModelScope.launch { c.attachmentRepository.update(file.copy(noteId = noteId)) }
    }

    fun delete(file: AttachmentEntity) {
        viewModelScope.launch {
            try {
                getApplication<Application>().contentResolver.releasePersistableUriPermission(
                    Uri.parse(file.uri),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            c.attachmentRepository.delete(file)
        }
    }
}

private fun formatSize(bytes: Long): String = when {
    bytes <= 0 -> ""
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}

private enum class LinkMode { PROJECT, NOTE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesScreen(
    container: AppContainer,
    onBack: () -> Unit,
    vm: FilesViewModel = viewModel()
) {
    val files by vm.files.collectAsStateWithLifecycle()
    val projects by vm.projects.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var linkFile by remember { mutableStateOf<AttachmentEntity?>(null) }
    var linkMode by remember { mutableStateOf(LinkMode.PROJECT) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> vm.addUris(uris) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.files_title)) },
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
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    try {
                        picker.launch(arrayOf("*/*"))
                    } catch (_: Exception) {
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(imageVector = Icons.Rounded.AttachFile, contentDescription = stringResource(R.string.files_add))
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
            if (files.isEmpty()) {
                item {
                    EmptyState(icon = Icons.Rounded.AttachFile, text = stringResource(R.string.files_empty))
                }
            } else {
                items(files.size) { index ->
                    val file = files[index]
                    val project = projects.firstOrNull { it.id == file.projectId }
                    val note = notes.firstOrNull { it.id == file.noteId }
                    FileCard(
                        file = file,
                        projectName = project?.name,
                        noteTitle = note?.title,
                        onOpen = {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(Uri.parse(file.uri), file.mime.ifBlank { "*/*" })
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                Toast.makeText(context, R.string.files_open_failed, Toast.LENGTH_SHORT).show()
                            }
                        },
                        onLinkProject = {
                            linkFile = file
                            linkMode = LinkMode.PROJECT
                        },
                        onLinkNote = {
                            linkFile = file
                            linkMode = LinkMode.NOTE
                        },
                        onDelete = { vm.delete(file) }
                    )
                }
            }
        }
    }

    val target = linkFile
    if (target != null) {
        LinkDialog(
            mode = linkMode,
            projects = projects,
            notes = notes,
            selectedProjectId = target.projectId,
            selectedNoteId = target.noteId,
            onDismiss = { linkFile = null },
            onPickProject = { id ->
                vm.linkProject(target, id)
                linkFile = null
            },
            onPickNote = { id ->
                vm.linkNote(target, id)
                linkFile = null
            }
        )
    }
}

@Composable
private fun FileCard(
    file: AttachmentEntity,
    projectName: String?,
    noteTitle: String?,
    onOpen: () -> Unit,
    onLinkProject: () -> Unit,
    onLinkNote: () -> Unit,
    onDelete: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    val icon = when {
        file.mime.startsWith("image/") -> Icons.Rounded.Image
        file.mime.startsWith("text/") || file.mime.contains("pdf") || file.mime.contains("word") -> Icons.Rounded.Description
        else -> Icons.Rounded.InsertDriveFile
    }
    OranosCard(modifier = Modifier.fillMaxWidth(), onClick = onOpen) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = listOfNotNull(formatSize(file.size).ifBlank { null }, formatDate(file.createdAt))
                    .joinToString(" · ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (projectName != null) {
                    Text(
                        text = stringResource(R.string.files_linked_project, projectName),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (noteTitle != null) {
                    Text(
                        text = stringResource(R.string.files_linked_note, noteTitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.files_open)) },
                        onClick = {
                            menu = false
                            onOpen()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.files_link_project)) },
                        onClick = {
                            menu = false
                            onLinkProject()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.files_link_note)) },
                        onClick = {
                            menu = false
                            onLinkNote()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                        },
                        onClick = {
                            menu = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun LinkDialog(
    mode: LinkMode,
    projects: List<ProjectEntity>,
    notes: List<NoteEntity>,
    selectedProjectId: Long?,
    selectedNoteId: Long?,
    onDismiss: () -> Unit,
    onPickProject: (Long?) -> Unit,
    onPickNote: (Long?) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                stringResource(
                    if (mode == LinkMode.PROJECT) R.string.files_link_project else R.string.files_link_note
                )
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (mode == LinkMode.PROJECT) {
                    LinkRow(
                        text = stringResource(R.string.files_no_project),
                        selected = selectedProjectId == null,
                        onClick = { onPickProject(null) }
                    )
                    projects.forEach { project ->
                        LinkRow(
                            text = project.name,
                            selected = selectedProjectId == project.id,
                            onClick = { onPickProject(project.id) }
                        )
                    }
                } else {
                    LinkRow(
                        text = stringResource(R.string.files_no_note),
                        selected = selectedNoteId == null,
                        onClick = { onPickNote(null) }
                    )
                    notes.forEach { note ->
                        LinkRow(
                            text = note.title,
                            selected = selectedNoteId == note.id,
                            onClick = { onPickNote(note.id) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun LinkRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
