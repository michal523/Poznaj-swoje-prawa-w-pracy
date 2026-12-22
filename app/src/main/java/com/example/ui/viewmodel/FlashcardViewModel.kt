package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AtlasAppContainer
import com.example.ai.ChatTurn
import com.example.ai.LegalAiService
import com.example.ai.formatAiErrorMessage
import com.example.data.local.CategoryEntity
import com.example.data.local.QuestionEntity
import com.example.data.local.QuestionProgressEntity
import com.example.data.repository.AtlasRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FlashcardUiState(
    val categories: List<CategoryEntity> = emptyList(),
    val selectedCategoryId: Int? = null,
    val onlyNeedsReview: Boolean = false,
    val deck: List<QuestionEntity> = emptyList(),
    val progressMap: Map<Int, QuestionProgressEntity> = emptyMap(),
    val currentIndex: Int = 0,
    val isFlipped: Boolean = false,
    val masteredCount: Int = 0,
    val reviewCount: Int = 0,
    val aiExplanationState: AiExplanationUiState = AiExplanationUiState.Idle,
    val isAiDrawerOpen: Boolean = false,
    val aiFollowUpTurns: List<ChatTurn> = emptyList(),
    val aiFollowUpInput: String = "",
    val aiFollowUpSending: Boolean = false,
    val aiFollowUpStreaming: String = "",
    val aiFollowUpError: String? = null
) {
    val currentCard: QuestionEntity?
        get() = deck.getOrNull(currentIndex)
}

