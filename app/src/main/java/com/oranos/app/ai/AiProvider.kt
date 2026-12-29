package com.oranos.app.ai

import com.oranos.app.data.settings.AiDefaults
import com.oranos.app.data.settings.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

data class ChatMessage(val role: String, val content: String)

interface AiProvider {
    suspend fun chat(
        baseUrl: String,
        apiKey: String,
        model: String,
        messages: List<ChatMessage>
    ): Result<String>
}

private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
}
private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

class OpenAiCompatibleProvider(private val client: OkHttpClient) : AiProvider {
    override suspend fun chat(
        baseUrl: String,
        apiKey: String,
        model: String,
        messages: List<ChatMessage>
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val url = baseUrl.trimEnd('/') + "/chat/completions"
            val body = buildJsonObject {
                put("model", model)
                put("temperature", 0.7)
                putJsonArray("messages") {
                    messages.forEach { m ->
                        addJsonObject {
                            put("role", m.role)
                            put("content", m.content)
                        }
                    }
                }
            }.toString()
            val request = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")
                .addHeader("HTTP-Referer", "https://oranos.app")
                .addHeader("X-Title", "Oranos")
                .post(body.toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("HTTP ${response.code}: ${text.take(240)}")
                }
                val root = json.parseToJsonElement(text).jsonObject
                val content = root["choices"]?.jsonArray?.firstOrNull()
                    ?.jsonObject?.get("message")?.jsonObject?.get("content")
                    ?.jsonPrimitive?.contentOrNull
                content?.trim()?.takeIf { it.isNotEmpty() }
                    ?: throw IllegalStateException("Empty response from provider")
            }
        }
    }
}

class GeminiProvider(private val client: OkHttpClient) : AiProvider {
    override suspend fun chat(
        baseUrl: String,
        apiKey: String,
        model: String,
        messages: List<ChatMessage>
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val base = baseUrl.trimEnd('/')
            val url = "$base/models/$model:generateContent?key=$apiKey"
            val system = messages.filter { it.role == "system" }.joinToString("\n") { it.content }
            val body = buildJsonObject {
                if (system.isNotBlank()) {
                    putJsonObject("systemInstruction") {
                        putJsonArray("parts") { addJsonObject { put("text", system) } }
                    }
                }
                putJsonArray("contents") {
                    messages.filter { it.role != "system" }.forEach { msg ->
                        addJsonObject {
                            put("role", if (msg.role == "assistant") "model" else "user")
                            putJsonArray("parts") { addJsonObject { put("text", msg.content) } }
                        }
                    }
                }
            }.toString()
            val request = Request.Builder()
                .url(url)
                .addHeader("Content-Type", "application/json")
                .post(body.toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("HTTP ${response.code}: ${text.take(240)}")
                }
                val root = json.parseToJsonElement(text).jsonObject
                val parts = root["candidates"]?.jsonArray?.firstOrNull()
                    ?.jsonObject?.get("content")?.jsonObject?.get("parts")?.jsonArray
                val content = parts?.mapNotNull {
                    it.jsonObject["text"]?.jsonPrimitive?.contentOrNull
                }?.joinToString("")?.trim()
                content?.takeIf { it.isNotEmpty() }
                    ?: throw IllegalStateException("Empty response from provider")
            }
        }
    }
}

class AiRouter {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val openAiCompatible = OpenAiCompatibleProvider(client)
    private val gemini = GeminiProvider(client)

    suspend fun chat(settings: AppSettings, messages: List<ChatMessage>): Result<String> {
        return when (settings.provider) {
            "gemini" -> gemini.chat(
                settings.baseUrl.ifBlank { AiDefaults.GEMINI_URL },
                settings.apiKey,
                settings.model.ifBlank { AiDefaults.GEMINI_MODEL },
                messages
            )
            "openrouter" -> openAiCompatible.chat(
                settings.baseUrl.ifBlank { AiDefaults.OPENROUTER_URL },
                settings.apiKey,
                settings.model.ifBlank { AiDefaults.OPENROUTER_MODEL },
                messages
            )
            "openai" -> openAiCompatible.chat(
                settings.baseUrl.ifBlank { AiDefaults.OPENAI_URL },
                settings.apiKey,
                settings.model.ifBlank { AiDefaults.OPENAI_MODEL },
                messages
            )
            else -> Result.failure(IllegalStateException("offline"))
        }
    }

    fun isConfigured(settings: AppSettings): Boolean =
        settings.provider != "offline" && settings.apiKey.isNotBlank()
}
