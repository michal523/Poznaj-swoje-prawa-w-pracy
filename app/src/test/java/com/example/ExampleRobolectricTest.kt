package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.model.ContestCatalog
import com.example.data.repository.AtlasRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name and firebase app from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Atlas Prawa Pracy", appName)
        val googleAppIdRes = context.resources.getIdentifier("google_app_id", "string", context.packageName)
        if (googleAppIdRes != 0) {
            val firebaseApp = com.google.firebase.FirebaseApp.initializeApp(context)
            assertTrue(firebaseApp != null || com.google.firebase.FirebaseApp.getApps(context).isNotEmpty())
        }
    }

    @Test
    fun `seed database populates 407 questions 16 categories and 18 articles`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = AppDatabase.ensureSeeded(context)
        val repo = AtlasRepository(db)

        val categories = repo.categories.first()
        val questions = repo.allQuestions.first()
        val articles = repo.articles.first()

        assertEquals(16, categories.size)
        assertEquals(16, ContestCatalog.categories.size)
        assertEquals(407, questions.size)
        assertEquals(18, articles.size)

        // Verify progress tracking & mistakes queue
        val sampleQ = questions.first()
        repo.recordAnswer(sampleQ.id, isCorrect = false)
        assertEquals(1, repo.reviewCount.first())
        repo.recordAnswer(sampleQ.id, isCorrect = true)
        assertEquals(0, repo.reviewCount.first())
        assertTrue(repo.masteredCount.first() >= 1)
    }

    @Test
    fun `ai config store switches firebase models and manages multiple external api profiles`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val store = com.example.data.repository.AiConfigStore(context, db.aiProviderDao())
            val initial = store.resolveActiveSelection()
            assertTrue(initial.isFirebase)
            assertEquals("gemini-4-hydrogen", initial.modelId)

            store.selectFirebaseModel("gemini-3.8-flash")
            assertEquals("gemini-3.8-flash", store.resolveActiveSelection().modelId)

            val openai = store.saveProfile(
                name = "Mój OpenAI",
                providerType = com.example.data.local.AiProviderType.OPENAI,
                modelId = "gpt-4o-mini",
                baseUrl = "https://api.openai.com/v1",
                apiKey = "sk-test-1234567890",
                activate = true
            )
            val claude = store.saveProfile(
                name = "Claude",
                providerType = com.example.data.local.AiProviderType.ANTHROPIC,
                modelId = "claude-3-5-haiku-latest",
                baseUrl = "https://api.anthropic.com/v1",
                apiKey = "sk-ant-9876543210",
                activate = true
            )

            val activeClaude = store.resolveActiveSelection()
            assertEquals(claude.id, activeClaude.profileId)
            assertEquals("claude-3-5-haiku-latest", activeClaude.modelId)
            assertEquals("•••• 3210", store.maskedApiKeyHint(claude.id))

            store.deleteProfile(claude.id)
            val fallbackSelection = store.resolveActiveSelection()
            assertEquals(openai.id, fallbackSelection.profileId)

            store.deleteProfile(openai.id)
            val backToFirebase = store.resolveActiveSelection()
            assertTrue(backToFirebase.isFirebase)

            val unwrapped = com.example.ai.ExternalAiClient.extractJsonObject(
                "```json\n{\"title\":\"Urlop wypoczynkowy\"}\n```"
            )
            assertEquals("{\"title\":\"Urlop wypoczynkowy\"}", unwrapped)
        } finally {
            db.close()
        }
    }

    @Test
    fun `all 407 official questions have offline explanations legal basis tip and valid lessonId`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val questions = AppDatabase.loadSeedQuestions(context)

        assertEquals(407, questions.size)
        questions.forEach { q ->
            assertTrue("Question ${q.id} missing legalBasis", !q.legalBasis.isNullOrBlank())
            assertTrue("Question ${q.id} missing explanation", !q.explanation.isNullOrBlank())
            assertTrue("Question ${q.id} missing tip", !q.tip.isNullOrBlank())
            assertTrue("Question ${q.id} invalid lessonId=${q.lessonId}", q.lessonId in 1..34)
        }
    }

    @Test
    fun `lessons_seed contains 38 lessons covering 407 unique official questions and 28 extended questions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val lessons = com.example.data.model.LessonsLoader.loadFromAssets(context)

        assertEquals(38, lessons.size)
        val official = lessons.filter { !it.isExtended }
        val extended = lessons.filter { it.isExtended }
        assertEquals(34, official.size)
        assertEquals(4, extended.size)

        val mappedOfficialIds = official.flatMap { it.questionIds }
        assertEquals(407, mappedOfficialIds.size)
        assertEquals(407, mappedOfficialIds.toSet().size)
        assertEquals((1..407).toSet(), mappedOfficialIds.toSet())

        val extraQuestions = extended.flatMap { it.extraQuestions }
        assertEquals(28, extraQuestions.size)
        assertEquals((9001..9028).toSet(), extraQuestions.map { it.id }.toSet())
        extraQuestions.forEach { eq ->
            assertEquals(17, eq.categoryId)
            assertTrue(eq.legalBasis.isNotBlank())
            assertTrue(eq.explanation.isNotBlank())
            assertTrue(eq.tip.isNotBlank())
        }
    }

    @Test
    fun `lesson progress persists and extended questions do not pollute official 407 stats`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = AtlasRepository(db)
            val lessons = com.example.data.model.LessonsLoader.loadFromAssets(context)
            val extendedLesson = lessons.first { it.isExtended }
            val extraQuestion = extendedLesson.extraQuestionEntities().first()

            // Extended question answer must NOT affect official counts
            repo.recordAnswer(extraQuestion.id, isCorrect = false, isExtended = extraQuestion.isExtended)
            repo.setFlashcardStatus(extraQuestion.id, mastered = true, isExtended = extraQuestion.isExtended)
            assertEquals(0, repo.reviewCount.first())
            assertEquals(0, repo.answeredCount.first())
            assertEquals(0, repo.flashcardMasteredCount.first())

            // Lesson progress persists read state and keeps best quiz score
            repo.markLessonRead(extendedLesson.id, read = true)
            repo.recordLessonAttempt(extendedLesson.id, correct = 5, total = 7)
            repo.recordLessonAttempt(extendedLesson.id, correct = 3, total = 7)

            val saved = repo.lessonProgress.first().first { it.lessonId == extendedLesson.id }
            assertTrue(saved.isRead)
            assertEquals(2, saved.attempts)
            assertEquals(5, saved.bestCorrect)
            assertEquals(7, saved.bestTotal)
        } finally {
            db.close()
        }
    }

    @Test
    fun `migration 2 to 3 adds columns and lesson_progress table while preserving user data`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_v2_to_v3_test.db"
        context.deleteDatabase(dbName)
        try {
            val v2Db = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(
                context.getDatabasePath(dbName),
                null
            )
            v2Db.execSQL(
                """
                CREATE TABLE `questions` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `categoryId` INTEGER NOT NULL,
                    `questionText` TEXT NOT NULL,
                    `optionA` TEXT NOT NULL,
                    `optionB` TEXT NOT NULL,
                    `optionC` TEXT NOT NULL,
                    `correctIndex` INTEGER NOT NULL,
                    `source` TEXT NOT NULL,
                    `explanation` TEXT,
                    `legalBasis` TEXT,
                    `createdAt` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            v2Db.execSQL(
                """
                INSERT INTO `questions`
                (`id`, `categoryId`, `questionText`, `optionA`, `optionB`, `optionC`, `correctIndex`, `source`, `createdAt`)
                VALUES (1, 1, 'Pytanie testowe', 'A', 'B', 'C', 0, 'OFFICIAL', 1700000000000)
                """.trimIndent()
            )
            val supportDb = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(
                androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(dbName)
                    .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(2) {
                        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
                        override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldV: Int, newV: Int) = Unit
                    })
                    .build()
            ).writableDatabase

            AppDatabase.MIGRATION_2_3.migrate(supportDb)

            supportDb.query("SELECT id, lessonId, tip, updateNote FROM questions WHERE id = 1").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(1, c.getInt(0))
                assertEquals(0, c.getInt(1))
                assertTrue(c.isNull(2))
                assertTrue(c.isNull(3))
            }
            supportDb.execSQL(
                "INSERT INTO lesson_progress (lessonId, isRead, bestCorrect, bestTotal, attempts, completedAt) VALUES (1, 1, 10, 10, 1, 1700000000000)"
            )
            supportDb.query("SELECT lessonId, isRead, bestCorrect FROM lesson_progress WHERE lessonId = 1").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(1, c.getInt(0))
                assertEquals(1, c.getInt(1))
                assertEquals(10, c.getInt(2))
            }
            supportDb.close()
            v2Db.close()
        } finally {
            context.deleteDatabase(dbName)
        }
    }
}
