package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AtlasAppContainer
import com.example.ai.LegalAiService
import com.example.ai.formatAiErrorMessage
import com.example.data.local.ArticleEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.QuestionEntity
import com.example.data.model.ContestCatalog
import com.example.data.repository.AtlasRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AtlasUiState(
    val isReady: Boolean = false,
    val searchQuery: String = "",
    val selectedCategoryId: Int? = null,
    val showBookmarkedOnly: Boolean = false,
    val categories: List<CategoryEntity> = emptyList(),
    val articles: List<ArticleEntity> = emptyList(),
    val matchingQuestions: List<QuestionEntity> = emptyList(),
    val categoryQuestionCounts: Map<Int, Int> = emptyMap(),
    val totalQuestions: Int = 0,
    val masteredCount: Int = 0,
    val reviewCount: Int = 0
)

sealed interface AiDraftState {
    data object Idle : AiDraftState
    data object Loading : AiDraftState
    data object Generated : AiDraftState
    data class Error(val message: String) : AiDraftState
}

data class ArticleEditorState(
    val editingArticleId: Int? = null,
    val title: String = "",
    val subtitle: String = "",
    val categoryId: Int = 2,
    val legalBasis: String = "",
    val takeawaysText: String = "",
    val content: String = "",
    val imageUri: String? = null,
    val source: String = ArticleEntity.SOURCE_USER,
    val aiTopicPrompt: String = "",
    val aiDraftState: AiDraftState = AiDraftState.Idle,
    val validationError: String? = null
)

