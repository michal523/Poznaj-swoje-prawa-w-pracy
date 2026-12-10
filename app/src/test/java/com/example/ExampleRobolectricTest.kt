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
}
