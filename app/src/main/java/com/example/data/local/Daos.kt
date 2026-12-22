package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class CategoryQuestionCount(
    val categoryId: Int,
    val totalCount: Int
)

data class CustomQuizWithCount(
    val id: Int,
    val title: String,
    val description: String,
    val categoryId: Int,
    val source: String,
    val createdAt: Long,
    val questionCount: Int
)

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY id ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>)
}

@Dao
interface QuestionDao {
    @Query("SELECT * FROM questions ORDER BY id ASC")
    fun observeAll(): Flow<List<QuestionEntity>>

    @Query("SELECT * FROM questions WHERE categoryId = :categoryId ORDER BY id ASC")
    fun observeByCategory(categoryId: Int): Flow<List<QuestionEntity>>

    @Query("SELECT * FROM questions WHERE categoryId = :categoryId ORDER BY id ASC")
    suspend fun getByCategory(categoryId: Int): List<QuestionEntity>

    @Query("SELECT * FROM questions ORDER BY RANDOM() LIMIT :limit")
    suspend fun getRandomQuestions(limit: Int): List<QuestionEntity>

    @Query("SELECT * FROM questions WHERE categoryId = :categoryId ORDER BY RANDOM() LIMIT :limit")
    suspend fun getRandomQuestionsByCategory(categoryId: Int, limit: Int): List<QuestionEntity>

    @Query("SELECT * FROM questions WHERE id IN (:ids) ORDER BY id ASC")
    suspend fun getByIds(ids: List<Int>): List<QuestionEntity>

