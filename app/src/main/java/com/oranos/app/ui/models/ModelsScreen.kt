package com.oranos.app.ui.models

import android.app.Application
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.oranos.app.AppContainer
import com.oranos.app.OranosApp
import com.oranos.app.R
import com.oranos.app.data.settings.AiDefaults
import com.oranos.app.data.settings.AppSettings
import com.oranos.app.data.settings.SavedModel
import com.oranos.app.ui.components.OranosCard
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ModelsViewModel(app: Application) : AndroidViewModel(app) {
    private val c = (app as OranosApp).container

    val models = c.settingsRepository.savedModels
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val settings = c.settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    fun save(model: SavedModel) {
        viewModelScope.launch { c.settingsRepository.saveModel(model) }
    }

    fun remove(id: String) {
        viewModelScope.launch { c.settingsRepository.deleteModel(id) }
    }

    fun setPaid(id: String, paid: Boolean) {
        viewModelScope.launch { c.settingsRepository.setModelPaid(id, paid) }
    }

    fun activate(model: SavedModel) {
        viewModelScope.launch { c.settingsRepository.activateModel(model) }
    }
}

private data class Preset(
    val labelRes: Int,
    val provider: String,
    val baseUrl: String,
    val model: String,
    val paid: Boolean
)

private val presets = listOf(
    Preset(R.string.preset_openrouter_free, "openrouter", AiDefaults.OPENROUTER_URL, AiDefaults.OPENROUTER_MODEL, false),
    Preset(R.string.preset_gemini_free, "gemini", AiDefaults.GEMINI_URL, AiDefaults.GEMINI_MODEL, false),
    Preset(R.string.preset_groq_free, "openai", AiDefaults.GROQ_URL, AiDefaults.GROQ_MODEL, false),
    Preset(R.string.preset_openai_paid, "openai", AiDefaults.OPENAI_URL, AiDefaults.OPENAI_MODEL, true),
    Preset(R.string.preset_custom, "openai", "", "", false)
)

private val providerLabels = mapOf(
    "openrouter" to R.string.provider_openrouter,
    "openai" to R.string.provider_openai,
    "gemini" to R.string.provider_gemini
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    vm: ModelsViewModel = viewModel()
) {
    val models by vm.models.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    var editorOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<SavedModel?>(null) }
    var pendingDelete by remember { mutableStateOf<SavedModel?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.models_title)) },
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
            ExtendedFloatingActionButton(
                onClick = {
                    editing = null
                    editorOpen = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.models_add)) }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.models_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (models.isEmpty()) {
                item {
                    OranosCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.models_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
            items(models, key = { it.id }) { model ->
                val isActive = model.id == settings.activeModelId
                ModelCard(
                    model = model,
                    isActive = isActive,
                    onActivate = { vm.activate(model) },
                    onEdit = {
                        editing = model
                        editorOpen = true
                    },
                    onDelete = { pendingDelete = model },
                    onTogglePaid = { vm.setPaid(model.id, it) }
                )
            }
        }
    }

    if (editorOpen) {
        ModelEditorDialog(
            initial = editing,
            onDismiss = { editorOpen = false },
            onSave = { saved ->
                vm.save(saved)
                editorOpen = false
            }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.models_delete_title)) },
            text = { Text(target.name) },
            confirmButton = {
                Button(
                    onClick = {
                        vm.remove(target.id)
                        pendingDelete = null
                    },
                    shape = RoundedCornerShape(14.dp)
                ) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun ModelCard(
    model: SavedModel,
    isActive: Boolean,
    onActivate: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onTogglePaid: (Boolean) -> Unit
) {
    OranosCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = model.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(providerLabels[model.provider] ?: R.string.provider_openai) +
                            " · " + model.model,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isActive) {
                    AssistChip(
                        onClick = {},
                        label = { Text(stringResource(R.string.models_active)) },
                        colors = AssistChipDefaults.assistChipColors(
                            labelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = !model.paid,
                    onClick = { onTogglePaid(false) },
                    label = { Text(stringResource(R.string.models_free)) }
                )
                FilterChip(
                    selected = model.paid,
                    onClick = { onTogglePaid(true) },
                    label = { Text(stringResource(R.string.models_paid)) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isActive) {
                    Button(
                        onClick = onActivate,
                        enabled = model.apiKey.isNotBlank() && model.model.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.models_use))
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.models_edit),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.delete),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun ModelEditorDialog(
    initial: SavedModel?,
    onDismiss: () -> Unit,
    onSave: (SavedModel) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var provider by remember { mutableStateOf(initial?.provider ?: "openrouter") }
    var baseUrl by remember { mutableStateOf(initial?.baseUrl ?: AiDefaults.OPENROUTER_URL) }
    var apiKey by remember { mutableStateOf(initial?.apiKey ?: "") }
    var model by remember { mutableStateOf(initial?.model ?: AiDefaults.OPENROUTER_MODEL) }
    var paid by remember { mutableStateOf(initial?.paid ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                stringResource(
                    if (initial == null) R.string.models_add else R.string.models_edit
                )
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (initial == null) {
                    Text(
                        text = stringResource(R.string.models_preset),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    presets.forEach { preset ->
                        OutlinedButton(
                            onClick = {
                                provider = preset.provider
                                baseUrl = preset.baseUrl
                                model = preset.model
                                paid = preset.paid
                                name = ""
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(preset.labelRes), maxLines = 1)
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.models_kind),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("openrouter", "openai", "gemini").forEach { value ->
                        FilterChip(
                            selected = provider == value,
                            onClick = {
                                provider = value
                                baseUrl = AiDefaults.defaultBaseUrl(value)
                                if (model.isBlank()) model = AiDefaults.defaultModel(value)
                            },
                            label = {
                                Text(
                                    stringResource(providerLabels[value] ?: R.string.provider_openai),
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.models_name)) },
                    placeholder = { Text(stringResource(R.string.models_name_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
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

                Text(
                    text = stringResource(R.string.models_tier),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !paid,
                        onClick = { paid = false },
                        label = { Text(stringResource(R.string.models_free)) }
                    )
                    FilterChip(
                        selected = paid,
                        onClick = { paid = true },
                        label = { Text(stringResource(R.string.models_paid)) }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalModel = model.trim()
                    onSave(
                        SavedModel(
                            id = initial?.id ?: "",
                            name = name.trim().ifBlank { finalModel },
                            provider = provider,
                            baseUrl = baseUrl.trim(),
                            apiKey = apiKey.trim(),
                            model = finalModel,
                            paid = paid
                        )
                    )
                },
                enabled = apiKey.isNotBlank() && model.isNotBlank(),
                shape = RoundedCornerShape(14.dp)
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
