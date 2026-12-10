package com.example

import android.content.Context
import com.example.ai.LegalAiService
import com.example.data.local.AppDatabase
import com.example.data.repository.AtlasRepository

class AtlasAppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: AppDatabase by lazy { AppDatabase.getInstance(appContext) }
    val repository: AtlasRepository by lazy { AtlasRepository(database) }
    val aiService: LegalAiService by lazy { LegalAiService() }

    suspend fun ensureDatabaseReady() {
        AppDatabase.ensureSeeded(appContext)
    }
}