    @Query("SELECT * FROM questions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Int): QuestionEntity?

    @Query(
        """
        SELECT q.* FROM questions q
        INNER JOIN question_progress p ON q.id = p.questionId
        WHERE p.needsReview = 1
        ORDER BY p.lastAnsweredAt DESC
        """
    )
    fun observeMistakeQuestions(): Flow<List<QuestionEntity>>

    @Query(
        """
        SELECT q.* FROM questions q
        INNER JOIN question_progress p ON q.id = p.questionId
        WHERE p.needsReview = 1
        ORDER BY p.lastAnsweredAt DESC
        """
    )
    suspend fun getMistakeQuestions(): List<QuestionEntity>

    @Query("SELECT categoryId, COUNT(*) AS totalCount FROM questions GROUP BY categoryId")
    fun observeCategoryCounts(): Flow<List<CategoryQuestionCount>>

    @Query("SELECT COUNT(*) FROM questions")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM questions")
    fun observeTotalCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(questions: List<QuestionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(question: QuestionEntity): Long

    @Query("UPDATE questions SET explanation = :explanation, legalBasis = :legalBasis WHERE id = :questionId")
    suspend fun updateAiExplanation(questionId: Int, explanation: String, legalBasis: String?)

    @Query(
        """
        UPDATE questions
        SET lessonId = :lessonId,
            legalBasis = :legalBasis,
            explanation = :explanation,
            tip = :tip,
            updateNote = :updateNote
        WHERE id = :questionId AND source = 'OFFICIAL'
        """
    )
    suspend fun enrichOfficialQuestion(
        questionId: Int,
        lessonId: Int,
        legalBasis: String?,
        explanation: String?,
        tip: String?,
        updateNote: String?
    )

    @Query(
        """
        SELECT COUNT(*) FROM questions
        WHERE source = 'OFFICIAL' AND (lessonId = 0 OR explanation IS NULL OR explanation = '')
        """
    )
    suspend fun countMissingEnrichment(): Int
}

@Dao
interface ProgressDao {
    @Query("SELECT * FROM question_progress")
    fun observeAll(): Flow<List<QuestionProgressEntity>>

    @Query("SELECT * FROM question_progress WHERE questionId = :questionId LIMIT 1")
    suspend fun getByQuestionId(questionId: Int): QuestionProgressEntity?

    @Query("SELECT COUNT(*) FROM question_progress WHERE questionId < 9000 AND timesAnswered > 0")
    fun observeAnsweredCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM question_progress WHERE questionId < 9000 AND timesCorrect > 0 AND needsReview = 0")
    fun observeMasteredCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM question_progress WHERE questionId < 9000 AND needsReview = 1")
    fun observeReviewCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM question_progress WHERE questionId < 9000 AND flashcardMastered = 1")
    fun observeFlashcardMasteredCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(progress: QuestionProgressEntity)
}

@Dao
interface ArticleDao {
    @Query("SELECT * FROM articles ORDER BY isBookmarked DESC, createdAt DESC, id ASC")
    fun observeAll(): Flow<List<ArticleEntity>>

    @Query("SELECT * FROM articles WHERE id = :id LIMIT 1")
    fun observeById(id: Int): Flow<ArticleEntity?>

    @Query("SELECT * FROM articles WHERE id = :id LIMIT 1")
    suspend fun getById(id: Int): ArticleEntity?

    @Query("SELECT COUNT(*) FROM articles")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(articles: List<ArticleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(article: ArticleEntity): Long

    @Update
    suspend fun update(article: ArticleEntity)

    @Query("UPDATE articles SET isBookmarked = :bookmarked WHERE id = :articleId")
    suspend fun setBookmarked(articleId: Int, bookmarked: Boolean)

    @Query("DELETE FROM articles WHERE id = :articleId AND source != 'BUILTIN'")
    suspend fun deleteUserArticle(articleId: Int)
}

@Dao
interface CustomQuizDao {
    @Query(
        """
        SELECT cq.id, cq.title, cq.description, cq.categoryId, cq.source, cq.createdAt,
               COUNT(cqq.questionId) AS questionCount
        FROM custom_quizzes cq
        LEFT JOIN custom_quiz_questions cqq ON cq.id = cqq.quizId
        GROUP BY cq.id
        ORDER BY cq.createdAt DESC
        """
    )
    fun observeAllWithCounts(): Flow<List<CustomQuizWithCount>>

    @Query(
        """
        SELECT q.* FROM questions q
        INNER JOIN custom_quiz_questions cqq ON q.id = cqq.questionId
        WHERE cqq.quizId = :quizId
        ORDER BY cqq.sortOrder ASC
        """
    )
    suspend fun getQuestionsForQuiz(quizId: Int): List<QuestionEntity>

    @Query("SELECT * FROM custom_quizzes WHERE id = :quizId LIMIT 1")
    suspend fun getQuizById(quizId: Int): CustomQuizEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuiz(quiz: CustomQuizEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCrossRefs(refs: List<CustomQuizQuestionCrossRef>)

    @Query("DELETE FROM custom_quiz_questions WHERE quizId = :quizId")
    suspend fun clearQuizQuestions(quizId: Int)

    @Query("DELETE FROM custom_quizzes WHERE id = :quizId")
    suspend fun deleteQuiz(quizId: Int)
}

@Dao
interface QuizSessionDao {
    @Query("SELECT * FROM quiz_sessions ORDER BY completedAt DESC LIMIT 20")
    fun observeRecentSessions(): Flow<List<QuizSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: QuizSessionEntity): Long
}

@Dao
interface AiProviderDao {
    @Query("SELECT * FROM ai_profiles ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<AiProviderProfileEntity>>

    @Query("SELECT * FROM ai_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AiProviderProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: AiProviderProfileEntity)

    @Query("DELETE FROM ai_profiles WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface LessonProgressDao {
    @Query("SELECT * FROM lesson_progress ORDER BY lessonId ASC")
    fun observeAll(): Flow<List<LessonProgressEntity>>

    @Query("SELECT * FROM lesson_progress WHERE lessonId = :lessonId LIMIT 1")
    suspend fun getByLessonId(lessonId: Int): LessonProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(progress: LessonProgressEntity)
}
