package com.oranos.app.ui.settings

import android.app.Activity
import android.app.Application
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.oranos.app.AppContainer
import com.oranos.app.BuildConfig
import com.oranos.app.OranosApp
import com.oranos.app.R
import com.oranos.app.data.settings.AiDefaults
import com.oranos.app.data.settings.AppSettings
import com.oranos.app.ui.components.OranosCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as OranosApp).container

    val settings = c.settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())
    val language = c.settingsRepository.language

    fun setTheme(value: String) {
        viewModelScope.launch { c.settingsRepository.setTheme(value) }
    }

    fun setLanguage(code: String) {
        c.settingsRepository.setLanguage(code)
    }

    fun setAssistantName(name: String) {
        viewModelScope.launch { c.settingsRepository.setAssistantName(name) }
    }

    fun setTtsEnabled(enabled: Boolean) {
        viewModelScope.launch { c.settingsRepository.setTtsEnabled(enabled) }
    }

    fun saveAi(provider: String, baseUrl: String, apiKey: String, model: String) {
        viewModelScope.launch { c.settingsRepository.setAiConfig(provider, baseUrl, apiKey, model) }
    }
}

private val providerOptions = listOf(
    "offline" to R.string.provider_offline,
    "openrouter" to R.string.provider_openrouter,
    "openai" to R.string.provider_openai,
    "gemini" to R.string.provider_gemini
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    container: AppContainer,
    onOpenMemory: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenHabits: () -> Unit,
    onOpenFinance: () -> Unit,
    onOpenFiles: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenModels: () -> Unit,
    vm: SettingsViewModel = viewModel()
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var assistantName by remember { mutableStateOf("Oranos") }
    var provider by remember { mutableStateOf("offline") }
    var baseUrl by remember { mutableStateOf("") }
    var apiKey by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var nameLoaded by remember { mutableStateOf(false) }
    var aiLoaded by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val s = container.settingsRepository.settings
        val first = s.first()
        assistantName = first.assistantName
        provider = first.provider
        baseUrl = first.baseUrl.ifBlank { AiDefaults.defaultBaseUrl(first.provider) }
        apiKey = first.apiKey
        model = first.model.ifBlank { AiDefaults.defaultModel(first.provider) }
        nameLoaded = true
        aiLoaded = true
    }

    LaunchedEffect(assistantName) {
        if (!nameLoaded) return@LaunchedEffect
        delay(600)
        vm.setAssistantName(assistantName.trim().ifBlank { "Oranos" })
    }

    LaunchedEffect(saved) {
        if (saved) {
            delay(2000)
            saved = false
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                SettingSection(title = stringResource(R.string.settings_appearance)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "dark" to R.string.theme_dark,
                            "light" to R.string.theme_light,
                            "system" to R.string.theme_system
                        ).forEach { (value, labelRes) ->
                            FilterChip(
                                selected = settings.theme == value,
                                onClick = { vm.setTheme(value) },
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                    }
                }
            }

            item {
                SettingSection(title = stringResource(R.string.settings_language)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = language == "ar",
                            onClick = {
                                if (language != "ar") {
                                    vm.setLanguage("ar")
                                    (context as? Activity)?.recreate()
                                }
                            },
                            label = { Text(stringResource(R.string.lang_arabic)) }
                        )
                        FilterChip(
                            selected = language == "en",
                            onClick = {
                                if (language != "en") {
                                    vm.setLanguage("en")
                                    (context as? Activity)?.recreate()
                                }
                            },
                            label = { Text(stringResource(R.string.lang_english)) }
                        )
                    }
                }
            }

            item {
                SettingSection(title = stringResource(R.string.settings_assistant)) {
                    OutlinedTextField(
                        value = assistantName,
                        onValueChange = { assistantName = it },
                        label = { Text(stringResource(R.string.assistant_name)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.settings_tts),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = settings.ttsEnabled,
                            onCheckedChange = { vm.setTtsEnabled(it) }
                        )
                    }
                }
            }

            item {
                SettingSection(title = stringResource(R.string.settings_ai)) {
                    Button(
                        onClick = onOpenModels,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.models_manage))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        providerOptions.take(2).forEach { (value, labelRes) ->
                            FilterChip(
                                selected = provider == value,
                                onClick = {
                                    provider = value
                                    baseUrl = AiDefaults.defaultBaseUrl(value)
                                    model = AiDefaults.defaultModel(value)
                                },
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        providerOptions.drop(2).forEach { (value, labelRes) ->
                            FilterChip(
                                selected = provider == value,
                                onClick = {
                                    provider = value
                                    baseUrl = AiDefaults.defaultBaseUrl(value)
                                    model = AiDefaults.defaultModel(value)
                                },
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                    }

                    if (provider != "offline") {
                        OutlinedTextField(
                            value = baseUrl,
                            onValueChange = { baseUrl = it },
                            label = { Text(stringResource(R.string.ai_base_url)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = apiKey,
                            onValueChange = { apiKey = it },
                            label = { Text(stringResource(R.string.ai_api_key)) },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = model,
                            onValueChange = { model = it },
                            label = { Text(stringResource(R.string.ai_model)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Button(
                        onClick = {
                            vm.saveAi(provider, baseUrl.trim(), apiKey.trim(), model.trim())
                            saved = true
                        },
                        enabled = aiLoaded && (provider == "offline" || (apiKey.isNotBlank() && model.isNotBlank())),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.ai_save))
                    }

                    if (saved) {
                        Text(
                            text = stringResource(R.string.ai_saved),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            item {
                SettingSection(title = stringResource(R.string.more_title)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onOpenMemory,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Psychology,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.memory_title), maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onOpenNotes,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.StickyNote2,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.notes_title), maxLines = 1)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onOpenHabits,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Repeat,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.habits_title), maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onOpenFinance,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.finance_title), maxLines = 1)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onOpenFiles,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AttachFile,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.files_title), maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onOpenReports,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BarChart,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.reports_title), maxLines = 1)
                        }
                    }
                }
            }

            item {
                SettingSection(title = stringResource(R.string.settings_about)) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.about_version),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = BuildConfig.VERSION_NAME,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = stringResource(R.string.privacy_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.more_coming) + ": " + stringResource(R.string.more_coming_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
        )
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
}
