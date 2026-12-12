package com.example.data

import android.content.Context
import android.content.res.Resources
import androidx.annotation.StringRes
import com.example.R

/**
 * Idioma nativo fixo da interface do LexiCage AI: exclusivamente Português Brasileiro (A5).
 */
enum class AppLanguage {
    PT
}

/**
 * Resolvedor centralizado de strings da interface a partir de `res/values/strings.xml` (pt-BR).
 * Nenhum literal de texto de UI permanece duplicado em Kotlin (A5).
 */
object I18n {

    @Volatile
    private var appResources: Resources? = null

    fun init(context: Context) {
        appResources = context.applicationContext.resources
    }

    private fun resolveResources(): Resources? {
        appResources?.let { return it }
        val appContext = runCatching {
            Class.forName("android.app.ActivityThread")
                .getMethod("currentApplication")
                .invoke(null) as? Context
        }.getOrNull() ?: runCatching {
            Class.forName("org.robolectric.RuntimeEnvironment")
                .getMethod("getApplication")
                .invoke(null) as? Context
        }.getOrNull()
        return appContext?.resources?.also { appResources = it }
    }

    fun t(key: String, @Suppress("UNUSED_PARAMETER") lang: AppLanguage = AppLanguage.PT): String {
        val resId = keyToResId[key] ?: return key
        val res = resolveResources() ?: return key
        return runCatching { res.getString(resId) }.getOrDefault(key)
    }

    fun format(key: String, vararg args: Any): String {
        val resId = keyToResId[key] ?: return key
        val res = resolveResources() ?: return key
        return runCatching { res.getString(resId, *args) }.getOrDefault(key)
    }

    @StringRes
    fun resIdOrNull(key: String): Int? = keyToResId[key]

