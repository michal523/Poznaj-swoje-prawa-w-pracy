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
import com.example.data.local.CustomQuizEntity
import com.example.data.local.CustomQuizWithCount
import com.example.data.local.QuestionEntity
import com.example.data.local.QuizSessionEntity
import com.example.data.model.ContestCatalog
import com.example.data.model.LessonModel
import com.example.data.repository.AtlasRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class QuizMode {
    EXAM,
    CATEGORY,
    MISTAKES,
    CUSTOM,
    ARTICLE_MINI,
    LESSON
}

sealed interface AiExplanationUiState {
    data object Idle : AiExplanationUiState
    data object Loading : AiExplanationUiState
    data class Streaming(val text: String) : AiExplanationUiState
    data class Success(val text: String) : AiExplanationUiState
    data class Error(val message: String) : AiExplanationUiState
}

data class QuizHubUiState(
    val categories: List<CategoryEntity> = emptyList(),
    val categoryCounts: Map<Int, Int> = emptyMap(),
    val customQuizzes: List<CustomQuizWithCount> = emptyList(),
    val recentSessions: List<QuizSessionEntity> = emptyList(),
    val totalQuestions: Int = 0,
    val answeredCount: Int = 0,
    val masteredCount: Int = 0,
    val reviewCount: Int = 0
)

data class QuizSessionUiState(
    val isActive: Boolean = false,
    val isFinished: Boolean = false,
    val mode: QuizMode = QuizMode.CATEGORY,
    val title: String = "",
    val categoryId: Int? = null,
    val lessonId: Int? = null,
    val isExtendedLesson: Boolean = false,
    val questions: List<QuestionEntity> = emptyList(),
    val currentIndex: Int = 0,
    val selectedAnswers: Map<Int, Int> = emptyMap(),
    val isTimed: Boolean = false,
    val remainingSeconds: Int = 0,
    val elapsedSeconds: Int = 0,
    val aiExplanationState: AiExplanationUiState = AiExplanationUiState.Idle,
    val isAiDrawerOpen: Boolean = false,
    val aiFollowUpTurns: List<ChatTurn> = emptyList(),
    val aiFollowUpInput: String = "",
    val aiFollowUpSending: Boolean = false,
    val aiFollowUpStreaming: String = "",
    val aiFollowUpError: String? = null,
    val emptyMessage: String? = null
) {
    val currentQuestion: QuestionEntity?
        get() = questions.getOrNull(currentIndex)

    val currentSelectedOption: Int?
        get() = currentQuestion?.let { selectedAnswers[it.id] }

    val correctCount: Int
        get() = questions.count { q -> selectedAnswers[q.id] == q.correctIndex }
}

data class ManualDraftQuestion(
    val questionText: String = "",
    val optionA: String = "",
    val optionB: String = "",
    val optionC: String = "",
    val correctIndex: Int = 0
)

data class CustomQuizBuilderState(
    val title: String = "",
    val description: String = "",
    val categoryId: Int = 2,
    val aiTopic: String = "",
    val aiQuestionCount: Int = 5,
    val aiState: AiDraftState = AiDraftState.Idle,
    val draftQuestions: List<ManualDraftQuestion> = listOf(ManualDraftQuestion()),
    val validationError: String? = null
)

