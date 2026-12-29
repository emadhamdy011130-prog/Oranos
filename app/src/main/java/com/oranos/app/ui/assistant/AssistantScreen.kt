package com.oranos.app.ui.assistant

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.oranos.app.AppContainer
import com.oranos.app.OranosApp
import com.oranos.app.R
import com.oranos.app.ai.ChatMessage
import com.oranos.app.data.local.TaskEntity
import com.oranos.app.data.settings.AppSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

class AssistantViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as OranosApp).container

    val messages = c.chatRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val settings = c.settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    var input by mutableStateOf("")
    var sending by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun send() {
        val content = input.trim()
        if (content.isEmpty() || sending) return
        input = ""
        viewModelScope.launch {
            sending = true
            error = null
            c.chatRepository.add("user", content)
            val s = c.settingsRepository.settings.first()
            val tasks = c.taskRepository.observeAll().first()
            val memories = c.memoryRepository.observeAll().first()
            if (!c.assistantEngine.isConfigured(s)) {
                c.chatRepository.add("assistant", offlineReply(content, tasks))
            } else {
                val history = c.chatRepository.observeAll().first()
                    .map { ChatMessage(role = it.role, content = it.content) }
                c.assistantEngine.send(s, history, tasks, memories)
                    .onSuccess { c.chatRepository.add("assistant", it) }
                    .onFailure { e -> error = e.message ?: "error" }
            }
            sending = false
        }
    }

    fun clear() {
        viewModelScope.launch { c.chatRepository.clear() }
    }
}

private fun offlineReply(text: String, tasks: List<TaskEntity>): String {
    val arabic = text.any { it.code in 0x0600..0x06FF }
    val open = tasks.filter { !it.done }
    val asksTasks = listOf("مهام", "مهمة", "مهامي", "task", "tasks", "todo")
        .any { text.contains(it, ignoreCase = true) }
    val asksSummary = listOf("ملخص", "summary")
        .any { text.contains(it, ignoreCase = true) }

    return if (arabic) {
        when {
            asksTasks && open.isNotEmpty() ->
                "مهامك المفتوحة (${open.size}):\n" + open.take(10).joinToString("\n") { "• ${it.title}" }
            asksTasks -> "لا توجد مهام مفتوحة حاليًا."
            asksSummary -> "لديك ${open.size} مهمة مفتوحة و${tasks.count { it.done }} مهمة مكتملة."
            else -> "أنا حاليًا في الوضع المحلي بدون مزود ذكاء اصطناعي، وأقدر أقرأ مهامك المحفوظة فقط. لتفعيل المحادثة الكاملة، اضغط على الشريط الأخضر بالأعلى واختر مزودًا وأضف مفتاح API."
        }
    } else {
        when {
            asksTasks && open.isNotEmpty() ->
                "Your open tasks (${open.size}):\n" + open.take(10).joinToString("\n") { "• ${it.title}" }
            asksTasks -> "You have no open tasks."
            asksSummary -> "You have ${open.size} open tasks and ${tasks.count { it.done }} completed tasks."
            else -> "I am in local mode without an AI provider. I can only read your saved tasks. Tap the green banner above to choose a provider and add an API key."
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantScreen(
    container: AppContainer,
    onOpenSettings: () -> Unit,
    vm: AssistantViewModel = viewModel()
) {
    val messages by vm.messages.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val context = LocalContext.current
    var confirmClear by remember { mutableStateOf(false) }

    // Text-to-speech: reads assistant replies aloud when enabled in Settings.
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember {
        TextToSpeech(context) { status ->
            mainHandler.post { ttsReady = status == TextToSpeech.SUCCESS }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }
    fun speak(text: String) {
        if (!ttsReady) return
        try {
            tts.language = Locale.getDefault()
            tts.speak(speechText(text), TextToSpeech.QUEUE_FLUSH, null, "oranos")
        } catch (_: Exception) {
        }
    }
    var lastSpokenId by remember { mutableStateOf(0L) }
    LaunchedEffect(messages.size, settings.ttsEnabled, ttsReady) {
        if (!settings.ttsEnabled || !ttsReady) return@LaunchedEffect
        val last = messages.lastOrNull { it.role == "assistant" } ?: return@LaunchedEffect
        if (last.id != lastSpokenId) {
            lastSpokenId = last.id
            speak(last.content)
        }
    }

    val configured = settings.provider != "offline" && settings.apiKey.isNotBlank()

    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!text.isNullOrBlank()) vm.input = text
        }
    }

    val totalItems = messages.size + if (vm.sending) 1 else 0
    LaunchedEffect(totalItems) {
        if (totalItems > 0) listState.animateScrollToItem(totalItems - 1)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(settings.assistantName, style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = stringResource(R.string.assistant_title),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    Box(
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .size(36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                actions = {
                    if (messages.isNotEmpty()) {
                        IconButton(onClick = { confirmClear = true }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = stringResource(R.string.assistant_clear)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        },
        bottomBar = {
            InputBar(
                value = vm.input,
                onValueChange = { vm.input = it },
                sending = vm.sending,
                onSend = { vm.send() },
                onVoice = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(
                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                        )
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                    }
                    try {
                        voiceLauncher.launch(intent)
                    } catch (e: Exception) {
                        // No speech recognition service available on this device.
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (!configured) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clickable(onClick = onOpenSettings)
                ) {
                    Text(
                        text = stringResource(R.string.assistant_offline),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            vm.error?.let { err ->
                Text(
                    text = stringResource(R.string.assistant_error) + ": " + err.take(180),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (messages.isEmpty() && !vm.sending) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.assistant_greeting),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                items(messages.size) { index ->
                    val message = messages[index]
                    val isUser = message.role == "user"
                    MessageBubble(
                        text = message.content,
                        isUser = isUser,
                        onSpeak = if (!isUser) ({ speak(message.content) }) else null
                    )
                }
                if (vm.sending) {
                    item { ThinkingBubble(stringResource(R.string.assistant_thinking)) }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.assistant_clear)) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClear = false
                        vm.clear()
                    },
                    shape = RoundedCornerShape(14.dp)
                ) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

private fun speechText(text: String): String =
    text.replace(Regex("[#*`_>|]"), " ")
        .replace("\n", "، ")
        .replace(Regex("\\s+"), " ")
        .trim()

@Composable
private fun MessageBubble(text: String, isUser: Boolean, onSpeak: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        Surface(
            color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            contentColor = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
        if (onSpeak != null) {
            IconButton(onClick = onSpeak, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.VolumeUp,
                    contentDescription = stringResource(R.string.assistant_speak),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ThinkingBubble(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 4.dp, bottomEnd = 18.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun InputBar(
    value: String,
    onValueChange: (String) -> Unit,
    sending: Boolean,
    onSend: () -> Unit,
    onVoice: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            IconButton(onClick = onVoice) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = stringResource(R.string.assistant_voice),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = { Text(stringResource(R.string.assistant_hint)) },
                maxLines = 4,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            FilledIconButton(
                onClick = onSend,
                enabled = value.isNotBlank() && !sending,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = stringResource(R.string.assistant_send)
                )
            }
        }
    }
}
