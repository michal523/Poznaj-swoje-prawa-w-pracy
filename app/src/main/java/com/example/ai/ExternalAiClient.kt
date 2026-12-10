package com.example.ai

import com.example.data.local.AiProviderType
import com.example.data.repository.ActiveAiSelection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class AiApiException(
    val statusCode: Int,
    override val message: String
) : Exception(message)

class ExternalAiClient {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun streamChat(
        selection: ActiveAiSelection,
        systemPrompt: String,
        historyTurns: List<ChatTurn>,
        userMessage: String
    ): Flow<String> = flow {
        val baseUrl = validateConfigAndGetBaseUrl(selection)
        val request = when (selection.providerType) {
            AiProviderType.GEMINI_API -> buildGeminiRequest(
                baseUrl = baseUrl,
                modelId = selection.modelId,
                apiKey = selection.apiKey,
                systemPrompt = systemPrompt,
                historyTurns = historyTurns,
                userMessage = userMessage,
                stream = true,
                jsonOutput = false,
                maxTokens = 4096
            )
            AiProviderType.ANTHROPIC -> buildAnthropicRequest(
                baseUrl = baseUrl,
                modelId = selection.modelId,
                apiKey = selection.apiKey,
                systemPrompt = systemPrompt,
                historyTurns = historyTurns,
                userMessage = userMessage,
                stream = true,
                maxTokens = 4096
            )
            AiProviderType.OPENAI,
            AiProviderType.GROQ,
            AiProviderType.OPENROUTER,
            AiProviderType.CUSTOM_OPENAI -> buildOpenAiRequest(
                providerType = selection.providerType,
                baseUrl = baseUrl,
                modelId = selection.modelId,
                apiKey = selection.apiKey,
                systemPrompt = systemPrompt,
                historyTurns = historyTurns,
                userMessage = userMessage,
                stream = true,
                forceJsonObject = false,
                maxTokens = 4096
            )
            AiProviderType.FIREBASE_AI -> error("Firebase AI nie używa ExternalAiClient.")
        }

        val call = client.newCall(request)
        val response = awaitCall(call)
        response.use { resp ->
            if (!resp.isSuccessful) {
                throw buildHttpException(resp)
            }
            val body = resp.body ?: throw IllegalStateException("Pusta odpowiedź z serwera AI.")
            val buffer = StringBuilder()
            val source = body.source()
            while (!source.exhausted()) {
                currentCoroutineContext().ensureActive()
                val line = source.readUtf8Line() ?: break
                if (!line.startsWith("data:")) continue
                val payload = line.removePrefix("data:").trim()
                if (payload.isEmpty() || payload == "[DONE]") continue

                val delta = extractSseDelta(selection.providerType, payload)
                if (delta.isNotEmpty()) {
                    buffer.append(delta)
                    emit(buffer.toString())
                }
            }
            if (buffer.isEmpty()) {
                throw IllegalStateException("Model AI zwrócił pustą odpowiedź.")
            }
        }
    }.flowOn(Dispatchers.IO)

    suspend fun generateJson(
        selection: ActiveAiSelection,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int
    ): String = withContext(Dispatchers.IO) {
        val baseUrl = validateConfigAndGetBaseUrl(selection)
        val request = when (selection.providerType) {
            AiProviderType.GEMINI_API -> buildGeminiRequest(
                baseUrl = baseUrl,
                modelId = selection.modelId,
                apiKey = selection.apiKey,
                systemPrompt = systemPrompt,
                historyTurns = emptyList(),
                userMessage = userPrompt,
                stream = false,
                jsonOutput = true,
                maxTokens = maxTokens
            )
            AiProviderType.ANTHROPIC -> buildAnthropicRequest(
                baseUrl = baseUrl,
                modelId = selection.modelId,
                apiKey = selection.apiKey,
                systemPrompt = systemPrompt,
                historyTurns = emptyList(),
                userMessage = userPrompt,
                stream = false,
                maxTokens = maxTokens
            )
            AiProviderType.OPENAI,
            AiProviderType.GROQ,
            AiProviderType.OPENROUTER,
            AiProviderType.CUSTOM_OPENAI -> buildOpenAiRequest(
                providerType = selection.providerType,
                baseUrl = baseUrl,
                modelId = selection.modelId,
                apiKey = selection.apiKey,
                systemPrompt = systemPrompt,
                historyTurns = emptyList(),
                userMessage = userPrompt,
                stream = false,
                forceJsonObject = true,
                maxTokens = maxTokens
            )
            AiProviderType.FIREBASE_AI -> error("Firebase AI nie używa ExternalAiClient.")
        }

        val response = awaitCall(client.newCall(request))
        val rawBody = response.use { resp ->
            if (!resp.isSuccessful) {
                // Retry once without response_format if an OpenAI-compatible server rejects json_object
                if (resp.code == 400 && selection.providerType in OPENAI_COMPATIBLE_TYPES) {
                    val fallbackReq = buildOpenAiRequest(
                        providerType = selection.providerType,
                        baseUrl = baseUrl,
                        modelId = selection.modelId,
                        apiKey = selection.apiKey,
                        systemPrompt = systemPrompt,
                        historyTurns = emptyList(),
                        userMessage = userPrompt,
                        stream = false,
                        forceJsonObject = false,
                        maxTokens = maxTokens
                    )
                    val retryResp = awaitCall(client.newCall(fallbackReq))
                    return@use retryResp.use { rr ->
                        if (!rr.isSuccessful) throw buildHttpException(rr)
                        rr.body?.string().orEmpty()
                    }
                }
                throw buildHttpException(resp)
            }
            resp.body?.string().orEmpty()
        }

        val text = extractUnaryText(selection.providerType, rawBody)
        extractJsonObject(text)
    }