class FlashcardViewModel(
    private val container: AtlasAppContainer
) : ViewModel() {
    private val repository: AtlasRepository = container.repository
    private val aiService: LegalAiService = container.aiService

    private val _selectedCategoryId = MutableStateFlow<Int?>(null)
    private val _onlyNeedsReview = MutableStateFlow(false)
    private val _currentIndex = MutableStateFlow(0)
    private val _isFlipped = MutableStateFlow(false)
    private val _shuffleSeed = MutableStateFlow(0)
    private val _aiState = MutableStateFlow<AiExplanationUiState>(AiExplanationUiState.Idle)
    private val _followUp = MutableStateFlow(FollowUpUiData())

    private var aiJob: Job? = null
    private var followUpJob: Job? = null

    init {
        viewModelScope.launch {
            container.ensureDatabaseReady()
        }
    }

    private data class FollowUpUiData(
        val isOpen: Boolean = false,
        val turns: List<ChatTurn> = emptyList(),
        val input: String = "",
        val sending: Boolean = false,
        val streaming: String = "",
        val error: String? = null
    )

    private data class DeckControl(
        val categoryId: Int?,
        val onlyReview: Boolean,
        val index: Int,
        val flipped: Boolean,
        val shuffleSeed: Int
    )

    private val controlFlow = combine(
        _selectedCategoryId,
        _onlyNeedsReview,
        _currentIndex,
        _isFlipped,
        _shuffleSeed
    ) { catId, onlyReview, idx, flipped, seed ->
        DeckControl(catId, onlyReview, idx, flipped, seed)
    }

    private val aiBundleFlow = combine(_aiState, _followUp) { explanation, followUp ->
        explanation to followUp
    }

    val uiState: StateFlow<FlashcardUiState> = combine(
        repository.categories,
        repository.allQuestions,
        repository.allProgress,
        controlFlow,
        aiBundleFlow
    ) { categories, questions, progressList, ctrl, (aiState, followUp) ->
        val progressMap = progressList.associateBy { it.questionId }
        val filtered = questions.filter { q ->
            val catOk = ctrl.categoryId == null || q.categoryId == ctrl.categoryId
            val revOk = !ctrl.onlyReview || (progressMap[q.id]?.needsReview == true)
            catOk && revOk
        }
        val deck = if (ctrl.shuffleSeed == 0) {
            filtered
        } else {
            filtered.shuffled(kotlin.random.Random(ctrl.shuffleSeed))
        }
        val safeIdx = if (deck.isEmpty()) 0 else ctrl.index.coerceIn(0, deck.lastIndex)
        FlashcardUiState(
            categories = categories,
            selectedCategoryId = ctrl.categoryId,
            onlyNeedsReview = ctrl.onlyReview,
            deck = deck,
            progressMap = progressMap,
            currentIndex = safeIdx,
            isFlipped = ctrl.flipped,
            masteredCount = progressList.count { it.questionId < 9000 && it.flashcardMastered },
            reviewCount = progressList.count { it.questionId < 9000 && it.needsReview },
            aiExplanationState = aiState,
            isAiDrawerOpen = followUp.isOpen,
            aiFollowUpTurns = followUp.turns,
            aiFollowUpInput = followUp.input,
            aiFollowUpSending = followUp.sending,
            aiFollowUpStreaming = followUp.streaming,
            aiFollowUpError = followUp.error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = FlashcardUiState()
    )

    private fun resetAiState() {
        aiJob?.cancel()
        followUpJob?.cancel()
        _aiState.value = AiExplanationUiState.Idle
        _followUp.value = FollowUpUiData()
    }

    fun selectCategory(categoryId: Int?) {
        resetAiState()
        _selectedCategoryId.value = if (_selectedCategoryId.value == categoryId) null else categoryId
        _currentIndex.value = 0
        _isFlipped.value = false
    }

    fun toggleNeedsReviewOnly() {
        resetAiState()
        _onlyNeedsReview.value = !_onlyNeedsReview.value
        _currentIndex.value = 0
        _isFlipped.value = false
    }

    fun flipCard() {
        _isFlipped.value = !_isFlipped.value
    }

    fun shuffleDeck() {
        resetAiState()
        _shuffleSeed.value = _shuffleSeed.value + 1
        _currentIndex.value = 0
        _isFlipped.value = false
    }

    fun nextCard() {
        val deckSize = uiState.value.deck.size
        if (deckSize == 0) return
        resetAiState()
        _currentIndex.value = (_currentIndex.value + 1) % deckSize
        _isFlipped.value = false
    }

    fun previousCard() {
        val deckSize = uiState.value.deck.size
        if (deckSize == 0) return
        resetAiState()
        _currentIndex.value = if (_currentIndex.value - 1 < 0) deckSize - 1 else _currentIndex.value - 1
        _isFlipped.value = false
    }

    fun markMastered(mastered: Boolean) {
        val card = uiState.value.currentCard ?: return
        viewModelScope.launch {
            repository.setFlashcardStatus(card.id, mastered, isExtended = card.isExtended)
            nextCard()
        }
    }

    fun explainCurrentCardWithAi() {
        val card = uiState.value.currentCard ?: return
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _followUp.value = _followUp.value.copy(isOpen = true)
            _aiState.value = AiExplanationUiState.Loading
            try {
                var full = ""
                aiService.streamQuestionExplanation(card, card.correctIndex).collect { partial ->
                    full = partial
                    _aiState.value = AiExplanationUiState.Streaming(partial)
                }
                if (full.isNotBlank()) {
                    _aiState.value = AiExplanationUiState.Success(full)
                } else {
                    _aiState.value = AiExplanationUiState.Error("Model AI zwrócił pustą odpowiedź.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("FlashcardViewModel", "Failed AI explanation", e)
                _aiState.value = AiExplanationUiState.Error(formatAiErrorMessage(e))
            }
        }
    }

    fun updateFollowUpInput(text: String) {
        _followUp.value = _followUp.value.copy(input = text, error = null)
    }

    fun clearFollowUpThread() {
        followUpJob?.cancel()
        _followUp.value = FollowUpUiData(isOpen = _followUp.value.isOpen)
    }

    fun sendFollowUpQuestion(preset: String? = null) {
        val card = uiState.value.currentCard ?: return
        val cur = _followUp.value
        val text = (preset ?: cur.input).trim()
        if (text.isEmpty() || cur.sending) return
        val priorHistory = buildList {
            val exp = _aiState.value
            if (exp is AiExplanationUiState.Success && cur.turns.isEmpty()) {
                add(ChatTurn(role = "model", text = exp.text))
            }
            addAll(cur.turns)
        }
        followUpJob?.cancel()
        followUpJob = viewModelScope.launch {
            _followUp.value = cur.copy(
                isOpen = true,
                input = if (preset == null) "" else cur.input,
                turns = cur.turns + ChatTurn(role = "user", text = text),
                sending = true,
                streaming = "",
                error = null
            )
            try {
                var full = ""
                aiService.streamQuestionFollowUp(
                    question = card,
                    selectedOptionIndex = card.correctIndex,
                    historyTurns = priorHistory,
                    userMessage = text
                ).collect { partial ->
                    full = partial
                    _followUp.value = _followUp.value.copy(streaming = partial)
                }
                if (full.isNotBlank()) {
                    _followUp.value = _followUp.value.copy(
                        turns = _followUp.value.turns + ChatTurn(role = "model", text = full),
                        sending = false,
                        streaming = ""
                    )
                } else {
                    _followUp.value = _followUp.value.copy(
                        sending = false,
                        streaming = "",
                        error = "Model AI zwrócił pustą odpowiedź."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("FlashcardViewModel", "Failed AI follow-up", e)
                _followUp.value = _followUp.value.copy(
                    sending = false,
                    streaming = "",
                    error = formatAiErrorMessage(e)
                )
            }
        }
    }

    companion object {
        fun factory(container: AtlasAppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return FlashcardViewModel(container) as T
                }
            }
    }
}
