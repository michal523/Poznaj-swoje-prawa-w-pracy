package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val shortName: String,
    val description: String,
    val legalScope: String
)

@Entity(
    tableName = "questions",
    indices = [Index("categoryId"), Index("source")]
)
data class QuestionEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val categoryId: Int,
    val questionText: String,
    val optionA: String,
    val optionB: String,
    val optionC: String,
    val correctIndex: Int,
    val source: String = SOURCE_OFFICIAL,
    val explanation: String? = null,
    val legalBasis: String? = null,
    val lessonId: Int = 0,
    val tip: String? = null,
    val updateNote: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val isExtended: Boolean
        get() = source == SOURCE_EXTENDED || id >= 9000 || categoryId == 17

    fun optionAt(index: Int): String = when (index) {
        0 -> optionA
        1 -> optionB
        else -> optionC
    }

    companion object {
        const val SOURCE_OFFICIAL = "OFFICIAL"
        const val SOURCE_USER = "USER"
        const val SOURCE_AI = "AI"
        const val SOURCE_EXTENDED = "EXTENDED"
    }
}

@Entity(tableName = "question_progress")
data class QuestionProgressEntity(
    @PrimaryKey val questionId: Int,
    val timesAnswered: Int = 0,
    val timesCorrect: Int = 0,
    val needsReview: Boolean = false,
    val flashcardMastered: Boolean = false,
    val lastAnsweredAt: Long = 0L
)

@Entity(
    tableName = "articles",
    indices = [Index("categoryId"), Index("source")]
)
data class ArticleEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val categoryId: Int,
    val title: String,
    val subtitle: String,
    val legalBasis: String,
    val readingMinutes: Int = 4,
    val takeawaysSerialized: String = "",
    val content: String,
    val relatedQuestionIdsCsv: String = "",
    val imageUri: String? = null,
    val source: String = SOURCE_BUILTIN,
    val isBookmarked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun takeawaysList(): List<String> =
        takeawaysSerialized.split("\n").map { it.trim() }.filter { it.isNotEmpty() }

    fun relatedIdsList(): List<Int> =
        relatedQuestionIdsCsv.split(",").mapNotNull { it.trim().toIntOrNull() }

    companion object {
        const val SOURCE_BUILTIN = "BUILTIN"
        const val SOURCE_USER = "USER"
        const val SOURCE_AI = "AI"
    }
}

@Entity(tableName = "custom_quizzes")
data class CustomQuizEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val description: String,
    val categoryId: Int,
    val source: String = SOURCE_USER,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val SOURCE_USER = "USER"
        const val SOURCE_AI = "AI"
    }
}

@Entity(
    tableName = "custom_quiz_questions",
    primaryKeys = ["quizId", "questionId"],
    indices = [Index("questionId")]
)
data class CustomQuizQuestionCrossRef(
    val quizId: Int,
    val questionId: Int,
    val sortOrder: Int = 0
)

@Entity(tableName = "quiz_sessions")
data class QuizSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val mode: String,
    val title: String,
    val categoryId: Int? = null,
    val totalQuestions: Int,
    val correctCount: Int,
    val durationSeconds: Int,
    val completedAt: Long = System.currentTimeMillis()
)

enum class AiProviderType(
    val displayName: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val suggestedModels: List<String>,
    val requiresApiKey: Boolean = true
) {
    FIREBASE_AI(
        displayName = "Firebase AI (Wbudowane)",
        defaultBaseUrl = "",
        defaultModel = "gemini-4-hydrogen",
        suggestedModels = listOf("gemini-4-hydrogen", "gemini-3.5-flash-lite", "gemini-3.8-flash"),
        requiresApiKey = false
    ),
    GEMINI_API(
        displayName = "Gemini API (AI Studio)",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        defaultModel = "gemini-2.5-flash",
        suggestedModels = listOf("gemini-2.5-flash", "gemini-2.5-pro", "gemini-2.5-flash-lite")
    ),
    OPENAI(
        displayName = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        suggestedModels = listOf("gpt-4o-mini", "gpt-4o", "gpt-4.1-mini")
    ),
    ANTHROPIC(
        displayName = "Anthropic (Claude)",
        defaultBaseUrl = "https://api.anthropic.com/v1",
        defaultModel = "claude-3-5-haiku-latest",
        suggestedModels = listOf("claude-3-5-haiku-latest", "claude-3-7-sonnet-latest")
    ),
    GROQ(
        displayName = "Groq",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "llama-3.3-70b-versatile",
        suggestedModels = listOf("llama-3.3-70b-versatile", "llama-3.1-8b-instant")
    ),
    OPENROUTER(
        displayName = "OpenRouter",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "google/gemini-2.5-flash",
        suggestedModels = listOf("google/gemini-2.5-flash", "openai/gpt-4o-mini", "anthropic/claude-3.5-sonnet")
    ),
    CUSTOM_OPENAI(
        displayName = "Własne API (OpenAI)",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        suggestedModels = listOf("gpt-4o-mini", "llama3.1"),
        requiresApiKey = false
    );

    companion object {
        fun fromName(name: String): AiProviderType =
            entries.firstOrNull { it.name == name } ?: FIREBASE_AI
    }
}

@Entity(tableName = "ai_profiles")
data class AiProviderProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val providerType: String,
    val modelId: String,
    val baseUrl: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "lesson_progress")
data class LessonProgressEntity(
    @PrimaryKey val lessonId: Int,
    val isRead: Boolean = false,
    val bestCorrect: Int = 0,
    val bestTotal: Int = 0,
    val attempts: Int = 0,
    val completedAt: Long = 0L
)
