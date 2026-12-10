package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AtlasAppContainer
import com.example.ai.ChatTurn
import com.example.ai.LegalAiService
import com.example.ai.formatAiErrorMessage
import com.example.data.local.AiProviderProfileEntity
import com.example.data.local.AiProviderType
import com.example.data.local.ArticleEntity
import com.example.data.local.CustomQuizEntity
import com.example.data.local.QuestionEntity
import com.example.data.model.ContestCatalog
import com.example.data.repository.ActiveAiSelection
import com.example.data.repository.AiConfigStore
import com.example.data.repository.AtlasRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class SavedAiProfileUi(
    val entity: AiProviderProfileEntity,
    val providerType: AiProviderType,
    val maskedKeyHint: String,
    val isActive: Boolean
)

data class UiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
    val isError: Boolean = false,
    val promptTopic: String = ""
)

sealed interface AssistantActionFeedback {
    data object Idle : AssistantActionFeedback
    data object Busy : AssistantActionFeedback
    data class ArticleSaved(val articleId: Int, val title: String) : AssistantActionFeedback
    data class QuizCreated(val quizId: Int, val title: String) : AssistantActionFeedback
    data class Error(val message: String) : AssistantActionFeedback
}

data class AiAssistantUiState(
    val messages: List<UiChatMessage> = emptyList(),
    val inputText: String = "",
    val isGeneratingReply: Boolean = false,
    val actionFeedback: AssistantActionFeedback = AssistantActionFeedback.Idle,
    val activeAiSelection: ActiveAiSelection = ActiveAiSelection(),
    val savedProfiles: List<SavedAiProfileUi> = emptyList()
) {
    val quickPrompts: List<String> = listOf(
        "Kiedy umowa na czas określony staje się umową na czas nieokreślony?",
        "Jakie są wymiary i zasady obliczania stażu urlopu wypoczynkowego?",
        "W jakich terminach można odwołać się do sądu pracy od wypowiedzenia?",
        "Jakie normy czasu pracy obowiązują młodocianych i osoby niepełnosprawne?"
    )
}

