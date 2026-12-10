package com.example

import android.content.Context
import com.example.ai.LegalAiService
import com.example.data.local.AppDatabase
import com.example.data.repository.AiConfigStore
import com.example.data.repository.AtlasRepository

class AtlasAppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: AppDatabase by lazy { AppDatabase.getInstance(appContext) }
    val repository: AtlasRepository by lazy { AtlasRepository(database) }
    val aiConfigStore: AiConfigStore by lazy { AiConfigStore(appContext, database.aiProviderDao()) }
    val aiService: LegalAiService by lazy { LegalAiService(aiConfigStore) }

    suspend fun ensureDatabaseReady() {
        AppDatabase.ensureSeeded(appContext)
    }
}
