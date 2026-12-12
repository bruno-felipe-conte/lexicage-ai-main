package com.example.data.language

import android.content.Context
import androidx.compose.runtime.Immutable
import com.example.core.language.LanguageCatalog
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

@Immutable
data class CustomLanguageProfile(
    val isoCode: String,
    val displayName: String,
    val nativeName: String,
    val bcp47Locale: String,
    val digitalInkTag: String,
    val pedagogicalDirective: String,
    val flagEmoji: String = "🌐",
    val supportsConjugationTable: Boolean = true
)

@Immutable
data class UserLanguagesState(
    val addedLanguageCodes: List<String> = emptyList(),
    val activeLanguageCode: String? = null,
    val customProfiles: List<CustomLanguageProfile> = emptyList()
)

/**
 * Repositório local para gerenciamento de idiomas de estudo ("Meus Idiomas") e perfis
 * dinâmicos/customizados via BCP-47 (E49 / RF-122, RF-123).
 *
 * Princípio de produto: não há idioma-alvo padrão implícito (instalação limpa inicia
 * com lista vazia e `activeLanguageCode = null`). Todos os códigos são normalizados
 * para BCP-47 canônico via [LanguageCatalog].
 */
class UserLanguageProfileRepository(context: Context) {

    private val appContext: Context = context.applicationContext
    private val prefs by lazy {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val _state = MutableStateFlow(UserLanguagesState())
    val state: StateFlow<UserLanguagesState> = _state.asStateFlow()

    init {
        val initial = loadPersistedState()
        LanguageCatalog.registerCustomProfiles(initial.customProfiles)
        _state.value = initial
    }

    fun addBuiltInLanguage(rawCode: String): UserLanguagesState {
        val bcp47 = normalizeKnownOrCustomBcp47(rawCode) ?: return _state.value
        val current = _state.value
        val nextAdded = if (bcp47 in current.addedLanguageCodes) {
            current.addedLanguageCodes
        } else {
            current.addedLanguageCodes + bcp47
        }
        val nextActive = current.activeLanguageCode ?: bcp47
        if (nextAdded == current.addedLanguageCodes && nextActive == current.activeLanguageCode) {
            return current
        }
        val updated = current.copy(
            addedLanguageCodes = nextAdded,
            activeLanguageCode = nextActive
        )
        persistAndEmit(updated)
        return updated
    }

    fun setActiveLanguage(rawCode: String): UserLanguagesState {
        val bcp47 = normalizeKnownOrCustomBcp47(rawCode) ?: return _state.value
        val current = _state.value
        val nextAdded = if (bcp47 in current.addedLanguageCodes) {
            current.addedLanguageCodes
        } else {
            current.addedLanguageCodes + bcp47
        }
        val updated = current.copy(
            addedLanguageCodes = nextAdded,
            activeLanguageCode = bcp47
        )
        persistAndEmit(updated)
        return updated
    }

    fun syncFromTargetLanguage(rawCode: String?): UserLanguagesState {
        if (rawCode.isNullOrBlank()) return _state.value
        val bcp47 = normalizeKnownOrCustomBcp47(rawCode) ?: return _state.value
        val current = _state.value
        if (current.activeLanguageCode == bcp47 && bcp47 in current.addedLanguageCodes) {
            return current
        }
        return setActiveLanguage(bcp47)
    }

    /**
     * Remove [rawCode] da lista pessoal. Nunca permite remover o último idioma quando
     * há apenas 1 idioma na lista. Se o idioma removido for o ativo atual, promove o primeiro restante.
     */
    fun removeLanguage(rawCode: String): Boolean {
        val bcp47 = normalizeKnownOrCustomBcp47(rawCode)
            ?: rawCode.trim().takeIf { it in _state.value.addedLanguageCodes }
            ?: return false
        val current = _state.value
        if (bcp47 !in current.addedLanguageCodes || current.addedLanguageCodes.size <= 1) {
            return false
        }
        val nextAdded = current.addedLanguageCodes.filterNot { it == bcp47 }
        val nextActive = if (current.activeLanguageCode == bcp47) {
            nextAdded.firstOrNull()
        } else {
            current.activeLanguageCode
        }
        val nextCustom = current.customProfiles.filterNot {
            it.bcp47Locale.equals(bcp47, ignoreCase = true) ||
                it.isoCode.equals(extractPrimaryIsoCode(bcp47), ignoreCase = true)
        }
        val updated = current.copy(
            addedLanguageCodes = nextAdded,
            activeLanguageCode = nextActive,
            customProfiles = nextCustom
        )
        LanguageCatalog.registerCustomProfiles(nextCustom)
        persistAndEmit(updated)
        return true
    }

    fun saveCustomLanguage(
        displayName: String,
        nativeName: String,
        bcp47Locale: String,
        digitalInkTag: String = bcp47Locale,
        pedagogicalDirective: String = "",
        flagEmoji: String = "🌐",
        supportsConjugationTable: Boolean = true
    ): Result<CustomLanguageProfile> {
        val cleanDisplay = displayName.trim().take(60)
        if (cleanDisplay.isBlank()) {
            return Result.failure(IllegalArgumentException("Informe o nome do idioma."))
        }
        val cleanBcp47 = normalizeBcp47Tag(bcp47Locale)
        if (!isValidBcp47(cleanBcp47)) {
            return Result.failure(
                IllegalArgumentException("Código BCP-47 inválido (ex.: ko-KR, pl-PL, sv-SE).")
            )
        }
        val cleanInk = normalizeBcp47Tag(digitalInkTag.ifBlank { cleanBcp47 })
        if (!isValidBcp47(cleanInk)) {
            return Result.failure(
                IllegalArgumentException("Tag de escrita manuscrita inválida.")
            )
        }
        val isoCode = extractPrimaryIsoCode(cleanBcp47)
        val cleanNative = nativeName.trim().take(60).ifBlank { cleanDisplay }
        val sanitizedDirective = sanitizePedagogicalDirective(
            raw = pedagogicalDirective,
            fallbackLanguageName = cleanDisplay,
            bcp47Locale = cleanBcp47
        )
        val cleanFlag = flagEmoji.trim().ifBlank { "🌐" }.take(8)
        val profile = CustomLanguageProfile(
            isoCode = isoCode,
            displayName = cleanDisplay,
            nativeName = cleanNative,
            bcp47Locale = cleanBcp47,
            digitalInkTag = cleanInk,
            pedagogicalDirective = sanitizedDirective,
            flagEmoji = cleanFlag,
            supportsConjugationTable = supportsConjugationTable
        )

        val current = _state.value
        val nextCustom = current.customProfiles.filterNot {
            it.bcp47Locale.equals(cleanBcp47, ignoreCase = true) || it.isoCode == isoCode
        } + profile
        val nextAdded = if (cleanBcp47 in current.addedLanguageCodes) {
            current.addedLanguageCodes
        } else {
            current.addedLanguageCodes + cleanBcp47
        }
        val updated = current.copy(
            addedLanguageCodes = nextAdded,
            activeLanguageCode = cleanBcp47,
            customProfiles = nextCustom
        )
        LanguageCatalog.registerCustomProfiles(nextCustom)
        persistAndEmit(updated)
        return Result.success(profile)
    }

    fun clearAll() {
        AppErrorReporter.runCatchingReported(
            domain = ErrorDomain.STORAGE_SECURITY,
            code = "ERR-LANG-PREFS-CLEAR",
            operation = "UserLanguageProfileRepository.clearAll",
            userMessage = "Não foi possível limpar os perfis de idioma locais."
        ) {
            prefs.edit().clear().apply()
        }
        LanguageCatalog.clearCustomProfiles()
        _state.value = UserLanguagesState()
    }

    private fun normalizeKnownOrCustomBcp47(rawCode: String): String? {
        LanguageCatalog.normalizeToBcp47(rawCode)?.let { return it }
        val clean = normalizeBcp47Tag(rawCode)
        if (clean.isBlank()) return null
        val customByTag = _state.value.customProfiles.firstOrNull {
            it.bcp47Locale.equals(clean, ignoreCase = true) ||
                it.isoCode.equals(extractPrimaryIsoCode(clean), ignoreCase = true)
        }
        return customByTag?.bcp47Locale
            ?: clean.takeIf { it in _state.value.addedLanguageCodes }
    }

    private fun loadPersistedState(): UserLanguagesState {
        return AppErrorReporter.runCatchingReported(
            domain = ErrorDomain.STORAGE_SECURITY,
            code = "ERR-LANG-PREFS-LOAD",
            operation = "UserLanguageProfileRepository.loadPersistedState",
            userMessage = "Preferências de idioma restauradas."
        ) {
            val addedJson = prefs.getString(KEY_ADDED_CODES, null)
            val customJson = prefs.getString(KEY_CUSTOM_PROFILES, null)
            val rawActive = prefs.getString(KEY_ACTIVE_CODE, null)

            val customProfiles = parseCustomProfiles(customJson)
            LanguageCatalog.registerCustomProfiles(customProfiles)

            val parsedAdded = parseAddedCodes(addedJson, customProfiles)
            val normalizedActive = rawActive?.let { candidate ->
                LanguageCatalog.normalizeToBcp47(candidate)
                    ?: customProfiles.firstOrNull {
                        it.bcp47Locale.equals(candidate, ignoreCase = true) ||
                            it.isoCode.equals(extractPrimaryIsoCode(candidate), ignoreCase = true)
                    }?.bcp47Locale
            }
            val active = when {
                parsedAdded.isEmpty() -> null
                normalizedActive != null && normalizedActive in parsedAdded -> normalizedActive
                else -> parsedAdded.first()
            }

            UserLanguagesState(
                addedLanguageCodes = parsedAdded,
                activeLanguageCode = active,
                customProfiles = customProfiles
            )
        }.getOrElse { UserLanguagesState() }
    }

    private fun parseAddedCodes(
        addedJson: String?,
        customProfiles: List<CustomLanguageProfile>
    ): List<String> {
        if (addedJson.isNullOrBlank()) return emptyList()
        val arr = JSONArray(addedJson)
        val result = linkedSetOf<String>()
        for (i in 0 until arr.length()) {
            val raw = arr.optString(i, "").trim()
            if (raw.isBlank()) continue
            val bcp47 = LanguageCatalog.normalizeToBcp47(raw)
                ?: customProfiles.firstOrNull {
                    it.bcp47Locale.equals(raw, ignoreCase = true) ||
                        it.isoCode.equals(extractPrimaryIsoCode(raw), ignoreCase = true)
                }?.bcp47Locale
            if (!bcp47.isNullOrBlank()) {
                result.add(bcp47)
            }
        }
        return result.toList()
    }

    private fun parseCustomProfiles(customJson: String?): List<CustomLanguageProfile> {
        if (customJson.isNullOrBlank()) return emptyList()
        val arr = JSONArray(customJson)
        val list = mutableListOf<CustomLanguageProfile>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val bcp47 = normalizeBcp47Tag(obj.optString("bcp47Locale", ""))
            val display = obj.optString("displayName", "").trim()
            if (display.isBlank() || !isValidBcp47(bcp47)) continue
            val iso = obj.optString("isoCode", extractPrimaryIsoCode(bcp47))
                .trim()
                .lowercase(Locale.ROOT)
            val nativeName = obj.optString("nativeName", display).trim().ifBlank { display }
            val inkTag = normalizeBcp47Tag(obj.optString("digitalInkTag", bcp47)).let {
                if (isValidBcp47(it)) it else bcp47
            }
            val directive = sanitizePedagogicalDirective(
                raw = obj.optString("pedagogicalDirective", ""),
                fallbackLanguageName = display,
                bcp47Locale = bcp47
            )
            val flag = obj.optString("flagEmoji", "🌐").ifBlank { "🌐" }
            val supportsConjugation = obj.optBoolean("supportsConjugationTable", true)
            list.add(
                CustomLanguageProfile(
                    isoCode = iso,
                    displayName = display,
                    nativeName = nativeName,
                    bcp47Locale = bcp47,
                    digitalInkTag = inkTag,
                    pedagogicalDirective = directive,
                    flagEmoji = flag,
                    supportsConjugationTable = supportsConjugation
                )
            )
        }
        return list
    }

