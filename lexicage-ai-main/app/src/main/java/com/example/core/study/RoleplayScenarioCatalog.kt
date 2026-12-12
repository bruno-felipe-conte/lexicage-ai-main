package com.example.core.study

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.example.R
import com.example.core.language.LanguageCatalog

@Immutable
data class RoleplayScenarioDef(
    val id: String,
    @param:StringRes val titleRes: Int,
    @param:StringRes val contextRes: Int
)

/**
 * Catálogo de cenários de Roleplay situacional (Parte C / C13) com strings em pt-BR
 * parametrizadas pelo nome do idioma-alvo ativo via [LanguageCatalog.nameOf].
 */
object RoleplayScenarioCatalog {
    val scenarios: List<RoleplayScenarioDef> = listOf(
        RoleplayScenarioDef("cafe", R.string.roleplay_cafe_title, R.string.roleplay_cafe_context),
        RoleplayScenarioDef("hotel", R.string.roleplay_hotel_title, R.string.roleplay_hotel_context),
        RoleplayScenarioDef("job", R.string.roleplay_job_title, R.string.roleplay_job_context),
        RoleplayScenarioDef("doctor", R.string.roleplay_doctor_title, R.string.roleplay_doctor_context),
        RoleplayScenarioDef("market", R.string.roleplay_market_title, R.string.roleplay_market_context),
        RoleplayScenarioDef("friend", R.string.roleplay_friend_title, R.string.roleplay_friend_context)
    )

    fun findOrDefault(id: String?): RoleplayScenarioDef {
        return scenarios.firstOrNull { it.id == id } ?: scenarios.first()
    }

    fun resolveTitleAndContext(
        context: Context,
        scenarioId: String?,
        targetLanguageCode: String?
    ): Pair<String, String> {
        val def = findOrDefault(scenarioId)
        val langName = LanguageCatalog.nameOf(targetLanguageCode)
        val title = context.getString(def.titleRes)
        val body = context.getString(def.contextRes, langName)
        return title to body
    }
}