class AiAssistantViewModel(
    private val container: AtlasAppContainer
) : ViewModel() {
    private val repository: AtlasRepository = container.repository
    private val aiConfigStore: AiConfigStore = container.aiConfigStore
    private val aiService: LegalAiService = container.aiService

    private val _baseState = MutableStateFlow(AiAssistantUiState())
    val uiState: StateFlow<AiAssistantUiState> = combine(
        _baseState,
        aiConfigStore.activeSelection,
        aiConfigStore.profiles
    ) { base, activeSelection, profiles ->
        val profileItems = profiles.map { entity ->
            SavedAiProfileUi(
                entity = entity,
                providerType = AiProviderType.fromName(entity.providerType),
                maskedKeyHint = aiConfigStore.maskedApiKeyHint(entity.id),
                isActive = activeSelection.profileId == entity.id
            )
        }
        base.copy(
            activeAiSelection = activeSelection,
            savedProfiles = profileItems
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AiAssistantUiState(activeAiSelection = aiConfigStore.activeSelection.value)
    )

    private var activeReplyJob: Job? = null

    fun updateInput(text: String) {
        _baseState.update { it.copy(inputText = text) }
    }

    fun clearFeedback() {
        _baseState.update { it.copy(actionFeedback = AssistantActionFeedback.Idle) }
    }

    fun resetConversation() {
        activeReplyJob?.cancel()
        _baseState.update {
            it.copy(
                messages = emptyList(),
                isGeneratingReply = false,
                actionFeedback = AssistantActionFeedback.Idle
            )
        }
    }

    fun selectFirebaseModel(modelId: String) {
        viewModelScope.launch {
            aiConfigStore.selectFirebaseModel(modelId)
        }
    }

    fun selectAiProfile(profileId: String) {
        viewModelScope.launch {
            aiConfigStore.selectProfile(profileId)
        }
    }

    fun saveAiProfile(
        name: String,
        providerType: AiProviderType,
        modelId: String,
        baseUrl: String,
        apiKey: String,
        existingId: String? = null
    ) {
        viewModelScope.launch {
            aiConfigStore.saveProfile(
                name = name,
                providerType = providerType,
                modelId = modelId,
                baseUrl = baseUrl,
                apiKey = apiKey,
                activate = true,
                existingId = existingId
            )
        }
    }

    fun deleteAiProfile(profileId: String) {
        viewModelScope.launch {
            aiConfigStore.deleteProfile(profileId)
        }
    }

    fun sendMessage(overridePrompt: String? = null) {
        val rawPrompt = (overridePrompt ?: _baseState.value.inputText).trim()
        if (rawPrompt.isBlank() || _baseState.value.isGeneratingReply) return

        val historyTurns = _baseState.value.messages
            .filter { !it.isError && it.text.isNotBlank() }
            .map { msg ->
                ChatTurn(role = if (msg.isUser) "user" else "model", text = msg.text)
            }

        val userMsg = UiChatMessage(isUser = true, text = rawPrompt, promptTopic = rawPrompt)
        val assistantMsgId = UUID.randomUUID().toString()
        val placeholderMsg = UiChatMessage(
            id = assistantMsgId,
            isUser = false,
            text = "",
            isStreaming = true,
            promptTopic = rawPrompt
        )

        _baseState.update {
            it.copy(
                messages = it.messages + userMsg + placeholderMsg,
                inputText = if (overridePrompt == null) "" else it.inputText,
                isGeneratingReply = true,
                actionFeedback = AssistantActionFeedback.Idle
            )
        }

        activeReplyJob = viewModelScope.launch {
            try {
                var fullText = ""
                aiService.streamChatReply(historyTurns, rawPrompt).collect { partial ->
                    fullText = partial
                    updateAssistantMessage(assistantMsgId) {
                        it.copy(text = partial, isStreaming = true)
                    }
                }
                updateAssistantMessage(assistantMsgId) {
                    it.copy(text = fullText, isStreaming = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AiAssistantViewModel", "Chat reply failed", e)
                updateAssistantMessage(assistantMsgId) {
                    it.copy(
                        text = formatAiErrorMessage(e),
                        isStreaming = false,
                        isError = true
                    )
                }
            } finally {
                _baseState.update { it.copy(isGeneratingReply = false) }
            }
        }
    }

    private fun updateAssistantMessage(
        messageId: String,
        transform: (UiChatMessage) -> UiChatMessage
    ) {
        _baseState.update { state ->
            state.copy(
                messages = state.messages.map { msg ->
                    if (msg.id == messageId) transform(msg) else msg
                }
            )
        }
    }

    fun saveMessageAsArticle(message: UiChatMessage, categoryId: Int = 2) {
        if (message.text.isBlank() || _baseState.value.actionFeedback == AssistantActionFeedback.Busy) return
        val topic = message.promptTopic.ifBlank { "Zagadnienie prawa pracy" }
        val catName = ContestCatalog.byId(categoryId).name
        viewModelScope.launch {
            _baseState.update { it.copy(actionFeedback = AssistantActionFeedback.Busy) }
            try {
                val draft = aiService.generateArticleDraft(
                    topic = "$topic (na podstawie wyjaśnień prawa pracy)",
                    categoryName = catName
                )
                val savedId = repository.saveArticle(
                    ArticleEntity(
                        categoryId = categoryId,
                        title = draft.title,
                        subtitle = draft.subtitle,
                        legalBasis = draft.legalBasis,
                        readingMinutes = draft.readingMinutes,
                        takeawaysSerialized = draft.takeaways.joinToString("\n"),
                        content = draft.content,
                        source = ArticleEntity.SOURCE_AI
                    )
                )
                _baseState.update {
                    it.copy(actionFeedback = AssistantActionFeedback.ArticleSaved(savedId, draft.title))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AiAssistantViewModel", "Failed to convert chat message to article", e)
                _baseState.update {
                    it.copy(actionFeedback = AssistantActionFeedback.Error(formatAiErrorMessage(e)))
                }
            }
        }
    }

    fun createQuizFromMessage(message: UiChatMessage, categoryId: Int = 2) {
        if (message.text.isBlank() || _baseState.value.actionFeedback == AssistantActionFeedback.Busy) return
        val topic = message.promptTopic.ifBlank { message.text.take(80) }
        val catName = ContestCatalog.byId(categoryId).name
        viewModelScope.launch {
            _baseState.update { it.copy(actionFeedback = AssistantActionFeedback.Busy) }
            try {
                val draft = aiService.generateQuizDraft(
                    topic = topic,
                    categoryName = catName,
                    questionCount = 5
                )
                val entities = draft.questions.map { q ->
                    QuestionEntity(
                        categoryId = categoryId,
                        questionText = q.questionText,
                        optionA = q.optionA,
                        optionB = q.optionB,
                        optionC = q.optionC,
                        correctIndex = q.correctIndex,
                        source = QuestionEntity.SOURCE_AI,
                        explanation = q.explanation,
                        legalBasis = q.legalBasis
                    )
                }
                val quizId = repository.saveCustomQuizWithNewQuestions(
                    title = draft.title,
                    description = draft.description,
                    categoryId = categoryId,
                    source = CustomQuizEntity.SOURCE_AI,
                    newQuestions = entities
                )
                _baseState.update {
                    it.copy(actionFeedback = AssistantActionFeedback.QuizCreated(quizId, draft.title))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AiAssistantViewModel", "Failed to generate quiz from chat", e)
                _baseState.update {
                    it.copy(actionFeedback = AssistantActionFeedback.Error(formatAiErrorMessage(e)))
                }
            }
        }
    }

    companion object {
        fun factory(container: AtlasAppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AiAssistantViewModel(container) as T
                }
            }
    }
}
