package com.example.data.local

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.ContestCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray

@Database(
    entities = [
        CategoryEntity::class,
        QuestionEntity::class,
        QuestionProgressEntity::class,
        ArticleEntity::class,
        CustomQuizEntity::class,
        CustomQuizQuestionCrossRef::class,
        QuizSessionEntity::class,
        AiProviderProfileEntity::class,
        LessonProgressEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun questionDao(): QuestionDao
    abstract fun progressDao(): ProgressDao
    abstract fun articleDao(): ArticleDao
    abstract fun customQuizDao(): CustomQuizDao
    abstract fun quizSessionDao(): QuizSessionDao
    abstract fun aiProviderDao(): AiProviderDao
    abstract fun lessonProgressDao(): LessonProgressDao

    companion object {
        private const val TAG = "AppDatabase"
        private const val DB_NAME = "atlas_prawa.db"

        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_profiles` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `providerType` TEXT NOT NULL,
                        `modelId` TEXT NOT NULL,
                        `baseUrl` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `questions` ADD COLUMN `lessonId` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `questions` ADD COLUMN `tip` TEXT")
                db.execSQL("ALTER TABLE `questions` ADD COLUMN `updateNote` TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `lesson_progress` (
                        `lessonId` INTEGER NOT NULL,
                        `isRead` INTEGER NOT NULL,
                        `bestCorrect` INTEGER NOT NULL,
                        `bestTotal` INTEGER NOT NULL,
                        `attempts` INTEGER NOT NULL,
                        `completedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`lessonId`)
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val seedMutex = Mutex()
        private val _isSeeded = MutableStateFlow(false)
        val isSeeded: StateFlow<Boolean> = _isSeeded.asStateFlow()

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DB_NAME
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { INSTANCE = it }
            }
        }

        suspend fun ensureSeeded(context: Context): AppDatabase {
            val db = getInstance(context)
            if (_isSeeded.value) return db
            seedMutex.withLock {
                if (_isSeeded.value) return db
                withContext(Dispatchers.IO) {
                    val catCount = db.categoryDao().count()
                    val qCount = db.questionDao().count()
                    val artCount = db.articleDao().count()
                    if (catCount == 0 || qCount == 0 || artCount == 0) {
                        db.withTransaction {
                            if (db.categoryDao().count() == 0) {
                                val categoryEntities = ContestCatalog.categories.map {
                                    CategoryEntity(
                                        id = it.id,
                                        name = it.name,
                                        shortName = it.shortName,
                                        description = it.description,
                                        legalScope = it.legalScope
                                    )
                                }
                                db.categoryDao().insertAll(categoryEntities)
                            }
                            if (db.questionDao().count() == 0) {
                                val questions = loadSeedQuestions(context)
                                db.questionDao().insertAll(questions)
                            }
                            if (db.articleDao().count() == 0) {
                                val articles = loadSeedArticles(context)
                                db.articleDao().insertAll(articles)
                            }
                        }
                        Log.i(TAG, "Database seeded with official questions and starter articles.")
                    }
                    if (db.questionDao().countMissingEnrichment() > 0) {
                        val enriched = loadSeedQuestions(context)
                        db.withTransaction {
                            enriched.forEach { q ->
                                db.questionDao().enrichOfficialQuestion(
                                    questionId = q.id,
                                    lessonId = q.lessonId,
                                    legalBasis = q.legalBasis,
                                    explanation = q.explanation,
                                    tip = q.tip,
                                    updateNote = q.updateNote
                                )
                            }
                        }
                        Log.i(TAG, "Official questions enriched with offline explanations and lesson IDs.")
                    }
                    _isSeeded.value = true
                }
            }
            return db
        }

        internal fun loadSeedQuestions(context: Context): List<QuestionEntity> {
            val jsonText = context.assets.open("questions_bank.json").bufferedReader().use { it.readText() }
            val arr = JSONArray(jsonText)
            val list = ArrayList<QuestionEntity>(arr.length())
            val now = 1700000000000L
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val legalBasis = obj.optString("legalBasis", "").trim().ifEmpty { null }
                val explanation = obj.optString("explanation", "").trim().ifEmpty { null }
                val tip = obj.optString("tip", "").trim().ifEmpty { null }
                val updateNote = if (obj.isNull("updateNote")) {
                    null
                } else {
                    obj.optString("updateNote", "").trim().ifEmpty { null }
                }
                list.add(
                    QuestionEntity(
                        id = obj.getInt("id"),
                        categoryId = obj.getInt("cat"),
                        questionText = obj.getString("q"),
                        optionA = obj.getString("a"),
                        optionB = obj.getString("b"),
                        optionC = obj.getString("c"),
                        correctIndex = obj.getInt("ans"),
                        source = QuestionEntity.SOURCE_OFFICIAL,
                        explanation = explanation,
                        legalBasis = legalBasis,
                        lessonId = obj.optInt("lessonId", 0),
                        tip = tip,
                        updateNote = updateNote,
                        createdAt = now
                    )
                )
            }
            return list
        }

        private fun loadSeedArticles(context: Context): List<ArticleEntity> {
            val jsonText = context.assets.open("articles_seed.json").bufferedReader().use { it.readText() }
            val arr = JSONArray(jsonText)
            val list = ArrayList<ArticleEntity>(arr.length())
            val baseTime = 1700000000000L
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val takeawaysJson = obj.getJSONArray("takeaways")
                val takeaways = (0 until takeawaysJson.length()).map { takeawaysJson.getString(it) }
                val relatedJson = obj.getJSONArray("relatedQuestionIds")
                val related = (0 until relatedJson.length()).map { relatedJson.getInt(it) }
                list.add(
                    ArticleEntity(
                        id = obj.getInt("id"),
                        categoryId = obj.getInt("cat"),
                        title = obj.getString("title"),
                        subtitle = obj.getString("subtitle"),
                        legalBasis = obj.getString("legalBasis"),
                        readingMinutes = obj.optInt("readingMinutes", 4),
                        takeawaysSerialized = takeaways.joinToString("\n"),
                        content = obj.getString("content"),
                        relatedQuestionIdsCsv = related.joinToString(","),
                        source = ArticleEntity.SOURCE_BUILTIN,
                        isBookmarked = false,
                        createdAt = baseTime + i
                    )
                )
            }
            return list
        }
    }
}