class QuizViewModel(
    private val container: AtlasAppContainer
) : ViewModel() {
    private val repository: AtlasRepository = container.repository
    private val aiService: LegalAiService = container.aiService

    private val _sessionState = MutableStateFlow(QuizSessionUiState())
    val sessionState: StateFlow<QuizSessionUiState> = _sessionState.asStateFlow()

    private val _builderState = MutableStateFlow(CustomQuizBuilderState())
    val builderState: StateFlow<CustomQuizBuilderState> = _builderState.asStateFlow()

    private var timerJob: Job? = null
    private var aiJob: Job? = null
    private var followUpJob: Job? = null

    init {
        viewModelScope.launch {
            container.ensureDatabaseReady()
        }
    }

    private data class HubCounts(
        val total: Int,
        val answered: Int,
        val mastered: Int,
        val review: Int
    )

    private val countsFlow = combine(
        repository.totalQuestionCount,
        repository.answeredCount,
        repository.masteredCount,
        repository.reviewCount
    ) { total, answered, mastered, review ->
        HubCounts(total, answered, mastered, review)
    }

    val hubState: StateFlow<QuizHubUiState> = combine(
        repository.categories,
        repository.categoryQuestionCounts,
        repository.customQuizzes,
        repository.recentSessions,
        countsFlow
    ) { categories, catCounts, customQuizzes, sessions, counts ->
        QuizHubUiState(
            categories = categories,
            categoryCounts = catCounts.associate { it.categoryId to it.totalCount },
            customQuizzes = customQuizzes,
            recentSessions = sessions,
            totalQuestions = counts.total,
            answeredCount = counts.answered,
            masteredCount = counts.mastered,
            reviewCount = counts.review
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = QuizHubUiState()
    )

    fun startExamSimulation(questionCount: Int) {
        viewModelScope.launch {
            container.ensureDatabaseReady()
            val questions = repository.getRandomExamQuestions(questionCount)
            val totalSeconds = questionCount * 60
            beginSession(
                mode = QuizMode.EXAM,
                title = "Symulacja etapu szkolnego ($questionCount pytań)",
                categoryId = null,
                questions = questions,
                isTimed = true,
                initialSeconds = totalSeconds
            )
        }
    }

    fun startCategoryPractice(categoryId: Int, questionLimit: Int = 15) {
        viewModelScope.launch {
            container.ensureDatabaseReady()
            val questions = repository.getCategoryQuizQuestions(categoryId, questionLimit)
            val catName = ContestCatalog.byId(categoryId).name
            beginSession(
                mode = QuizMode.CATEGORY,
                title = catName,
                categoryId = categoryId,
                questions = questions,
                isTimed = false,
                initialSeconds = 0
            )
        }
    }

    fun startMistakesReview() {
        viewModelScope.launch {
            container.ensureDatabaseReady()
            val questions = repository.getMistakeQuizQuestions()
            if (questions.isEmpty()) {
                _sessionState.value = QuizSessionUiState(
                    isActive = false,
                    emptyMessage = "Brak błędnych odpowiedzi do powtórki! Rozwiąż test, aby zbierać trudniejsze pytania."
                )
            } else {
                beginSession(
                    mode = QuizMode.MISTAKES,
                    title = "Powtórka błędnych odpowiedzi",
                    categoryId = null,
                    questions = questions,
                    isTimed = false,
                    initialSeconds = 0
                )
            }
        }
    }

    fun startCustomQuiz(quizId: Int) {
        viewModelScope.launch {
            container.ensureDatabaseReady()
            val quiz = repository.getCustomQuiz(quizId)
            val questions = repository.getCustomQuizQuestions(quizId)
            if (questions.isEmpty()) {
                _sessionState.value = QuizSessionUiState(
                    isActive = false,
                    emptyMessage = "Ten własny test nie zawiera jeszcze żadnych pytań."
                )
            } else {
                beginSession(
                    mode = QuizMode.CUSTOM,
                    title = quiz?.title ?: "Własny test",
                    categoryId = quiz?.categoryId,
                    questions = questions,
                    isTimed = false,
                    initialSeconds = 0
                )
            }
        }
    }

    fun startMiniQuizFromIds(title: String, categoryId: Int, questionIds: List<Int>) {
        viewModelScope.launch {
            container.ensureDatabaseReady()
            val questions = if (questionIds.isNotEmpty()) {
                repository.getQuestionsByIds(questionIds)
            } else {
                repository.getCategoryQuizQuestions(categoryId, 5)
            }
            beginSession(
                mode = QuizMode.ARTICLE_MINI,
                title = title,
                categoryId = categoryId,
                questions = questions,
                isTimed = false,
                initialSeconds = 0
            )
        }
    }

    fun startLessonQuiz(lesson: LessonModel) {
        viewModelScope.launch {
            container.ensureDatabaseReady()
            val questions = repository.getQuestionsForLesson(lesson)
            beginSession(
                mode = QuizMode.LESSON,
                title = "Sprawdzian: Lekcja ${lesson.order}",
                categoryId = lesson.categoryId,
                questions = questions,
                isTimed = false,
                initialSeconds = 0,
                lessonId = lesson.id,
                isExtendedLesson = lesson.isExtended
            )
        }
    }

    fun clearEmptyMessage() {
        _sessionState.update { it.copy(emptyMessage = null) }
    }

    private fun beginSession(
        mode: QuizMode,
        title: String,
        categoryId: Int?,
        questions: List<QuestionEntity>,
        isTimed: Boolean,
        initialSeconds: Int,
        lessonId: Int? = null,
        isExtendedLesson: Boolean = false
    ) {
        timerJob?.cancel()
        aiJob?.cancel()
        followUpJob?.cancel()
        _sessionState.value = QuizSessionUiState(
            isActive = questions.isNotEmpty(),
            isFinished = false,
            mode = mode,
            title = title,
            categoryId = categoryId,
            lessonId = lessonId,
            isExtendedLesson = isExtendedLesson,
            questions = questions,
            currentIndex = 0,
            selectedAnswers = emptyMap(),
            isTimed = isTimed,
            remainingSeconds = initialSeconds,
            elapsedSeconds = 0,
            aiExplanationState = AiExplanationUiState.Idle,
            isAiDrawerOpen = false,
            aiFollowUpTurns = emptyList(),
            aiFollowUpInput = "",
            aiFollowUpSending = false,
            aiFollowUpStreaming = "",
            aiFollowUpError = null,
            emptyMessage = if (questions.isEmpty()) "Brak pytań w wybranym dziale." else null
        )
        if (questions.isNotEmpty()) {
            startTimer(isTimed)
        }
    }

    private fun startTimer(isTimed: Boolean) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val cur = _sessionState.value
                if (!cur.isActive || cur.isFinished) break
                if (isTimed) {
                    val nextRemaining = (cur.remainingSeconds - 1).coerceAtLeast(0)
                    _sessionState.update {
                        it.copy(
                            remainingSeconds = nextRemaining,
                            elapsedSeconds = it.elapsedSeconds + 1
                        )
                    }
                    if (nextRemaining == 0) {
                        finishQuiz()
                        break
                    }
                } else {
                    _sessionState.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
                }
            }
        }
    }

    fun selectAnswer(optionIndex: Int) {
        val cur = _sessionState.value
        val question = cur.currentQuestion ?: return
        if (cur.selectedAnswers.containsKey(question.id)) return

        val isCorrect = optionIndex == question.correctIndex
        _sessionState.update {
            it.copy(selectedAnswers = it.selectedAnswers + (question.id to optionIndex))
        }
        viewModelScope.launch {
            repository.recordAnswer(
                questionId = question.id,
                isCorrect = isCorrect,
                isExtended = question.isExtended || cur.isExtendedLesson
            )
        }
    }

    private fun resetAiForQuestionChange() {
        aiJob?.cancel()
        followUpJob?.cancel()
    }

    fun nextQuestion() {
        val cur = _sessionState.value
        resetAiForQuestionChange()
        if (cur.currentIndex + 1 < cur.questions.size) {
            _sessionState.update {
                it.copy(
                    currentIndex = it.currentIndex + 1,
                    aiExplanationState = AiExplanationUiState.Idle,
                    isAiDrawerOpen = false,
                    aiFollowUpTurns = emptyList(),
                    aiFollowUpInput = "",
                    aiFollowUpSending = false,
                    aiFollowUpStreaming = "",
                    aiFollowUpError = null
                )
            }
        } else {
            finishQuiz()
        }
    }

    fun previousQuestion() {
        val cur = _sessionState.value
        resetAiForQuestionChange()
        if (cur.currentIndex > 0) {
            _sessionState.update {
                it.copy(
                    currentIndex = it.currentIndex - 1,
                    aiExplanationState = AiExplanationUiState.Idle,
                    isAiDrawerOpen = false,
                    aiFollowUpTurns = emptyList(),
                    aiFollowUpInput = "",
                    aiFollowUpSending = false,
                    aiFollowUpStreaming = "",
                    aiFollowUpError = null
                )
            }
        }
    }

    fun jumpToQuestion(index: Int) {
        val cur = _sessionState.value
        if (index in cur.questions.indices) {
            resetAiForQuestionChange()
            _sessionState.update {
                it.copy(
                    currentIndex = index,
                    aiExplanationState = AiExplanationUiState.Idle,
                    isAiDrawerOpen = false,
                    aiFollowUpTurns = emptyList(),
                    aiFollowUpInput = "",
                    aiFollowUpSending = false,
                    aiFollowUpStreaming = "",
                    aiFollowUpError = null
                )
            }
        }
    }

    fun finishQuiz() {
        val cur = _sessionState.value
        if (!cur.isActive || cur.isFinished) return
        timerJob?.cancel()
        resetAiForQuestionChange()
        val correct = cur.correctCount
        val total = cur.questions.size
        _sessionState.update { it.copy(isFinished = true) }
        viewModelScope.launch {
            if (cur.mode == QuizMode.LESSON && cur.lessonId != null) {
                repository.recordLessonAttempt(cur.lessonId, correct, total)
            }
            if (!cur.isExtendedLesson) {
                repository.saveQuizSession(
                    QuizSessionEntity(
                        mode = cur.mode.name,
                        title = cur.title,
                        categoryId = cur.categoryId,
                        totalQuestions = total,
                        correctCount = correct,
                        durationSeconds = cur.elapsedSeconds
                    )
                )
            }
        }
    }

    fun exitQuiz() {
        timerJob?.cancel()
        resetAiForQuestionChange()
        _sessionState.value = QuizSessionUiState()
    }

    fun explainCurrentQuestionWithAi() {
        val cur = _sessionState.value
        val question = cur.currentQuestion ?: return
        val selected = cur.selectedAnswers[question.id]

        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _sessionState.update {
                it.copy(
                    isAiDrawerOpen = true,
                    aiExplanationState = AiExplanationUiState.Loading
                )
            }
            try {
                var finalText = ""
                aiService.streamQuestionExplanation(question, selected).collect { partial ->
                    finalText = partial
                    _sessionState.update {
                        it.copy(aiExplanationState = AiExplanationUiState.Streaming(partial))
                    }
                }
                if (finalText.isNotBlank()) {
                    _sessionState.update {
                        it.copy(aiExplanationState = AiExplanationUiState.Success(finalText))
                    }
                } else {
                    _sessionState.update {
                        it.copy(aiExplanationState = AiExplanationUiState.Error("Model AI zwrócił pustą odpowiedź."))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("QuizViewModel", "AI explanation failed", e)
                _sessionState.update {
                    it.copy(aiExplanationState = AiExplanationUiState.Error(formatAiErrorMessage(e)))
                }
            }
        }
    }

    fun updateFollowUpInput(text: String) {
        _sessionState.update { it.copy(aiFollowUpInput = text, aiFollowUpError = null) }
    }

    fun clearFollowUpThread() {
        followUpJob?.cancel()
        _sessionState.update {
            it.copy(
                aiFollowUpTurns = emptyList(),
                aiFollowUpStreaming = "",
                aiFollowUpSending = false,
                aiFollowUpError = null
            )
        }
    }

    fun sendFollowUpQuestion(preset: String? = null) {
        val cur = _sessionState.value
        val question = cur.currentQuestion ?: return
        val text = (preset ?: cur.aiFollowUpInput).trim()
        if (text.isEmpty() || cur.aiFollowUpSending) return
        val selected = cur.selectedAnswers[question.id]
        val priorHistory = buildList {
            val exp = cur.aiExplanationState
            if (exp is AiExplanationUiState.Success && cur.aiFollowUpTurns.isEmpty()) {
                add(ChatTurn(role = "model", text = exp.text))
            }
            addAll(cur.aiFollowUpTurns)
        }

        followUpJob?.cancel()
        followUpJob = viewModelScope.launch {
            _sessionState.update {
                it.copy(
                    isAiDrawerOpen = true,
                    aiFollowUpInput = if (preset == null) "" else it.aiFollowUpInput,
                    aiFollowUpTurns = it.aiFollowUpTurns + ChatTurn(role = "user", text = text),
                    aiFollowUpSending = true,
                    aiFollowUpStreaming = "",
                    aiFollowUpError = null
                )
            }
            try {
                var full = ""
                aiService.streamQuestionFollowUp(
                    question = question,
                    selectedOptionIndex = selected,
                    historyTurns = priorHistory,
                    userMessage = text
                ).collect { partial ->
                    full = partial
                    _sessionState.update { it.copy(aiFollowUpStreaming = partial) }
                }
                if (full.isNotBlank()) {
                    _sessionState.update {
                        it.copy(
                            aiFollowUpTurns = it.aiFollowUpTurns + ChatTurn(role = "model", text = full),
                            aiFollowUpSending = false,
                            aiFollowUpStreaming = ""
                        )
                    }
                } else {
                    _sessionState.update {
                        it.copy(
                            aiFollowUpSending = false,
                            aiFollowUpStreaming = "",
                            aiFollowUpError = "Model AI zwrócił pustą odpowiedź."
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("QuizViewModel", "AI follow-up failed", e)
                _sessionState.update {
                    it.copy(
                        aiFollowUpSending = false,
                        aiFollowUpStreaming = "",
                        aiFollowUpError = formatAiErrorMessage(e)
                    )
                }
            }
        }
    }

    fun resetBuilder() {
        _builderState.value = CustomQuizBuilderState()
    }

    fun updateBuilder(transform: (CustomQuizBuilderState) -> CustomQuizBuilderState) {
        _builderState.update { transform(it).copy(validationError = null) }
    }

    fun addManualDraftQuestion() {
        _builderState.update {
            it.copy(draftQuestions = it.draftQuestions + ManualDraftQuestion())
        }
    }

    fun updateManualDraftQuestion(index: Int, transform: (ManualDraftQuestion) -> ManualDraftQuestion) {
        _builderState.update { state ->
            val updated = state.draftQuestions.toMutableList()
            if (index in updated.indices) {
                updated[index] = transform(updated[index])
            }
            state.copy(draftQuestions = updated, validationError = null)
        }
    }

    fun removeManualDraftQuestion(index: Int) {
        _builderState.update { state ->
            if (state.draftQuestions.size <= 1) return@update state
            val updated = state.draftQuestions.toMutableList()
            if (index in updated.indices) updated.removeAt(index)
            state.copy(draftQuestions = updated)
        }
    }

    fun generateAiCustomQuiz(onCreatedAndPlay: ((Int) -> Unit)? = null) {
        val state = _builderState.value
        val topic = state.aiTopic.ifBlank { state.title }.trim()
        if (topic.isBlank()) {
            _builderState.update {
                it.copy(validationError = "Podaj temat testu dla generatora AI.")
            }
            return
        }
        val catName = ContestCatalog.byId(state.categoryId).name
        viewModelScope.launch {
            _builderState.update { it.copy(aiState = AiDraftState.Loading, validationError = null) }
            try {
                val draft = aiService.generateQuizDraft(
                    topic = topic,
                    categoryName = catName,
                    questionCount = state.aiQuestionCount
                )
                val entities = draft.questions.map { q ->
                    QuestionEntity(
                        categoryId = state.categoryId,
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
                val savedQuizId = repository.saveCustomQuizWithNewQuestions(
                    title = draft.title.ifBlank { topic },
                    description = draft.description.ifBlank { "Test wygenerowany przez AI ($catName)" },
                    categoryId = state.categoryId,
                    source = CustomQuizEntity.SOURCE_AI,
                    newQuestions = entities
                )
                _builderState.update { it.copy(aiState = AiDraftState.Generated) }
                onCreatedAndPlay?.invoke(savedQuizId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("QuizViewModel", "Failed to generate custom quiz via AI", e)
                _builderState.update {
                    it.copy(aiState = AiDraftState.Error(formatAiErrorMessage(e)))
                }
            }
        }
    }

    fun saveManualCustomQuiz(onSaved: (Int) -> Unit) {
        val state = _builderState.value
        val validQuestions = state.draftQuestions.filter {
            it.questionText.isNotBlank() && it.optionA.isNotBlank() && it.optionB.isNotBlank() && it.optionC.isNotBlank()
        }
        if (state.title.isBlank()) {
            _builderState.update { it.copy(validationError = "Wpisz nazwę testu.") }
            return
        }
        if (validQuestions.isEmpty()) {
            _builderState.update {
                it.copy(validationError = "Dodaj przynajmniej jedno kompletne pytanie z odpowiedziami A, B i C.")
            }
            return
        }
        viewModelScope.launch {
            val entities = validQuestions.map { q ->
                QuestionEntity(
                    categoryId = state.categoryId,
                    questionText = q.questionText.trim(),
                    optionA = q.optionA.trim(),
                    optionB = q.optionB.trim(),
                    optionC = q.optionC.trim(),
                    correctIndex = q.correctIndex.coerceIn(0, 2),
                    source = QuestionEntity.SOURCE_USER
                )
            }
            val quizId = repository.saveCustomQuizWithNewQuestions(
                title = state.title.trim(),
                description = state.description.trim().ifBlank {
                    "Własny test (${validQuestions.size} pytań)"
                },
                categoryId = state.categoryId,
                source = CustomQuizEntity.SOURCE_USER,
                newQuestions = entities
            )
            onSaved(quizId)
        }
    }

    fun deleteCustomQuiz(quizId: Int) {
        viewModelScope.launch {
            repository.deleteCustomQuiz(quizId)
        }
    }

    companion object {
        fun factory(container: AtlasAppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return QuizViewModel(container) as T
                }
            }
    }
}
