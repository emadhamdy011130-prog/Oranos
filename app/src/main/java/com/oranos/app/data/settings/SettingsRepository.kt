package com.oranos.app.data.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "oranos_settings")

data class AppSettings(
    val theme: String = "dark",
    val assistantName: String = "Oranos",
    val provider: String = "offline",
    val baseUrl: String = "",
    val apiKey: String = "",
    val model: String = "",
    val activeModelId: String = "",
    val ttsEnabled: Boolean = false,
    val monthlyBudget: Double = 0.0
)

data class SavedModel(
    val id: String,
    val name: String,
    val provider: String,
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val paid: Boolean = false
)

object AiDefaults {
    const val OPENROUTER_URL = "https://openrouter.ai/api/v1"
    const val OPENROUTER_MODEL = "meta-llama/llama-3.3-70b-instruct:free"
    const val OPENAI_URL = "https://api.openai.com/v1"
    const val OPENAI_MODEL = "gpt-4o-mini"
    const val GEMINI_URL = "https://generativelanguage.googleapis.com/v1beta"
    const val GEMINI_MODEL = "gemini-2.0-flash"
    const val GROQ_URL = "https://api.groq.com/openai/v1"
    const val GROQ_MODEL = "llama-3.3-70b-versatile"

    fun defaultBaseUrl(provider: String): String = when (provider) {
        "openrouter" -> OPENROUTER_URL
        "openai" -> OPENAI_URL
        "gemini" -> GEMINI_URL
        else -> ""
    }

    fun defaultModel(provider: String): String = when (provider) {
        "openrouter" -> OPENROUTER_MODEL
        "openai" -> OPENAI_MODEL
        "gemini" -> GEMINI_MODEL
        else -> ""
    }
}

class SettingsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("oranos_prefs", Context.MODE_PRIVATE)

    private val languageState = MutableStateFlow(prefs.getString(KEY_LANGUAGE, null))
    val language: StateFlow<String?> = languageState

    val settings: Flow<AppSettings> = appContext.dataStore.data.map { p ->
        AppSettings(
            theme = p[THEME] ?: "dark",
            assistantName = p[ASSISTANT_NAME] ?: "Oranos",
            provider = p[PROVIDER] ?: "offline",
            baseUrl = p[BASE_URL] ?: "",
            apiKey = p[API_KEY] ?: "",
            model = p[MODEL] ?: "",
            activeModelId = p[ACTIVE_MODEL] ?: "",
            ttsEnabled = p[TTS_ENABLED] ?: false,
            monthlyBudget = p[MONTHLY_BUDGET] ?: 0.0
        )
    }

    val savedModels: Flow<List<SavedModel>> = appContext.dataStore.data.map { p ->
        parseModels(p[SAVED_MODELS])
    }

    suspend fun setTtsEnabled(enabled: Boolean) {
        appContext.dataStore.edit { it[TTS_ENABLED] = enabled }
    }

    suspend fun setMonthlyBudget(amount: Double) {
        appContext.dataStore.edit { it[MONTHLY_BUDGET] = amount }
    }

    suspend fun setTheme(value: String) {
        appContext.dataStore.edit { it[THEME] = value }
    }

    suspend fun setAssistantName(value: String) {
        appContext.dataStore.edit { it[ASSISTANT_NAME] = value }
    }

    suspend fun setAiConfig(provider: String, baseUrl: String, apiKey: String, model: String) {
        appContext.dataStore.edit {
            it[PROVIDER] = provider
            it[BASE_URL] = baseUrl
            it[API_KEY] = apiKey
            it[MODEL] = model
            it[ACTIVE_MODEL] = ""
        }
    }

    suspend fun saveModel(model: SavedModel) {
        val entry = model.copy(
            id = model.id.ifBlank { UUID.randomUUID().toString() },
            name = model.name.trim().ifBlank { model.model.trim() }
        )
        appContext.dataStore.edit { p ->
            val list = parseModels(p[SAVED_MODELS]).filterNot { it.id == entry.id } + entry
            p[SAVED_MODELS] = serializeModels(list)
        }
    }

    suspend fun deleteModel(id: String) {
        appContext.dataStore.edit { p ->
            val list = parseModels(p[SAVED_MODELS]).filterNot { it.id == id }
            p[SAVED_MODELS] = serializeModels(list)
            if (p[ACTIVE_MODEL] == id) p[ACTIVE_MODEL] = ""
        }
    }

    suspend fun setModelPaid(id: String, paid: Boolean) {
        appContext.dataStore.edit { p ->
            val list = parseModels(p[SAVED_MODELS]).map {
                if (it.id == id) it.copy(paid = paid) else it
            }
            p[SAVED_MODELS] = serializeModels(list)
        }
    }

    suspend fun activateModel(model: SavedModel) {
        appContext.dataStore.edit {
            it[PROVIDER] = model.provider
            it[BASE_URL] = model.baseUrl
            it[API_KEY] = model.apiKey
            it[MODEL] = model.model
            it[ACTIVE_MODEL] = model.id
            it[SAVED_MODELS] = serializeModels(
                parseModels(it[SAVED_MODELS]).map { m ->
                    if (m.id == model.id) model else m
                }
            )
        }
    }

    fun setLanguage(code: String?) {
        prefs.edit().apply {
            if (code == null) remove(KEY_LANGUAGE) else putString(KEY_LANGUAGE, code)
        }.apply()
        languageState.value = code
    }

    private fun parseModels(raw: String?): List<SavedModel> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        SavedModel(
                            id = o.optString("id"),
                            name = o.optString("name"),
                            provider = o.optString("provider", "openrouter"),
                            baseUrl = o.optString("baseUrl"),
                            apiKey = o.optString("apiKey"),
                            model = o.optString("model"),
                            paid = o.optBoolean("paid", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeModels(list: List<SavedModel>): String {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(
                JSONObject()
                    .put("id", m.id)
                    .put("name", m.name)
                    .put("provider", m.provider)
                    .put("baseUrl", m.baseUrl)
                    .put("apiKey", m.apiKey)
                    .put("model", m.model)
                    .put("paid", m.paid)
            )
        }
        return arr.toString()
    }

    companion object {
        private val THEME = stringPreferencesKey("theme")
        private val ASSISTANT_NAME = stringPreferencesKey("assistant_name")
        private val PROVIDER = stringPreferencesKey("provider")
        private val BASE_URL = stringPreferencesKey("base_url")
        private val API_KEY = stringPreferencesKey("api_key")
        private val MODEL = stringPreferencesKey("model")
        private val ACTIVE_MODEL = stringPreferencesKey("active_model_id")
        private val SAVED_MODELS = stringPreferencesKey("saved_models")
        private val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        private val MONTHLY_BUDGET = doublePreferencesKey("monthly_budget")
        const val KEY_LANGUAGE = "language"
    }
}