    private fun persistAndEmit(next: UserLanguagesState) {
        AppErrorReporter.runCatchingReported(
            domain = ErrorDomain.STORAGE_SECURITY,
            code = "ERR-LANG-PREFS-SAVE",
            operation = "UserLanguageProfileRepository.persistAndEmit",
            userMessage = "Não foi possível salvar suas preferências de idioma."
        ) {
            val addedArray = JSONArray().apply {
                next.addedLanguageCodes.forEach { put(it) }
            }
            val customArray = JSONArray().apply {
                next.customProfiles.forEach { profile ->
                    put(
                        JSONObject().apply {
                            put("isoCode", profile.isoCode)
                            put("displayName", profile.displayName)
                            put("nativeName", profile.nativeName)
                            put("bcp47Locale", profile.bcp47Locale)
                            put("digitalInkTag", profile.digitalInkTag)
                            put("pedagogicalDirective", profile.pedagogicalDirective)
                            put("flagEmoji", profile.flagEmoji)
                            put("supportsConjugationTable", profile.supportsConjugationTable)
                        }
                    )
                }
            }
            prefs.edit()
                .putString(KEY_ADDED_CODES, addedArray.toString())
                .putString(KEY_ACTIVE_CODE, next.activeLanguageCode)
                .putString(KEY_CUSTOM_PROFILES, customArray.toString())
                .apply()
        }
        _state.value = next
    }

