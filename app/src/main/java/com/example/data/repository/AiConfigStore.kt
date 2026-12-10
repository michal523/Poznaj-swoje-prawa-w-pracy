package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.data.local.AiProviderDao
import com.example.data.local.AiProviderProfileEntity
import com.example.data.local.AiProviderType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class FirebaseModelOption(
    val id: String,
    val title: String,
    val badge: String,
    val description: String
)

data class ActiveAiSelection(
    val providerType: AiProviderType = AiProviderType.FIREBASE_AI,
    val modelId: String = "gemini-4-hydrogen",
    val baseUrl: String = "",
    val apiKey: String = "",
    val profileId: String? = null,
    val profileName: String? = null
) {
    val isFirebase: Boolean
        get() = providerType == AiProviderType.FIREBASE_AI

    val chipLabel: String
        get() = if (isFirebase) {
            "Firebase • $modelId"
        } else {
            val labelPrefix = profileName?.takeIf { it.isNotBlank() } ?: providerType.displayName
            "$labelPrefix • $modelId"
        }
}

class AiConfigStore(
    context: Context,
    private val aiProviderDao: AiProviderDao
) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val profiles: Flow<List<AiProviderProfileEntity>> = aiProviderDao.observeAll()

    private val _activeSelection = MutableStateFlow(readFirebaseSelection())
    val activeSelection: StateFlow<ActiveAiSelection> = _activeSelection.asStateFlow()

    init {
        scope.launch {
            refreshActiveSelection()
        }
    }

    private fun readFirebaseSelection(): ActiveAiSelection {
        val model = prefs.getString(KEY_FIREBASE_MODEL, DEFAULT_FIREBASE_MODEL)
            ?.takeIf { it in FIREBASE_MODEL_IDS }
            ?: DEFAULT_FIREBASE_MODEL
        return ActiveAiSelection(
            providerType = AiProviderType.FIREBASE_AI,
            modelId = model,
            baseUrl = "",
            apiKey = "",
            profileId = null,
            profileName = null
        )
    }

    suspend fun resolveActiveSelection(): ActiveAiSelection = withContext(Dispatchers.IO) {
        val mode = prefs.getString(KEY_MODE, MODE_FIREBASE)
        val profileId = prefs.getString(KEY_ACTIVE_PROFILE_ID, null)
        val resolved = if (mode == MODE_PROFILE && !profileId.isNullOrBlank()) {
            val profile = aiProviderDao.getById(profileId)
            if (profile != null) {
                val type = AiProviderType.fromName(profile.providerType)
                val key = prefs.getString(keyPrefName(profile.id), "").orEmpty()
                ActiveAiSelection(
                    providerType = type,
                    modelId = profile.modelId,
                    baseUrl = profile.baseUrl.ifBlank { type.defaultBaseUrl },
                    apiKey = key,
                    profileId = profile.id,
                    profileName = profile.name
                )
            } else {
                prefs.edit().putString(KEY_MODE, MODE_FIREBASE).remove(KEY_ACTIVE_PROFILE_ID).apply()
                readFirebaseSelection()
            }
        } else {
            readFirebaseSelection()
        }
        _activeSelection.value = resolved
        resolved
    }

    suspend fun refreshActiveSelection() {
        resolveActiveSelection()
    }

    suspend fun selectFirebaseModel(modelId: String) {
        val safeModel = modelId.takeIf { it in FIREBASE_MODEL_IDS } ?: DEFAULT_FIREBASE_MODEL
        withContext(Dispatchers.IO) {
            prefs.edit()
                .putString(KEY_MODE, MODE_FIREBASE)
                .putString(KEY_FIREBASE_MODEL, safeModel)
                .apply()
        }
        refreshActiveSelection()
    }

    suspend fun selectProfile(profileId: String) {
        withContext(Dispatchers.IO) {
            prefs.edit()
                .putString(KEY_MODE, MODE_PROFILE)
                .putString(KEY_ACTIVE_PROFILE_ID, profileId)
                .apply()
        }
        refreshActiveSelection()
    }

    suspend fun saveProfile(
        name: String,
        providerType: AiProviderType,
        modelId: String,
        baseUrl: String,
        apiKey: String,
        activate: Boolean = true,
        existingId: String? = null
    ): AiProviderProfileEntity {
        val id = existingId ?: UUID.randomUUID().toString()
        val cleanName = name.trim().ifBlank { providerType.displayName }
        val cleanModel = modelId.trim().ifBlank { providerType.defaultModel }
        val cleanUrl = baseUrl.trim().trimEnd('/').ifBlank { providerType.defaultBaseUrl }
        val cleanKey = apiKey.trim()

        val entity = AiProviderProfileEntity(
            id = id,
            name = cleanName,
            providerType = providerType.name,
            modelId = cleanModel,
            baseUrl = cleanUrl
        )

        withContext(Dispatchers.IO) {
            aiProviderDao.upsert(entity)
            val editor = prefs.edit()
            if (cleanKey.isNotEmpty()) {
                editor.putString(keyPrefName(id), cleanKey)
            } else if (existingId == null) {
                editor.remove(keyPrefName(id))
            }
            if (activate) {
                editor.putString(KEY_MODE, MODE_PROFILE)
                editor.putString(KEY_ACTIVE_PROFILE_ID, id)
            }
            editor.apply()
        }
        refreshActiveSelection()
        return entity
    }

    suspend fun deleteProfile(profileId: String) {
        withContext(Dispatchers.IO) {
            val wasActive = prefs.getString(KEY_MODE, MODE_FIREBASE) == MODE_PROFILE &&
                prefs.getString(KEY_ACTIVE_PROFILE_ID, null) == profileId
            aiProviderDao.deleteById(profileId)
            val editor = prefs.edit().remove(keyPrefName(profileId))
            if (wasActive) {
                val remaining = aiProviderDao.observeAll().first()
                if (remaining.isNotEmpty()) {
                    editor.putString(KEY_MODE, MODE_PROFILE)
                    editor.putString(KEY_ACTIVE_PROFILE_ID, remaining.first().id)
                } else {
                    editor.putString(KEY_MODE, MODE_FIREBASE)
                    editor.remove(KEY_ACTIVE_PROFILE_ID)
                }
            }
            editor.apply()
        }
        refreshActiveSelection()
    }

    fun hasApiKey(profileId: String): Boolean =
        !prefs.getString(keyPrefName(profileId), "").isNullOrBlank()

    fun maskedApiKeyHint(profileId: String): String {
        val key = prefs.getString(keyPrefName(profileId), "").orEmpty()
        return when {
            key.isBlank() -> "Brak klucza"
            key.length <= 6 -> "••••••"
            else -> "•••• ${key.takeLast(4)}"
        }
    }

    private fun keyPrefName(profileId: String): String = "api_key_$profileId"

    companion object {
        private const val PREFS_NAME = "atlas_ai_secrets"
        private const val KEY_MODE = "active_mode"
        private const val KEY_FIREBASE_MODEL = "active_firebase_model"
        private const val KEY_ACTIVE_PROFILE_ID = "active_profile_id"

        private const val MODE_FIREBASE = "FIREBASE"
        private const val MODE_PROFILE = "PROFILE"

        const val DEFAULT_FIREBASE_MODEL = "gemini-4-hydrogen"

        val FIREBASE_MODELS: List<FirebaseModelOption> = listOf(
            FirebaseModelOption(
                id = "gemini-4-hydrogen",
                title = "Gemini 4 Hydrogen",
                badge = "Domyślny",
                description = "Główny wbudowany model z rozumowaniem i automatycznym zapasem na Gemini 3.5 Flash Lite."
            ),
            FirebaseModelOption(
                id = "gemini-3.5-flash-lite",
                title = "Gemini 3.5 Flash Lite",
                badge = "Szybki",
                description = "Lekki i bardzo szybki model do natychmiastowych wyjaśnień i powtórek."
            ),
            FirebaseModelOption(
                id = "gemini-3.8-flash",
                title = "Gemini 3.8 Flash",
                badge = "Precyzyjny",
                description = "Szczegółowa analiza przepisów i generowanie rozbudowanych pytań."
            )
        )

        private val FIREBASE_MODEL_IDS = FIREBASE_MODELS.map { it.id }.toSet()
    }
}