    private val keyToResId: Map<String, Int> = mapOf(
        "import_doc" to R.string.import_doc,
        "empty_lexico_title" to R.string.empty_lexico_title,
        "empty_lexico_desc" to R.string.empty_lexico_desc,
        "load_sample_doc" to R.string.load_sample_doc,
        "writing_placeholder" to R.string.writing_placeholder,
        "load_sample_writing" to R.string.load_sample_writing,
        "real_coverage" to R.string.real_coverage,
        "today" to R.string.today,
        "tab_lexico" to R.string.tab_lexico,
        "tab_conversa" to R.string.tab_conversa,
        "tab_plugins" to R.string.tab_plugins,
        "tab_ajustes" to R.string.tab_ajustes,
        "review_banner" to R.string.review_banner,
        "i_remembered" to R.string.i_remembered,
        "i_forgot" to R.string.i_forgot,
        "filter_daily" to R.string.filter_daily,
        "filter_essential" to R.string.filter_essential,
        "filter_niche" to R.string.filter_niche,
        "filter_all" to R.string.filter_all,
        "filter_mastered" to R.string.filter_mastered,
        "search_hint" to R.string.search_hint,
        "already_mastered" to R.string.already_mastered,
        "restore" to R.string.restore,
        "in_text" to R.string.in_text,
        "forms" to R.string.forms,
        "essential" to R.string.essential,
        "niche" to R.string.niche,
        "effort_saved" to R.string.effort_saved,
        "speed" to R.string.speed,
        "ask_hint" to R.string.ask_hint,
        "auditory_focus" to R.string.auditory_focus,
        "auditory_focus_active" to R.string.auditory_focus_active,
        "tap_to_speak" to R.string.tap_to_speak,
        "listening" to R.string.listening,
        "hands_free" to R.string.hands_free,
        "bonus_word_tooltip" to R.string.bonus_word_tooltip,
        "type_message" to R.string.type_message,
        "ai_hint_title" to R.string.ai_hint_title,
        "style_engine" to R.string.style_engine,
        "apply_json" to R.string.apply_json,
        "local_server" to R.string.local_server,
        "test_connection" to R.string.test_connection,
        "llm_provider" to R.string.llm_provider,
        "provider_local" to R.string.provider_local,
        "provider_native" to R.string.provider_native,
        "retention_mgmt" to R.string.retention_mgmt,
        "consolidated_words" to R.string.consolidated_words,
        "mastered_words" to R.string.mastered_words,
        "export_anki" to R.string.export_anki,
        "export_json" to R.string.export_json,
        "reset_db" to R.string.reset_db,
        "copied_to_clipboard" to R.string.copied_to_clipboard,
        "new_slot" to R.string.new_slot,
        "review_slot" to R.string.review_slot,
        "consolidated" to R.string.consolidated,
        "mastered" to R.string.mastered,
        "clean_json_success" to R.string.clean_json_success,
        "json_syntax_error" to R.string.json_syntax_error,
        "server_connected" to R.string.server_connected,
        "server_offline" to R.string.server_offline,
        "original_sentence" to R.string.original_sentence,
        "shadowing_play" to R.string.shadowing_play,
        "tab_escrita" to R.string.tab_escrita,
        "writing_lab_title" to R.string.writing_lab_title,
        "writing_lab_subtitle" to R.string.writing_lab_subtitle,
        "mode_canvas" to R.string.mode_canvas,
        "mode_keyboard" to R.string.mode_keyboard,
        "canvas_tools" to R.string.canvas_tools,
        "stroke_width" to R.string.stroke_width,
        "eraser" to R.string.eraser,
        "pen" to R.string.pen,
        "undo" to R.string.undo,
        "redo" to R.string.redo,
        "clear_canvas" to R.string.clear_canvas,
        "ruled_lines" to R.string.ruled_lines,
        "convert_to_text" to R.string.convert_to_text,
        "analyze_text" to R.string.analyze_text,
        "ocr_progress" to R.string.ocr_progress,
        "analysis_progress" to R.string.analysis_progress,
        "text_placeholder" to R.string.text_placeholder,
        "original_vs_corrected" to R.string.original_vs_corrected,
        "original_text_label" to R.string.original_text_label,
        "corrected_text_label" to R.string.corrected_text_label,
        "grammar_corrections" to R.string.grammar_corrections,
        "style_advice" to R.string.style_advice,
        "score_label" to R.string.score_label,
        "no_errors_found" to R.string.no_errors_found,
        "sync_success" to R.string.sync_success,
        "canvas_empty_warning" to R.string.canvas_empty_warning,
        "text_empty_warning" to R.string.text_empty_warning,
        "writing_analysis_title" to R.string.writing_analysis_title,
        "study_lang_label" to R.string.study_lang_label,
        "schedule_3plus2_title" to R.string.schedule_3plus2_title,
        "settings_tab_ai" to R.string.settings_tab_ai,
        "settings_tab_appearance" to R.string.settings_tab_appearance,
        "settings_tab_connections" to R.string.settings_tab_connections,
        "settings_tab_data" to R.string.settings_tab_data,
        "plugin_tab_installed" to R.string.plugin_tab_installed,
        "plugin_tab_catalog" to R.string.plugin_tab_catalog,
        "tutor_title" to R.string.tutor_title,
        "tab_translate" to R.string.tab_translate,
        "tab_tip" to R.string.tab_tip,
        "tab_glossary" to R.string.tab_glossary,
        "no_translation_turn" to R.string.no_translation_turn,
        "no_grammar_tip_turn" to R.string.no_grammar_tip_turn,
        "all_words_active_vocab" to R.string.all_words_active_vocab,
        "suggested_natural_form" to R.string.suggested_natural_form,
        "not_now" to R.string.not_now,
        "listen_pronunciation" to R.string.listen_pronunciation,
        "close" to R.string.close,
        "retry_turn" to R.string.retry_turn,
        "configure_ai" to R.string.configure_ai,
        "hidden_text_a11y" to R.string.hidden_text_a11y,
        "hidden_text_mask" to R.string.hidden_text_mask,
        "srs_again" to R.string.srs_again,
        "srs_hard" to R.string.srs_hard,
        "srs_good" to R.string.srs_good,
        "srs_easy" to R.string.srs_easy,
        "save_to_srs" to R.string.save_to_srs,
        "saved_in_srs" to R.string.saved_in_srs,
        "bonus_word_pos_hint" to R.string.bonus_word_pos_hint,
        "practice_in_chat" to R.string.practice_in_chat,
        "tier_1_fog" to R.string.tier_1_fog,
        "tier_2_fixing" to R.string.tier_2_fixing,
        "tier_3_familiar" to R.string.tier_3_familiar,
        "tier_4_mastered" to R.string.tier_4_mastered,
        "variations_label" to R.string.variations_label,
        "translation_pending" to R.string.translation_pending,
        "expand_card" to R.string.expand_card,
        "collapse_card" to R.string.collapse_card,
        "review_easy" to R.string.review_easy,
        "meaning_prefix" to R.string.meaning_prefix,
        "recorded_context_label" to R.string.recorded_context_label,
        "word_count_plural" to R.string.word_count_plural,
        "word_count_singular" to R.string.word_count_singular,
        "word_count_you" to R.string.word_count_you,
        "word_count_assistant" to R.string.word_count_assistant,
        "word_count_total" to R.string.word_count_total,
        "add_content" to R.string.add_content,
        "upload_document" to R.string.upload_document,
        "paste_text" to R.string.paste_text,
        "sessions" to R.string.sessions,
        "new_free_chat" to R.string.new_free_chat,
        "free_chat_label" to R.string.free_chat_label,
        "analyze_turn" to R.string.analyze_turn,
        "retry_analysis" to R.string.retry_analysis,
        "legacy_doc_banner" to R.string.legacy_doc_banner,
        "connect_and_test" to R.string.connect_and_test,
        "ui_language" to R.string.ui_language,
        "drawer_new_chat" to R.string.drawer_new_chat,
        "drawer_new_chat_default_title" to R.string.drawer_new_chat_default_title,
        "drawer_conversations" to R.string.drawer_conversations,
        "drawer_pinned" to R.string.drawer_pinned,
        "drawer_recent" to R.string.drawer_recent,
        "drawer_search_placeholder" to R.string.drawer_search_placeholder,
        "drawer_search_empty" to R.string.drawer_search_empty,
        "drawer_filter_title" to R.string.drawer_filter_title,
        "drawer_filter_pinned" to R.string.drawer_filter_pinned,
        "drawer_filter_with_doc" to R.string.drawer_filter_with_doc,
        "drawer_filter_clear" to R.string.drawer_filter_clear,
        "drawer_rename" to R.string.drawer_rename,
        "drawer_rename_title" to R.string.drawer_rename_title,
        "drawer_rename_placeholder" to R.string.drawer_rename_placeholder,
        "drawer_save" to R.string.drawer_save,
        "drawer_pin" to R.string.drawer_pin,
        "drawer_unpin" to R.string.drawer_unpin,
        "drawer_delete" to R.string.drawer_delete,
        "drawer_delete_confirm_title" to R.string.drawer_delete_confirm_title,
        "drawer_delete_confirm_desc" to R.string.drawer_delete_confirm_desc,
        "drawer_open_menu" to R.string.drawer_open_menu,
        "drawer_collapse" to R.string.drawer_collapse,
        "drawer_search_action" to R.string.drawer_search_action,
        "drawer_clear_search" to R.string.drawer_clear_search,
        "drawer_more_actions" to R.string.drawer_more_actions,
        "drawer_plugins_section" to R.string.drawer_plugins_section,
        "drawer_plugins_see_all" to R.string.drawer_plugins_see_all,
        "drawer_plugins_explore" to R.string.drawer_plugins_explore,
        "chat_empty_editorial_greeting" to R.string.chat_empty_editorial_greeting,
        "chat_attach_content" to R.string.chat_attach_content,
        "provider_selector_title" to R.string.provider_selector_title,
        "provider_gemini_models" to R.string.provider_gemini_models,
        "provider_configure_more" to R.string.provider_configure_more,
        "nav_style_title" to R.string.nav_style_title,
        "nav_style_desc" to R.string.nav_style_desc,
        "nav_style_drawer" to R.string.nav_style_drawer,
        "nav_style_dock" to R.string.nav_style_dock
    )
}
