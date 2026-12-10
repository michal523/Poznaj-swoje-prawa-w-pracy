package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.ArticleEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.CategoryQuestionCount
import com.example.data.local.CustomQuizEntity
import com.example.data.local.CustomQuizQuestionCrossRef
import com.example.data.local.CustomQuizWithCount
import com.example.data.local.QuestionEntity
import com.example.data.local.QuestionProgressEntity
import com.example.data.local.QuizSessionEntity
import kotlinx.coroutines.flow.Flow

class AtlasRepository(private val db: AppDatabase) {
    private val categoryDao = db.categoryDao()
    private val questionDao = db.questionDao()
    private val progressDao = db.progressDao()
    private val articleDao = db.articleDao()
    private val customQuizDao = db.customQuizDao()
    private val quizSessionDao = db.quizSessionDao()

    val categories: Flow<List<CategoryEntity>> = categoryDao.observeAll()
    val allQuestions: Flow<List<QuestionEntity>> = questionDao.observeAll()
    val allProgress: Flow<List<QuestionProgressEntity>> = progressDao.observeAll()
    val categoryQuestionCounts: Flow<List<CategoryQuestionCount>> = questionDao.observeCategoryCounts()
    val totalQuestionCount: Flow<Int> = questionDao.observeTotalCount()
    val answeredCount: Flow<Int> = progressDao.observeAnsweredCount()
    val masteredCount: Flow<Int> = progressDao.observeMasteredCount()
    val reviewCount: Flow<Int> = progressDao.observeReviewCount()
    val flashcardMasteredCount: Flow<Int> = progressDao.observeFlashcardMasteredCount()
    val mistakeQuestions: Flow<List<QuestionEntity>> = questionDao.observeMistakeQuestions()
    val articles: Flow<List<ArticleEntity>> = articleDao.observeAll()
    val customQuizzes: Flow<List<CustomQuizWithCount>> = customQuizDao.observeAllWithCounts()
    val recentSessions: Flow<List<QuizSessionEntity>> = quizSessionDao.observeRecentSessions()

    fun observeArticle(articleId: Int): Flow<ArticleEntity?> = articleDao.observeById(articleId)

    suspend fun getArticle(articleId: Int): ArticleEntity? = articleDao.getById(articleId)

    suspend fun toggleBookmark(articleId: Int, bookmarked: Boolean) {
        articleDao.setBookmarked(articleId, bookmarked)
    }

    suspend fun saveArticle(article: ArticleEntity): Int {
        return articleDao.insert(article).toInt()
    }

    suspend fun updateArticle(article: ArticleEntity) {
        articleDao.update(article)
    }

    suspend fun deleteUserArticle(articleId: Int) {
        articleDao.deleteUserArticle(articleId)
    }

    suspend fun getQuestionsByIds(ids: List<Int>): List<QuestionEntity> {
        if (ids.isEmpty()) return emptyList()
        return questionDao.getByIds(ids)
    }

    suspend fun getQuestionById(id: Int): QuestionEntity? = questionDao.getById(id)

    suspend fun getRandomExamQuestions(limit: Int): List<QuestionEntity> =
        questionDao.getRandomQuestions(limit)

    suspend fun getCategoryQuizQuestions(categoryId: Int, limit: Int): List<QuestionEntity> =
        questionDao.getRandomQuestionsByCategory(categoryId, limit)

    suspend fun getMistakeQuizQuestions(): List<QuestionEntity> =
        questionDao.getMistakeQuestions()

    suspend fun getCustomQuizQuestions(quizId: Int): List<QuestionEntity> =
        customQuizDao.getQuestionsForQuiz(quizId)

    suspend fun getCustomQuiz(quizId: Int): CustomQuizEntity? =
        customQuizDao.getQuizById(quizId)

    suspend fun recordAnswer(questionId: Int, isCorrect: Boolean) {
        val now = System.currentTimeMillis()
        val existing = progressDao.getByQuestionId(questionId)
        val updated = if (existing == null) {
            QuestionProgressEntity(
                questionId = questionId,
                timesAnswered = 1,
                timesCorrect = if (isCorrect) 1 else 0,
                needsReview = !isCorrect,
                flashcardMastered = isCorrect,
                lastAnsweredAt = now
            )
        } else {
            existing.copy(
                timesAnswered = existing.timesAnswered + 1,
                timesCorrect = existing.timesCorrect + if (isCorrect) 1 else 0,
                needsReview = !isCorrect,
                flashcardMastered = if (isCorrect) existing.flashcardMastered else false,
                lastAnsweredAt = now
            )
        }
        progressDao.upsert(updated)
    }

    suspend fun setFlashcardStatus(questionId: Int, mastered: Boolean) {
        val now = System.currentTimeMillis()
        val existing = progressDao.getByQuestionId(questionId)
        val updated = if (existing == null) {
            QuestionProgressEntity(
                questionId = questionId,
                timesAnswered = 1,
                timesCorrect = if (mastered) 1 else 0,
                needsReview = !mastered,
                flashcardMastered = mastered,
                lastAnsweredAt = now
            )
        } else {
            existing.copy(
                flashcardMastered = mastered,
                needsReview = if (mastered) false else true,
                lastAnsweredAt = now
            )
        }
        progressDao.upsert(updated)
    }

    suspend fun saveAiExplanation(questionId: Int, explanation: String, legalBasis: String?) {
        questionDao.updateAiExplanation(questionId, explanation, legalBasis)
    }

    suspend fun saveCustomQuizWithNewQuestions(
        title: String,
        description: String,
        categoryId: Int,
        source: String,
        newQuestions: List<QuestionEntity>
    ): Int {
        return db.withTransaction {
            val quizId = customQuizDao.insertQuiz(
                CustomQuizEntity(
                    title = title,
                    description = description,
                    categoryId = categoryId,
                    source = source
                )
            ).toInt()
            val refs = newQuestions.mapIndexed { index, q ->
                val qId = questionDao.insert(q).toInt()
                CustomQuizQuestionCrossRef(quizId = quizId, questionId = qId, sortOrder = index)
            }
            customQuizDao.insertCrossRefs(refs)
            quizId
        }
    }

    suspend fun saveCustomQuizFromExistingIds(
        title: String,
        description: String,
        categoryId: Int,
        questionIds: List<Int>
    ): Int {
        return db.withTransaction {
            val quizId = customQuizDao.insertQuiz(
                CustomQuizEntity(
                    title = title,
                    description = description,
                    categoryId = categoryId,
                    source = CustomQuizEntity.SOURCE_USER
                )
            ).toInt()
            val refs = questionIds.distinct().mapIndexed { index, qId ->
                CustomQuizQuestionCrossRef(quizId = quizId, questionId = qId, sortOrder = index)
            }
            customQuizDao.insertCrossRefs(refs)
            quizId
        }
    }

    suspend fun deleteCustomQuiz(quizId: Int) {
        db.withTransaction {
            customQuizDao.clearQuizQuestions(quizId)
            customQuizDao.deleteQuiz(quizId)
        }
    }

    suspend fun saveQuizSession(session: QuizSessionEntity) {
        quizSessionDao.insert(session)
    }
}