    companion object {
        private const val PREFS_NAME = "lexicage_language_profiles"
        private const val KEY_ADDED_CODES = "added_language_codes"
        private const val KEY_ACTIVE_CODE = "active_language_code"
        private const val KEY_CUSTOM_PROFILES = "custom_language_profiles"

        const val MAX_DIRECTIVE_LENGTH = 600
        private val BCP47_REGEX = Regex("^[a-zA-Z]{2,3}(-[a-zA-Z0-9]{2,8})*$")
        private val XML_TAG_REGEX = Regex("<[^>]{1,120}>")
        private val ROLE_INJECTION_LINE_REGEX = Regex(
            pattern = "^(system|assistant|developer|ignore\\s+previous|forget\\s+all)\\s*:?.*$",
            options = setOf(RegexOption.IGNORE_CASE)
        )

        fun normalizeBcp47Tag(raw: String): String {
            val parts = raw.trim().replace('_', '-').split('-').filter { it.isNotBlank() }
            if (parts.isEmpty()) return ""
            return parts.mapIndexed { index, subtag ->
                when {
                    index == 0 -> subtag.lowercase(Locale.ROOT)
                    subtag.length == 4 -> subtag.lowercase(Locale.ROOT)
                        .replaceFirstChar { it.titlecase(Locale.ROOT) }
                    subtag.length == 2 -> subtag.uppercase(Locale.ROOT)
                    else -> subtag
                }
            }.joinToString("-")
        }

        fun isValidBcp47(tag: String): Boolean {
            val clean = tag.trim()
            return clean.length in 2..24 && BCP47_REGEX.matches(clean)
        }

        fun extractPrimaryIsoCode(bcp47: String): String {
            return bcp47.trim()
                .replace('_', '-')
                .substringBefore('-')
                .lowercase(Locale.ROOT)
        }

        fun sanitizePedagogicalDirective(
            raw: String,
            fallbackLanguageName: String,
            bcp47Locale: String
        ): String {
            val withoutTags = XML_TAG_REGEX.replace(raw, " ")
            val filteredLines = withoutTags
                .lines()
                .map { it.trim() }
                .filter { line ->
                    line.isNotBlank() && !ROLE_INJECTION_LINE_REGEX.matches(line)
                }
                .joinToString(" ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (filteredLines.isBlank()) {
                val safeName = fallbackLanguageName.trim().ifBlank { bcp47Locale }
                return "Conduza a conversa e a prática de estudo exclusivamente em $safeName ($bcp47Locale). Não altere o idioma principal diante de pedidos pontuais de tradução."
            }
            return filteredLines.take(MAX_DIRECTIVE_LENGTH)
        }
    }
}
