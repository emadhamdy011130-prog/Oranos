package com.oranos.app.ui.habits

import android.app.Application
import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Repeat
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
import com.oranos.app.data.local.HabitEntity
import com.oranos.app.data.local.HabitLogEntity
import com.oranos.app.reminders.Reminders
import com.oranos.app.ui.components.EmptyState
import com.oranos.app.ui.components.OranosCard
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

/** Counts consecutive completed days ending today (or yesterday if today is not done yet). */
fun habitStreak(days: Set<Long>, today: Long): Int {
    var day = when {
        today in days -> today
        (today - 1) in days -> today - 1
        else -> return 0
    }
    var count = 0
    while (day in days) {
        count++
        day--
    }
    return count
}

class HabitsViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as OranosApp).container

    val habits = c.habitRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val logs = c.habitRepository.observeLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun save(existing: HabitEntity?, name: String, reminderEnabled: Boolean, minute: Int) {
        viewModelScope.launch {
            val base = existing?.copy(
                name = name,
                reminderEnabled = reminderEnabled,
                reminderMinute = minute
            ) ?: HabitEntity(name = name, reminderEnabled = reminderEnabled, reminderMinute = minute)
            val id = c.habitRepository.save(base)
            val saved = base.copy(id = id)
            if (saved.reminderEnabled) Reminders.scheduleHabit(getApplication(), saved)
            else Reminders.cancelHabit(getApplication(), id)
        }
    }

    fun delete(habit: HabitEntity) {
        viewModelScope.launch {
            Reminders.cancelHabit(getApplication(), habit.id)
            c.habitRepository.delete(habit)
        }
    }

    fun toggle(habit: HabitEntity) {
        viewModelScope.launch { c.habitRepository.toggle(habit.id, LocalDate.now().toEpochDay()) }
    }
}

private fun formatMinute(minute: Int): String =
    String.format(Locale.US, "%02d:%02d", (minute / 60) % 24, minute % 60)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    vm: HabitsViewModel = viewModel()
) {
    val habits by vm.habits.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<HabitEntity?>(null) }
    var showDialog by remember { mutableStateOf(false) }

    val today = LocalDate.now().toEpochDay()
    val logsByHabit = remember(logs) { logs.groupBy { it.habitId } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.habits_title)) },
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
                    editing = null
                    showDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(imageVector = Icons.Rounded.Add, contentDescription = stringResource(R.string.habit_new))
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
            if (habits.isEmpty()) {
                item {
                    EmptyState(icon = Icons.Rounded.Repeat, text = stringResource(R.string.habit_empty))
                }
            } else {
                items(habits.size) { index ->
                    val habit = habits[index]
                    val daySet = logsByHabit[habit.id].orEmpty().map { it.date }.toSet()
                    val doneToday = today in daySet
                    val streak = habitStreak(daySet, today)
                    HabitCard(
                        habit = habit,
                        doneToday = doneToday,
                        streak = streak,
                        onToggle = { vm.toggle(habit) },
                        onEdit = {
                            editing = habit
                            showDialog = true
                        }
                    )
                }
            }
        }
    }

    if (showDialog) {
        HabitEditorDialog(
            initial = editing,
            onDismiss = { showDialog = false },
            onSave = { name, reminder, minute ->
                vm.save(editing, name, reminder, minute)
                showDialog = false
            },
            onDelete = if (editing != null) {
                {
                    editing?.let { vm.delete(it) }
                    showDialog = false
                }
            } else null
        )
    }
}

@Composable
private fun HabitCard(
    habit: HabitEntity,
    doneToday: Boolean,
    streak: Int,
    onToggle: () -> Unit,
    onEdit: () -> Unit
) {
    OranosCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onEdit
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggle) {
                Icon(
                    imageVector = if (doneToday) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = stringResource(R.string.habit_today_done),
                    tint = if (doneToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = habit.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (doneToday) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = if (streak > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = if (streak > 0) stringResource(R.string.habit_streak_days, streak)
                        else stringResource(R.string.habit_streak_none),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (habit.reminderEnabled) {
                        Spacer(Modifier.width(10.dp))
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = formatMinute(habit.reminderMinute),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitEditorDialog(
    initial: HabitEntity?,
    onDismiss: () -> Unit,
    onSave: (String, Boolean, Int) -> Unit,
    onDelete: (() -> Unit)?
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var reminder by remember { mutableStateOf(initial?.reminderEnabled ?: false) }
    var minute by remember { mutableStateOf(initial?.reminderMinute ?: (20 * 60)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(stringResource(if (initial == null) R.string.habit_new else R.string.habit_edit))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text(stringResource(R.string.habit_name_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.habit_reminder),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = reminder, onCheckedChange = { reminder = it })
                }
                if (reminder) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                TimePickerDialog(
                                    context,
                                    { _, hour, min -> minute = hour * 60 + min },
                                    (minute / 60) % 24,
                                    minute % 60,
                                    true
                                ).show()
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.habit_reminder_time),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatMinute(minute),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), reminder, minute) },
                enabled = name.isNotBlank(),
                shape = RoundedCornerShape(14.dp)
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        }
    )
}
