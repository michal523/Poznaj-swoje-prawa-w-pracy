package com.example.ai

import android.util.Log
import com.example.data.local.QuestionEntity
import com.example.data.repository.AiConfigStore
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class GeneratedArticleDraft(
    val title: String,
    val subtitle: String,
    val legalBasis: String,
    val readingMinutes: Int,
    val takeaways: List<String>,
    val content: String
)

data class GeneratedQuizQuestionDraft(
    val questionText: String,
    val optionA: String,
    val optionB: String,
    val optionC: String,
    val correctIndex: Int,
    val legalBasis: String,
    val explanation: String
)

data class GeneratedQuizDraft(
    val title: String,
    val description: String,
    val questions: List<GeneratedQuizQuestionDraft>
)

data class ChatTurn(
    val role: String,
    val text: String
)

class LegalAiService(
    private val aiConfigStore: AiConfigStore
) {
    private val externalClient = ExternalAiClient()

    companion object {
        private const val TAG = "LegalAiService"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }

    private val systemPromptText = """
        Jesteś ekspertem polskiego prawa pracy i konkursu Państwowej Inspekcji Pracy
        „Poznaj swoje prawa w pracy”. Odpowiadasz wyłącznie po polsku, precyzyjnie,
        przystępnie dla uczniów szkół ponadpodstawowych i zawsze powołujesz się na konkretne
        akty prawne oraz artykuły (np. Kodeks pracy, ustawa o minimalnym wynagrodzeniu,
        przepisy BHP, ustawa o zatrudnianiu pracowników tymczasowych).
        Nie wymyślaj nieistniejących przepisów. Jeśli pytanie wykracza poza prawo pracy,
        grzecznie to zaznacz i wskaż właściwy zakres.
    """.trimIndent()

    private val systemPromptContent = content {
        text(systemPromptText)
    }

    private val articleSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string("Zwięzły tytuł artykułu do Atlasu Prawa"),
            "subtitle" to Schema.string("Jednozdaniowe wprowadzenie do tematu"),
            "legalBasis" to Schema.string("Konkretne artykuły i ustawy, np. Art. 152-168 Kodeksu pracy"),
            "readingMinutes" to Schema.integer("Szacowany czas czytania w minutach (2-6)"),
            "takeaways" to Schema.array(
                items = Schema.string(),
                description = "3 do 4 krótkich punktów 'W pigułce' przydatnych na konkurs"
            ),
            "content" to Schema.string("Przejrzysta, merytoryczna treść artykułu podzielona na akapity (użyj \\n\\n między akapitami)")
        )
    )

    private val quizSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string("Nazwa własnego testu"),
            "description" to Schema.string("Krótki opis zakresu testu"),
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "questionText" to Schema.string("Treść pytania jednokrotnego wyboru"),
                        "optionA" to Schema.string("Odpowiedź A"),
                        "optionB" to Schema.string("Odpowiedź B"),
                        "optionC" to Schema.string("Odpowiedź C"),
                        "correctIndex" to Schema.integer("Indeks poprawnej odpowiedzi: 0 dla A, 1 dla B, 2 dla C"),
                        "legalBasis" to Schema.string("Podstawa prawna, np. Art. 36 § 1 KP"),
                        "explanation" to Schema.string("Krótkie wyjaśnienie dlaczego ta odpowiedź jest poprawna")
                    )
                ),
                description = "Lista pytań konkursowych A/B/C"
            )
        )
    )

    private fun thinkingLevelFor(modelName: String): ThinkingLevel =
        if (modelName == FALLBACK_MODEL) ThinkingLevel.MINIMAL else ThinkingLevel.LOW

    private fun textModel(modelName: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPromptContent,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = thinkingLevelFor(modelName)
                }
            }
        )

    private fun jsonModel(
        modelName: String,
        schema: Schema,
        tokens: Int
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = systemPromptContent,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = tokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = thinkingLevelFor(modelName)
            }
        }
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runFirebaseWithFallback(
        selectedModel: String,
        buildModel: (String) -> GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        val primary = buildModel(selectedModel)
        if (selectedModel == FALLBACK_MODEL) {
            return withTimeout(FALLBACK_TIMEOUT_MS) { block(primary) }
        }
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model $selectedModel timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model $selectedModel hit transient error; falling back", e)
        }
        val fallback = buildModel(FALLBACK_MODEL)
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun buildQuestionContextBlock(
        question: QuestionEntity,
        selectedOptionIndex: Int?
    ): String {
        val selectedLabel = selectedOptionIndex?.let { idx ->
            val letter = listOf("A", "B", "C").getOrElse(idx) { "?" }
            "$letter) ${question.optionAt(idx)}"
        } ?: "brak odpowiedzi"
        val correctLetter = listOf("A", "B", "C").getOrElse(question.correctIndex) { "A" }
        return buildString {
            appendLine("Pytanie: ${question.questionText}")
            appendLine("A) ${question.optionA}")
            appendLine("B) ${question.optionB}")
            appendLine("C) ${question.optionC}")
            appendLine("Poprawna odpowiedź: $correctLetter) ${question.optionAt(question.correctIndex)}")
            appendLine("Odpowiedź użytkownika: $selectedLabel")
            if (!question.legalBasis.isNullOrBlank()) {
                appendLine("Podstawa prawna (offline): ${question.legalBasis}")
            }
            if (!question.explanation.isNullOrBlank()) {
                appendLine("Wyjaśnienie (offline): ${question.explanation}")
            }
            if (!question.updateNote.isNullOrBlank()) {
                appendLine("Aktualizacja prawna: ${question.updateNote}")
            }
        }.trim()
    }

    fun streamQuestionExplanation(
        question: QuestionEntity,
        selectedOptionIndex: Int?
    ): Flow<String> = flow {
        val correctLetter = listOf("A", "B", "C").getOrElse(question.correctIndex) { "A" }
        val contextBlock = buildQuestionContextBlock(question, selectedOptionIndex)
        val prompt = """
            Pogłęb wyjaśnienie poniższego pytania z konkursu „Poznaj swoje prawa w pracy”
            (użytkownik ma już krótkie wyjaśnienie offline — nie kopiuj go słowo w słowo, tylko doprecyzuj praktycznie).

            $contextBlock

            Podaj przejrzystą odpowiedź w 3 krótkich częściach:
            1. Podstawa prawna i konkretna reguła (dlaczego $correctLetter jest poprawna, a pozostałe opcje błędne).
            2. Prosty przykład z życia codziennego lub typowa pułapka konkursowa.
            3. Jak najłatwiej to zapamiętać.
        """.trimIndent()

        val selection = aiConfigStore.resolveActiveSelection()
        if (selection.isFirebase) {
            val result = runFirebaseWithFallback(
                selectedModel = selection.modelId,
                buildModel = ::textModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(buffer.toString())
                    }
                }
                buffer.toString()
            }
            if (result.isBlank()) {
                throw IllegalStateException("Model AI zwrócił pustą odpowiedź.")
            }
        } else {
            externalClient.streamChat(
                selection = selection,
                systemPrompt = systemPromptText,
                historyTurns = emptyList(),
                userMessage = prompt
            ).collect { partial -> emit(partial) }
        }
    }

    fun streamQuestionFollowUp(
        question: QuestionEntity,
        selectedOptionIndex: Int?,
        historyTurns: List<ChatTurn>,
        userMessage: String
    ): Flow<String> {
        val contextBlock = buildQuestionContextBlock(question, selectedOptionIndex)
        val seededTurns = buildList {
            add(
                ChatTurn(
                    role = "user",
                    text = "Kontekst pytania konkursowego, o które będę dopytywać:\n\n$contextBlock"
                )
            )
            add(
                ChatTurn(
                    role = "model",
                    text = "Jasne, mam pełny kontekst tego pytania, podstawy prawnej i wyjaśnienia. O co chcesz dopytać?"
                )
            )
            addAll(historyTurns)
        }
        return streamChatReply(historyTurns = seededTurns, userMessage = userMessage)
    }

    fun streamChatReply(
        historyTurns: List<ChatTurn>,
        userMessage: String
    ): Flow<String> = flow {
        val selection = aiConfigStore.resolveActiveSelection()
        if (selection.isFirebase) {
            val sdkHistory: List<Content> = historyTurns.map { turn ->
                content(turn.role) { text(turn.text) }
            }
            val result = runFirebaseWithFallback(
                selectedModel = selection.modelId,
                buildModel = ::textModel
            ) { model ->
                val chat = model.startChat(history = sdkHistory)
                val buffer = StringBuilder()
                chat.sendMessageStream(userMessage).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(buffer.toString())
                    }
                }
                buffer.toString()
            }
            if (result.isBlank()) {
                throw IllegalStateException("Asystent AI zwrócił pustą odpowiedź.")
            }
        } else {
            externalClient.streamChat(
                selection = selection,
                systemPrompt = systemPromptText,
                historyTurns = historyTurns,
                userMessage = userMessage
            ).collect { partial -> emit(partial) }
        }
    }

    suspend fun generateArticleDraft(
        topic: String,
        categoryName: String
    ): GeneratedArticleDraft {
        val selection = aiConfigStore.resolveActiveSelection()
        val prompt = """
            Napisz przystępny, merytoryczny artykuł do poradnika „Atlas Prawa Pracy”
            dla działu: $categoryName.
            Temat artykułu: $topic.
            Uwzględnij aktualne polskie prawo pracy, podaj dokładną podstawę prawną
            oraz 3–4 konkretne punkty „W pigułce” pod kątem konkursu PIP.
        """.trimIndent()

        val jsonText = if (selection.isFirebase) {
            runFirebaseWithFallback(
                selectedModel = selection.modelId,
                buildModel = { modelId -> jsonModel(modelId, articleSchema, 4096) }
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
        } else {
            val jsonPrompt = """
                $prompt

                Zwróć wyłącznie poprawny obiekt JSON (bez żadnego dodatkowego tekstu ani znaczników markdown) o dokładnie takiej strukturze:
                {
                  "title": "Zwięzły tytuł artykułu",
                  "subtitle": "Jednozdaniowe wprowadzenie",
                  "legalBasis": "Konkretne artykuły i ustawy, np. Art. 152-168 Kodeksu pracy",
                  "readingMinutes": 4,
                  "takeaways": ["Punkt 1", "Punkt 2", "Punkt 3"],
                  "content": "Treść artykułu podzielona na akapity (użyj \n\n między akapitami)"
                }
            """.trimIndent()
            externalClient.generateJson(
                selection = selection,
                systemPrompt = systemPromptText,
                userPrompt = jsonPrompt,
                maxTokens = 4096
            )
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Model AI nie wygenerował treści artykułu.")
        }
        val obj = JSONObject(ExternalAiClient.extractJsonObject(jsonText))
        val takeawaysArr = obj.optJSONArray("takeaways")
        val takeaways = if (takeawaysArr != null) {
            (0 until takeawaysArr.length())
                .map { takeawaysArr.getString(it).trim() }
                .filter { it.isNotEmpty() }
        } else {
            emptyList()
        }

        return GeneratedArticleDraft(
            title = obj.getString("title").trim(),
            subtitle = obj.optString("subtitle", "").trim(),
            legalBasis = obj.optString("legalBasis", "").trim(),
            readingMinutes = obj.optInt("readingMinutes", 4).coerceIn(2, 10),
            takeaways = takeaways,
            content = obj.getString("content").trim()
        )
    }

    suspend fun generateQuizDraft(
        topic: String,
        categoryName: String,
        questionCount: Int
    ): GeneratedQuizDraft {
        val selection = aiConfigStore.resolveActiveSelection()
        val safeCount = questionCount.coerceIn(3, 10)
        val prompt = """
            Wygeneruj zestaw $safeCount pytań konkursowych w stylu konkursu PIP
            „Poznaj swoje prawa w pracy” z działu: $categoryName.
            Temat przewodni: $topic.
            Każde pytanie musi mieć dokładnie 3 opcje odpowiedzi (A, B, C), jedną poprawną
            odpowiedź (correctIndex 0, 1 lub 2), podstawę prawną oraz krótkie wyjaśnienie.
        """.trimIndent()

        val jsonText = if (selection.isFirebase) {
            runFirebaseWithFallback(
                selectedModel = selection.modelId,
                buildModel = { modelId -> jsonModel(modelId, quizSchema, 8192) }
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
        } else {
            val jsonPrompt = """
                $prompt

                Zwróć wyłącznie poprawny obiekt JSON (bez żadnego dodatkowego tekstu ani znaczników markdown) o dokładnie takiej strukturze:
                {
                  "title": "Nazwa własnego testu",
                  "description": "Krótki opis zakresu testu",
                  "questions": [
                    {
                      "questionText": "Treść pytania",
                      "optionA": "Odpowiedź A",
                      "optionB": "Odpowiedź B",
                      "optionC": "Odpowiedź C",
                      "correctIndex": 0,
                      "legalBasis": "Art. ... Kodeksu pracy",
                      "explanation": "Krótkie wyjaśnienie"
                    }
                  ]
                }
            """.trimIndent()
            externalClient.generateJson(
                selection = selection,
                systemPrompt = systemPromptText,
                userPrompt = jsonPrompt,
                maxTokens = 8192
            )
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Model AI nie wygenerował pytań testu.")
        }
        val obj = JSONObject(ExternalAiClient.extractJsonObject(jsonText))
        val questionsArr = obj.getJSONArray("questions")
        val questions = (0 until questionsArr.length()).map { i ->
            val q = questionsArr.getJSONObject(i)
            GeneratedQuizQuestionDraft(
                questionText = q.getString("questionText").trim(),
                optionA = q.getString("optionA").trim(),
                optionB = q.getString("optionB").trim(),
                optionC = q.getString("optionC").trim(),
                correctIndex = q.optInt("correctIndex", 0).coerceIn(0, 2),
                legalBasis = q.optString("legalBasis", "").trim(),
                explanation = q.optString("explanation", "").trim()
            )
        }
        return GeneratedQuizDraft(
            title = obj.optString("title", topic).trim(),
            description = obj.optString("description", "").trim(),
            questions = questions
        )
    }
}

fun formatAiErrorMessage(e: Exception): String {
    val raw = e.localizedMessage.orEmpty()
    val lower = raw.lowercase()
    return when {
        e is AiApiException && e.statusCode == 401 ->
            "Błąd klucza API (HTTP 401). Sprawdź poprawność klucza w ustawieniach „Model i API”."
        e is AiApiException && e.statusCode == 404 ->
            "Nie znaleziono modelu lub punktu końcowego API (HTTP 404). Zweryfikuj nazwę modelu oraz Base URL."
        "not initialized" in lower || "firebaseapp" in lower ->
            "Wbudowany tryb Firebase AI nie jest zainicjalizowany w tej kompilacji APK. Możesz włączyć własne API (np. Gemini API, OpenAI, Groq) klikając przycisk modelu na górze."
        "app check" in lower || "403" in lower ->
            "Błąd autoryzacji (HTTP 403). Dla Firebase AI sprawdź App Check, a dla własnego API sprawdź uprawnienia klucza."
        "network" in lower || "unable to resolve host" in lower || "failed to connect" in lower || "timeout" in lower ->
            "Brak połączenia z serwerem AI lub przekroczono czas oczekiwania. Sprawdź internet (baza 407 pytań i poradnik działają offline)."
        "429" in lower || "quota" in lower || "rate limit" in lower ->
            "Przekroczono limit zapytań wybranego API (HTTP 429). Odczekaj chwilę lub zmień model/API na górze."
        else -> raw.ifBlank { "Nie udało się uzyskać odpowiedzi z modelu AI." }
    }
}
