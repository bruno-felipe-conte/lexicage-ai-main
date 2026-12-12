package com.example.core.language

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Collections
import java.util.WeakHashMap

/**
 * Persistência do idioma-alvo configurado pelo usuário via DataStore (E49 / RF-120).
 * Instalação limpa inicia com `targetLanguage = null` (sem idioma implícito).
 */
class StudyLanguageSettings private constructor(private val appContext: Context) {

    private val dataStoreScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> }
    )

    private val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        scope = dataStoreScope,
        produceFile = { appContext.preferencesDataStoreFile("lexicage_study_language_prefs") }
    )
    private val syncPrefs = appContext.getSharedPreferences(
        "lexicage_study_language_sync_cache",
        Context.MODE_PRIVATE
    )

    @Volatile
    private var cachedTargetLanguage: String? =
        LanguageCatalog.normalizeToBcp47(syncPrefs.getString(SYNC_KEY_TARGET_LANGUAGE, null))

    val targetLanguageFlow: Flow<String?> = dataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
            LanguageCatalog.normalizeToBcp47(prefs[KEY_TARGET_LANGUAGE]).also {
                cachedTargetLanguage = it
            }
        }

    suspend fun getTargetLanguage(): String? = targetLanguageFlow.first().also {
        cachedTargetLanguage = it
    }

    fun getTargetLanguageSync(): String? = cachedTargetLanguage

    suspend fun setTargetLanguage(code: String?): String? {
        if (code == null) {
            cachedTargetLanguage = null
            syncPrefs.edit().remove(SYNC_KEY_TARGET_LANGUAGE).apply()
            runCatching {
                dataStore.edit { prefs ->
                    prefs.remove(KEY_TARGET_LANGUAGE)
                    prefs[KEY_INFERENCE_COMPLETED] = true
                }
            }
            return null
        }
        val normalized = LanguageCatalog.normalizeToBcp47(code) ?: return getTargetLanguage()
        cachedTargetLanguage = normalized
        syncPrefs.edit().putString(SYNC_KEY_TARGET_LANGUAGE, normalized).apply()
        runCatching {
            dataStore.edit { prefs ->
                prefs[KEY_TARGET_LANGUAGE] = normalized
                prefs[KEY_INFERENCE_COMPLETED] = true
            }
        }
        return normalized
    }

    /**
     * Na atualização de uma instalação legada com dados no Room, infere e persiste uma única vez
     * o idioma mais frequente para não jogar usuários existentes no estado vazio (RF-126 / A8).
     * Em instalação limpa sem dados, mantém `null`.
     */
    suspend fun inferAndPersistIfUnset(mostFrequentLanguage: String?): String? {
        val currentPrefs = dataStore.data.catch { emit(emptyPreferences()) }.first()
        val existing = LanguageCatalog.normalizeToBcp47(currentPrefs[KEY_TARGET_LANGUAGE])
        if (existing != null) {
            cachedTargetLanguage = existing
            syncPrefs.edit().putString(SYNC_KEY_TARGET_LANGUAGE, existing).apply()
            return existing
        }
        if (currentPrefs[KEY_INFERENCE_COMPLETED] == true) {
            return null
        }
        val inferred = LanguageCatalog.normalizeToBcp47(mostFrequentLanguage)
        cachedTargetLanguage = inferred
        if (inferred != null) {
            syncPrefs.edit().putString(SYNC_KEY_TARGET_LANGUAGE, inferred).apply()
        } else {
            syncPrefs.edit().remove(SYNC_KEY_TARGET_LANGUAGE).apply()
        }
        runCatching {
            dataStore.edit { prefs ->
                if (inferred != null) {
                    prefs[KEY_TARGET_LANGUAGE] = inferred
                }
                prefs[KEY_INFERENCE_COMPLETED] = true
            }
        }
        return inferred
    }

    suspend fun resetForTest() {
        cachedTargetLanguage = null
        syncPrefs.edit().clear().apply()
        runCatching {
            dataStore.edit { it.clear() }
        }
    }

    companion object {
        private const val SYNC_KEY_TARGET_LANGUAGE = "target_language"
        private val KEY_TARGET_LANGUAGE = stringPreferencesKey("target_language")
        private val KEY_INFERENCE_COMPLETED = booleanPreferencesKey("target_language_inference_completed")
        private val INSTANCES = Collections.synchronizedMap(WeakHashMap<Context, StudyLanguageSettings>())

        fun getInstance(context: Context): StudyLanguageSettings {
            val appCtx = context.applicationContext
            return synchronized(INSTANCES) {
                INSTANCES.getOrPut(appCtx) { StudyLanguageSettings(appCtx) }
            }
        }
    }
}