    private fun validateConfigAndGetBaseUrl(selection: ActiveAiSelection): String {
        if (selection.providerType.requiresApiKey && selection.apiKey.isBlank()) {
            throw AiApiException(
                401,
                "Brak klucza API dla wybranego profilu „${selection.profileName ?: selection.providerType.displayName}”. Uzupełnij klucz w ustawieniach modelu."
            )
        }
        val rawUrl = selection.baseUrl.ifBlank { selection.providerType.defaultBaseUrl }.trim().trimEnd('/')
        val parsed = rawUrl.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Niepoprawny adres Base URL: $rawUrl")
        val isLocalHttp = parsed.scheme == "http" && (
            parsed.host == "localhost" ||
                parsed.host == "127.0.0.1" ||
                parsed.host == "10.0.2.2" ||
                parsed.host.startsWith("192.168.")
            )
        if (!parsed.isHttps && !isLocalHttp) {
            throw IllegalArgumentException("Adres API musi używać szyfrowanego protokołu https://.")
        }
        return rawUrl
    }

    private fun buildGeminiRequest(
        baseUrl: String,
        modelId: String,
        apiKey: String,
        systemPrompt: String,
        historyTurns: List<ChatTurn>,
        userMessage: String,
        stream: Boolean,
        jsonOutput: Boolean,
        maxTokens: Int
    ): Request {
        val action = if (stream) "streamGenerateContent?alt=sse" else "generateContent"
        val cleanModel = modelId.removePrefix("models/")
        val url = "$baseUrl/models/$cleanModel:$action"

        val contents = JSONArray().apply {
            historyTurns.forEach { turn ->
                put(
                    JSONObject().apply {
                        put("role", if (turn.role == "user") "user" else "model")
                        put("parts", JSONArray().put(JSONObject().put("text", turn.text)))
                    }
                )
            }
            put(
                JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().put(JSONObject().put("text", userMessage)))
                }
            )
        }

        val genConfig = JSONObject().apply {
            put("maxOutputTokens", maxTokens)
            if (jsonOutput) {
                put("responseMimeType", "application/json")
            }
        }

        val body = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
            )
            put("contents", contents)
            put("generationConfig", genConfig)
        }

        return Request.Builder()
            .url(url)
            .header("x-goog-api-key", apiKey)
            .post(body.toString().toRequestBody(jsonMediaType))
            .build()
    }

    private fun buildOpenAiRequest(
        providerType: AiProviderType,
        baseUrl: String,
        modelId: String,
        apiKey: String,
        systemPrompt: String,
        historyTurns: List<ChatTurn>,
        userMessage: String,
        stream: Boolean,
        forceJsonObject: Boolean,
        maxTokens: Int
    ): Request {
        val url = if (baseUrl.endsWith("/chat/completions")) baseUrl else "$baseUrl/chat/completions"

        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            historyTurns.forEach { turn ->
                put(
                    JSONObject()
                        .put("role", if (turn.role == "user") "user" else "assistant")
                        .put("content", turn.text)
                )
            }
            put(JSONObject().put("role", "user").put("content", userMessage))
        }

        val body = JSONObject().apply {
            put("model", modelId)
            put("messages", messages)
            put("stream", stream)
            put("max_tokens", maxTokens)
            if (forceJsonObject) {
                put("response_format", JSONObject().put("type", "json_object"))
            }
        }

        val builder = Request.Builder()
            .url(url)
            .post(body.toString().toRequestBody(jsonMediaType))

        if (apiKey.isNotBlank()) {
            builder.header("Authorization", "Bearer $apiKey")
        }
        if (providerType == AiProviderType.OPENROUTER) {
            builder.header("HTTP-Referer", "https://atlasprawapracy.app")
            builder.header("X-Title", "Atlas Prawa Pracy")
        }
        return builder.build()
    }

    private fun buildAnthropicRequest(
        baseUrl: String,
        modelId: String,
        apiKey: String,
        systemPrompt: String,
        historyTurns: List<ChatTurn>,
        userMessage: String,
        stream: Boolean,
        maxTokens: Int
    ): Request {
        val url = if (baseUrl.endsWith("/messages")) baseUrl else "$baseUrl/messages"

        val messages = JSONArray().apply {
            historyTurns.forEach { turn ->
                put(
                    JSONObject()
                        .put("role", if (turn.role == "user") "user" else "assistant")
                        .put("content", turn.text)
                )
            }
            put(JSONObject().put("role", "user").put("content", userMessage))
        }

        val body = JSONObject().apply {
            put("model", modelId)
            put("system", systemPrompt)
            put("max_tokens", maxTokens)
            put("stream", stream)
            put("messages", messages)
        }

        return Request.Builder()
            .url(url)
            .header("x-api-key", apiKey)
            .header("anthropic-version", "2023-06-01")
            .post(body.toString().toRequestBody(jsonMediaType))
            .build()
    }

    private fun extractSseDelta(providerType: AiProviderType, jsonPayload: String): String {
        val obj = runCatching { JSONObject(jsonPayload) }.getOrNull() ?: return ""
        return when (providerType) {
            AiProviderType.GEMINI_API -> {
                val candidates = obj.optJSONArray("candidates") ?: return ""
                val first = candidates.optJSONObject(0) ?: return ""
                val parts = first.optJSONObject("content")?.optJSONArray("parts") ?: return ""
                buildString {
                    for (i in 0 until parts.length()) {
                        append(parts.optJSONObject(i)?.optString("text").orEmpty())
                    }
                }
            }
            AiProviderType.ANTHROPIC -> {
                if (obj.optString("type") == "content_block_delta") {
                    obj.optJSONObject("delta")?.optString("text").orEmpty()
                } else {
                    ""
                }
            }
            AiProviderType.OPENAI,
            AiProviderType.GROQ,
            AiProviderType.OPENROUTER,
            AiProviderType.CUSTOM_OPENAI -> {
                val choices = obj.optJSONArray("choices") ?: return ""
                val first = choices.optJSONObject(0) ?: return ""
                first.optJSONObject("delta")?.optString("content")
                    ?: first.optJSONObject("message")?.optString("content")
                    ?: ""
            }
            AiProviderType.FIREBASE_AI -> ""
        }
    }

    private fun extractUnaryText(providerType: AiProviderType, rawJson: String): String {
        val obj = JSONObject(rawJson)
        return when (providerType) {
            AiProviderType.GEMINI_API -> {
                val parts = obj.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                if (parts == null) "" else buildString {
                    for (i in 0 until parts.length()) {
                        append(parts.optJSONObject(i)?.optString("text").orEmpty())
                    }
                }
            }
            AiProviderType.ANTHROPIC -> {
                val content = obj.optJSONArray("content")
                if (content == null) "" else buildString {
                    for (i in 0 until content.length()) {
                        val block = content.optJSONObject(i)
                        if (block?.optString("type") == "text") {
                            append(block.optString("text"))
                        }
                    }
                }
            }
            AiProviderType.OPENAI,
            AiProviderType.GROQ,
            AiProviderType.OPENROUTER,
            AiProviderType.CUSTOM_OPENAI -> {
                obj.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    .orEmpty()
            }
            AiProviderType.FIREBASE_AI -> ""
        }
    }

    private fun buildHttpException(response: Response): AiApiException {
        val raw = runCatching { response.body?.string().orEmpty() }.getOrDefault("")
        val parsedMsg = runCatching {
            val json = JSONObject(raw)
            json.optJSONObject("error")?.optString("message")
                ?.takeIf { it.isNotBlank() }
                ?: json.optString("message").takeIf { it.isNotBlank() }
        }.getOrNull()
        val detail = parsedMsg ?: raw.take(240).ifBlank { response.message }
        return AiApiException(
            statusCode = response.code,
            message = "HTTP ${response.code}: $detail"
        )
    }

    private suspend fun awaitCall(call: Call): Response =
        suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    if (cont.isActive) cont.resume(response) else response.close()
                }
            })
        }

    companion object {
        private val OPENAI_COMPATIBLE_TYPES = setOf(
            AiProviderType.OPENAI,
            AiProviderType.GROQ,
            AiProviderType.OPENROUTER,
            AiProviderType.CUSTOM_OPENAI
        )

        fun extractJsonObject(raw: String): String {
            val trimmed = raw.trim()
                .removePrefix("```json")
                .removePrefix("```JSON")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val start = trimmed.indexOf('{')
            val end = trimmed.lastIndexOf('}')
            return if (start >= 0 && end > start) {
                trimmed.substring(start, end + 1)
            } else {
                trimmed
            }
        }
    }
}
