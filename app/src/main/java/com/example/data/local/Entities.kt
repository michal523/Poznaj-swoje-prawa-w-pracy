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
    val createdAt: Long = System.currentTimeMillis()
) {
    fun optionAt(index: Int): String = when (index) {
        0 -> optionA
        1 -> optionB
        else -> optionC
    }

    companion object {
        const val SOURCE_OFFICIAL = "OFFICIAL"
        const val SOURCE_USER = "USER"
        const val SOURCE_AI = "AI"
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
