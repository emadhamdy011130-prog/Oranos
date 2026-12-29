package com.oranos.app.ui.tasks

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oranos.app.R
import com.oranos.app.data.local.ProjectEntity
import com.oranos.app.data.local.TaskEntity
import com.oranos.app.ui.components.formatDateTime
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

private fun pickDueDate(context: Context, current: Long?, onPicked: (Long) -> Unit) {
    val zone = ZoneId.systemDefault()
    val init = current?.let {
        Instant.ofEpochMilli(it).atZone(zone).toLocalDateTime()
    } ?: LocalDateTime.now().plusHours(1)
    DatePickerDialog(
        context,
        { _, year, month, day ->
            TimePickerDialog(
                context,
                { _, hour, minute ->
                    val millis = LocalDateTime.of(year, month + 1, day, hour, minute)
                        .atZone(zone).toInstant().toEpochMilli()
                    onPicked(millis)
                },
                init.hour,
                init.minute,
                true
            ).show()
        },
        init.year,
        init.monthValue - 1,
        init.dayOfMonth
    ).show()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorSheet(
    task: TaskEntity?,
    projects: List<ProjectEntity>,
    onDismiss: () -> Unit,
    onSave: (TaskEntity) -> Unit,
    onDelete: ((TaskEntity) -> Unit)? = null,
    defaultProjectId: Long? = null
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember { mutableStateOf(task?.title ?: "") }
    var details by remember { mutableStateOf(task?.details ?: "") }
    var priority by remember { mutableIntStateOf(task?.priority ?: 1) }
    var dueAt by remember { mutableStateOf(task?.dueAt) }
    var remind by remember { mutableStateOf(task?.remind ?: false) }
    var projectId by remember { mutableStateOf(task?.projectId ?: defaultProjectId) }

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(if (task == null) R.string.task_new else R.string.task_edit),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.task_title_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = details,
                onValueChange = { details = it },
                label = { Text(stringResource(R.string.task_details_hint)) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 90.dp)
            )

            Text(
                text = stringResource(R.string.task_priority),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    0 to R.string.priority_low,
                    1 to R.string.priority_medium,
                    2 to R.string.priority_high
                ).forEach { (value, labelRes) ->
                    FilterChip(
                        selected = priority == value,
                        onClick = { priority = value },
                        label = { Text(stringResource(labelRes)) }
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { pickDueDate(context, dueAt) { dueAt = it } },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = dueAt?.let { formatDateTime(it) } ?: stringResource(R.string.task_no_due),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (dueAt != null) {
                    IconButton(onClick = {
                        dueAt = null
                        remind = false
                    }) {
                        Icon(imageVector = Icons.Rounded.Close, contentDescription = null)
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.task_reminder_on),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = remind,
                    onCheckedChange = { remind = it },
                    enabled = dueAt != null
                )
            }

            if (projects.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.task_project),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = projectId == null,
                        onClick = { projectId = null },
                        label = { Text(stringResource(R.string.no_project)) }
                    )
                    projects.forEach { project ->
                        FilterChip(
                            selected = projectId == project.id,
                            onClick = { projectId = project.id },
                            label = { Text(project.name) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (task != null && onDelete != null) {
                    OutlinedButton(
                        onClick = { onDelete(task) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Button(
                    onClick = {
                        val base = task ?: TaskEntity(title = "")
                        onSave(
                            base.copy(
                                title = title.trim(),
                                details = details.trim(),
                                priority = priority,
                                dueAt = dueAt,
                                remind = remind && dueAt != null,
                                projectId = projectId
                            )
                        )
                    },
                    enabled = title.isNotBlank(),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.save))
                }
            }
        }
    }
}
