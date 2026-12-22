package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AtlasAppContainer
import com.example.data.local.LessonProgressEntity
import com.example.data.model.ContestCatalog
import com.example.data.model.ContestCategoryInfo
import com.example.data.model.LessonModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class CourseFilterMode {
    ALL,
    OFFICIAL,
    EXTENDED
}

data class CourseModuleGroup(
    val category: ContestCategoryInfo,
    val lessons: List<LessonModel>,
    val completedCount: Int,
    val isExtended: Boolean
)

data class CourseUiState(
    val isLoading: Boolean = true,
    val searchQuery: String = "",
    val filterMode: CourseFilterMode = CourseFilterMode.ALL,
    val allLessons: List<LessonModel> = emptyList(),
    val progressMap: Map<Int, LessonProgressEntity> = emptyMap(),
    val modules: List<CourseModuleGroup> = emptyList(),
    val officialLessonsTotal: Int = 34,
    val officialLessonsCompleted: Int = 0,
    val extendedLessonsTotal: Int = 4,
    val extendedLessonsCompleted: Int = 0,
    val totalReadCount: Int = 0,
    val nextRecommendedLesson: LessonModel? = null
)

class CourseViewModel(
    private val container: AtlasAppContainer
) : ViewModel() {
    private val repository = container.repository
    private val lessonsRepository = container.lessonsRepository

    private val _lessons = MutableStateFlow<List<LessonModel>>(emptyList())
    private val _searchQuery = MutableStateFlow("")
    private val _filterMode = MutableStateFlow(CourseFilterMode.ALL)

    init {
        viewModelScope.launch {
            container.ensureDatabaseReady()
            _lessons.value = lessonsRepository.getLessons()
        }
    }

    val uiState: StateFlow<CourseUiState> = combine(
        _lessons,
        repository.lessonProgress,
        _searchQuery,
        _filterMode
    ) { lessons, progressList, query, filterMode ->
        val progressMap = progressList.associateBy { it.lessonId }
        val isCompleted: (LessonModel) -> Boolean = { l ->
            val p = progressMap[l.id]
            p != null && (p.isRead || p.attempts > 0)
        }

        val official = lessons.filter { !it.isExtended }
        val extended = lessons.filter { it.isExtended }
        val q = query.trim().lowercase()

        val filteredLessons = lessons.filter { lesson ->
            val modeOk = when (filterMode) {
                CourseFilterMode.ALL -> true
                CourseFilterMode.OFFICIAL -> !lesson.isExtended
                CourseFilterMode.EXTENDED -> lesson.isExtended
            }
            val queryOk = q.isEmpty() ||
                lesson.title.lowercase().contains(q) ||
                lesson.subtitle.lowercase().contains(q) ||
                lesson.legalBasis.lowercase().contains(q) ||
                lesson.overview.lowercase().contains(q)
            modeOk && queryOk
        }

        val grouped = filteredLessons
            .groupBy { it.categoryId }
            .entries
            .sortedBy { it.key }
            .map { (catId, list) ->
                val sorted = list.sortedBy { it.order }
                CourseModuleGroup(
                    category = ContestCatalog.byId(catId),
                    lessons = sorted,
                    completedCount = sorted.count(isCompleted),
                    isExtended = sorted.all { it.isExtended }
                )
            }

        CourseUiState(
            isLoading = lessons.isEmpty(),
            searchQuery = query,
            filterMode = filterMode,
            allLessons = lessons,
            progressMap = progressMap,
            modules = grouped,
            officialLessonsTotal = official.size,
            officialLessonsCompleted = official.count(isCompleted),
            extendedLessonsTotal = extended.size,
            extendedLessonsCompleted = extended.count(isCompleted),
            totalReadCount = lessons.count { progressMap[it.id]?.isRead == true },
            nextRecommendedLesson = lessons.firstOrNull { !isCompleted(it) } ?: lessons.firstOrNull()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CourseUiState()
    )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setFilterMode(mode: CourseFilterMode) {
        _filterMode.value = mode
    }

    fun markLessonRead(lessonId: Int, read: Boolean) {
        viewModelScope.launch {
            repository.markLessonRead(lessonId, read)
        }
    }

    fun findLesson(lessonId: Int): LessonModel? =
        _lessons.value.firstOrNull { it.id == lessonId }

    fun adjacentLessons(lessonId: Int): Pair<LessonModel?, LessonModel?> {
        val list = _lessons.value
        val idx = list.indexOfFirst { it.id == lessonId }
        if (idx == -1) return null to null
        return list.getOrNull(idx - 1) to list.getOrNull(idx + 1)
    }

    companion object {
        fun factory(container: AtlasAppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return CourseViewModel(container) as T
                }
            }
    }
}
