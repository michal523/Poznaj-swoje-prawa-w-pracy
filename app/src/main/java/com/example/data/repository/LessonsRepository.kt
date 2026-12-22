package com.example.data.repository

import android.content.Context
import com.example.data.model.LessonModel
import com.example.data.model.LessonsLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class LessonsRepository(private val context: Context) {
    private val loadMutex = Mutex()

    @Volatile
    private var cachedLessons: List<LessonModel>? = null

    suspend fun getLessons(): List<LessonModel> {
        cachedLessons?.let { return it }
        return loadMutex.withLock {
            cachedLessons?.let { return@withLock it }
            val loaded = withContext(Dispatchers.IO) {
                LessonsLoader.loadFromAssets(context.applicationContext)
            }
            cachedLessons = loaded
            loaded
        }
    }

    suspend fun getLessonById(lessonId: Int): LessonModel? =
        getLessons().firstOrNull { it.id == lessonId }

    suspend fun getAdjacentLessons(lessonId: Int): Pair<LessonModel?, LessonModel?> {
        val list = getLessons()
        val idx = list.indexOfFirst { it.id == lessonId }
        if (idx == -1) return null to null
        val prev = list.getOrNull(idx - 1)
        val next = list.getOrNull(idx + 1)
        return prev to next
    }
}