class AtlasViewModel(
    private val container: AtlasAppContainer
) : ViewModel() {
    private val repository: AtlasRepository = container.repository
    private val aiService: LegalAiService = container.aiService

    private val _isReady = MutableStateFlow(false)
    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategoryId = MutableStateFlow<Int?>(null)
    private val _showBookmarkedOnly = MutableStateFlow(false)

    private val _editorState = MutableStateFlow(ArticleEditorState())
    val editorState: StateFlow<ArticleEditorState> = _editorState.asStateFlow()

    private val _relatedQuestions = MutableStateFlow<List<QuestionEntity>>(emptyList())
    val relatedQuestions: StateFlow<List<QuestionEntity>> = _relatedQuestions.asStateFlow()

    init {
        viewModelScope.launch {
            container.ensureDatabaseReady()
            _isReady.value = true
        }
    }

    private data class FilterParams(
        val ready: Boolean,
        val query: String,
        val categoryId: Int?,
        val bookmarkedOnly: Boolean
    )

    private data class RepoSnapshot(
        val categories: List<CategoryEntity>,
        val articles: List<ArticleEntity>,
        val questions: List<QuestionEntity>,
        val counts: Map<Int, Int>,
        val mastered: Int,
        val review: Int
    )

    private val filterFlow = combine(
        _isReady,
        _searchQuery,
        _selectedCategoryId,
        _showBookmarkedOnly
    ) { ready, query, catId, bookmarked ->
        FilterParams(ready, query, catId, bookmarked)
    }

    private val repoFlow = combine(
        repository.categories,
        repository.articles,
        repository.allQuestions,
        repository.masteredCount,
        repository.reviewCount
    ) { cats, arts, questions, mastered, review ->
        val counts = questions.groupingBy { it.categoryId }.eachCount()
        RepoSnapshot(cats, arts, questions, counts, mastered, review)
    }

    val uiState: StateFlow<AtlasUiState> = combine(filterFlow, repoFlow) { filters, snap ->
        val q = filters.query.trim().lowercase()
        val filteredArticles = snap.articles.filter { art ->
            val catOk = filters.categoryId == null || art.categoryId == filters.categoryId
            val bmOk = !filters.bookmarkedOnly || art.isBookmarked
            val queryOk = q.isEmpty() ||
                art.title.lowercase().contains(q) ||
                art.subtitle.lowercase().contains(q) ||
                art.legalBasis.lowercase().contains(q) ||
                art.content.lowercase().contains(q)
            catOk && bmOk && queryOk
        }

        val matchingQs = if (q.length >= 2) {
            snap.questions.filter { question ->
                (filters.categoryId == null || question.categoryId == filters.categoryId) &&
                    (question.questionText.lowercase().contains(q) ||
                        question.optionA.lowercase().contains(q) ||
                        question.optionB.lowercase().contains(q) ||
                        question.optionC.lowercase().contains(q))
            }.take(20)
        } else {
            emptyList()
        }

        AtlasUiState(
            isReady = filters.ready,
            searchQuery = filters.query,
            selectedCategoryId = filters.categoryId,
            showBookmarkedOnly = filters.bookmarkedOnly,
            categories = snap.categories,
            articles = filteredArticles,
            matchingQuestions = matchingQs,
            categoryQuestionCounts = snap.counts,
            totalQuestions = snap.questions.size,
            masteredCount = snap.mastered,
            reviewCount = snap.review
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AtlasUiState()
    )

    fun observeArticle(articleId: Int) = repository.observeArticle(articleId)

    fun loadRelatedQuestions(ids: List<Int>, categoryId: Int) {
        viewModelScope.launch {
            val loaded = if (ids.isNotEmpty()) {
                repository.getQuestionsByIds(ids)
            } else {
                repository.getCategoryQuizQuestions(categoryId, 5)
            }
            _relatedQuestions.value = loaded
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(categoryId: Int?) {
        _selectedCategoryId.value = if (_selectedCategoryId.value == categoryId) null else categoryId
    }

    fun toggleBookmarkedFilter() {
        _showBookmarkedOnly.value = !_showBookmarkedOnly.value
    }

    fun toggleBookmark(article: ArticleEntity) {
        viewModelScope.launch {
            repository.toggleBookmark(article.id, !article.isBookmarked)
        }
    }

    fun deleteUserArticle(articleId: Int, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteUserArticle(articleId)
            onDeleted()
        }
    }

    fun startNewArticleEditor(defaultCategoryId: Int? = null) {
        _editorState.value = ArticleEditorState(
            categoryId = defaultCategoryId ?: _selectedCategoryId.value ?: 2,
            source = ArticleEntity.SOURCE_USER
        )
    }

    fun startEditArticle(article: ArticleEntity) {
        _editorState.value = ArticleEditorState(
            editingArticleId = article.id,
            title = article.title,
            subtitle = article.subtitle,
            categoryId = article.categoryId,
            legalBasis = article.legalBasis,
            takeawaysText = article.takeawaysSerialized,
            content = article.content,
            imageUri = article.imageUri,
            source = article.source
        )
    }

    fun updateEditor(transform: (ArticleEditorState) -> ArticleEditorState) {
        _editorState.update { transform(it).copy(validationError = null) }
    }

    fun generateArticleWithAi() {
        val state = _editorState.value
        val topic = state.aiTopicPrompt.ifBlank { state.title }.trim()
        if (topic.isBlank()) {
            _editorState.update {
                it.copy(validationError = "Wpisz temat lub tytuł artykułu dla generatora AI.")
            }
            return
        }
        val catName = ContestCatalog.byId(state.categoryId).name
        viewModelScope.launch {
            _editorState.update { it.copy(aiDraftState = AiDraftState.Loading, validationError = null) }
            try {
                val draft = aiService.generateArticleDraft(topic = topic, categoryName = catName)
                _editorState.update {
                    it.copy(
                        title = draft.title,
                        subtitle = draft.subtitle,
                        legalBasis = draft.legalBasis,
                        takeawaysText = draft.takeaways.joinToString("\n"),
                        content = draft.content,
                        source = ArticleEntity.SOURCE_AI,
                        aiDraftState = AiDraftState.Generated
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AtlasViewModel", "Failed to generate article via AI", e)
                _editorState.update {
                    it.copy(aiDraftState = AiDraftState.Error(formatAiErrorMessage(e)))
                }
            }
        }
    }

    fun saveEditorArticle(onSaved: (Int) -> Unit) {
        val state = _editorState.value
        if (state.title.isBlank() || state.content.isBlank()) {
            _editorState.update {
                it.copy(validationError = "Uzupełnij tytuł oraz treść artykułu.")
            }
            return
        }
        viewModelScope.launch {
            val wordCount = state.content.split(Regex("\\s+")).size
            val readMin = (wordCount / 140).coerceIn(2, 12)
            val cleanedTakeaways = state.takeawaysText
                .lines()
                .map { it.trim().removePrefix("•").removePrefix("-").trim() }
                .filter { it.isNotEmpty() }
                .joinToString("\n")

            val existing = state.editingArticleId?.let { repository.getArticle(it) }
            val entity = ArticleEntity(
                id = existing?.id ?: 0,
                categoryId = state.categoryId,
                title = state.title.trim(),
                subtitle = state.subtitle.trim().ifBlank {
                    ContestCatalog.byId(state.categoryId).name
                },
                legalBasis = state.legalBasis.trim().ifBlank {
                    ContestCatalog.byId(state.categoryId).legalScope
                },
                readingMinutes = readMin,
                takeawaysSerialized = cleanedTakeaways,
                content = state.content.trim(),
                relatedQuestionIdsCsv = existing?.relatedQuestionIdsCsv.orEmpty(),
                imageUri = state.imageUri,
                source = if (existing?.source == ArticleEntity.SOURCE_BUILTIN) {
                    ArticleEntity.SOURCE_BUILTIN
                } else {
                    state.source
                },
                isBookmarked = existing?.isBookmarked ?: false,
                createdAt = existing?.createdAt ?: System.currentTimeMillis()
            )
            val savedId = if (existing != null) {
                repository.updateArticle(entity)
                existing.id
            } else {
                repository.saveArticle(entity)
            }
            onSaved(savedId)
        }
    }

    companion object {
        fun factory(container: AtlasAppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AtlasViewModel(container) as T
                }
            }
    }
}
