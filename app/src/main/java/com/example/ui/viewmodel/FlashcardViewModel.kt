package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AtlasAppContainer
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
    val aiExplanationState: AiExplanationUiState = AiExplanationUiState.Idle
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

    private var aiJob: Job? = null

    init {
        viewModelScope.launch {
            container.ensureDatabaseReady()
        }
    }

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

    val uiState: StateFlow<FlashcardUiState> = combine(
        repository.categories,
        repository.allQuestions,
        repository.allProgress,
        controlFlow,
        _aiState
    ) { categories, questions, progressList, ctrl, aiState ->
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
            masteredCount = progressList.count { it.flashcardMastered },
            reviewCount = progressList.count { it.needsReview },
            aiExplanationState = aiState
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = FlashcardUiState()
    )

    fun selectCategory(categoryId: Int?) {
        aiJob?.cancel()
        _selectedCategoryId.value = if (_selectedCategoryId.value == categoryId) null else categoryId
        _currentIndex.value = 0
        _isFlipped.value = false
        _aiState.value = AiExplanationUiState.Idle
    }

    fun toggleNeedsReviewOnly() {
        aiJob?.cancel()
        _onlyNeedsReview.value = !_onlyNeedsReview.value
        _currentIndex.value = 0
        _isFlipped.value = false
        _aiState.value = AiExplanationUiState.Idle
    }

    fun flipCard() {
        _isFlipped.value = !_isFlipped.value
    }

    fun shuffleDeck() {
        aiJob?.cancel()
        _shuffleSeed.value = _shuffleSeed.value + 1
        _currentIndex.value = 0
        _isFlipped.value = false
        _aiState.value = AiExplanationUiState.Idle
    }

    fun nextCard() {
        val deckSize = uiState.value.deck.size
        if (deckSize == 0) return
        aiJob?.cancel()
        _currentIndex.value = (_currentIndex.value + 1) % deckSize
        _isFlipped.value = false
        _aiState.value = AiExplanationUiState.Idle
    }

    fun previousCard() {
        val deckSize = uiState.value.deck.size
        if (deckSize == 0) return
        aiJob?.cancel()
        _currentIndex.value = if (_currentIndex.value - 1 < 0) deckSize - 1 else _currentIndex.value - 1
        _isFlipped.value = false
        _aiState.value = AiExplanationUiState.Idle
    }

    fun markMastered(mastered: Boolean) {
        val card = uiState.value.currentCard ?: return
        viewModelScope.launch {
            repository.setFlashcardStatus(card.id, mastered)
            nextCard()
        }
    }

    fun explainCurrentCardWithAi() {
        val card = uiState.value.currentCard ?: return
        if (!card.explanation.isNullOrBlank()) {
            _aiState.value = AiExplanationUiState.Success(card.explanation)
            return
        }
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _aiState.value = AiExplanationUiState.Loading
            try {
                var full = ""
                aiService.streamQuestionExplanation(card, card.correctIndex).collect { partial ->
                    full = partial
                    _aiState.value = AiExplanationUiState.Streaming(partial)
                }
                if (full.isNotBlank()) {
                    _aiState.value = AiExplanationUiState.Success(full)
                    repository.saveAiExplanation(card.id, full, card.legalBasis)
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
