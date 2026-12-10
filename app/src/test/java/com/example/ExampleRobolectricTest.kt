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
}
