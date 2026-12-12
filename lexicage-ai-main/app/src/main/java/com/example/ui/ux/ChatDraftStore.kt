package com.example.ui.ux

import android.content.Context
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.diagnostics.ErrorSeverity

/**
 * Persistência local automática de rascunhos da Conversa por `conversaId` (RF-93 / E43 + RF-97 / E43.1).
 * Evita perda de texto ao trocar de aba, sessão ou após fechamento inesperado, sendo limpa
 * no envio confirmado e integralmente apagada em `wipeAllDataSafely()`.
 */
class ChatDraftStore(context: Context) {

    private val prefs = AppErrorReporter.runCatchingReported(
        domain = ErrorDomain.STORAGE_SECURITY,
        code = "ERR-DRAFT-PREFS-OPEN",
        operation = "ChatDraftStore.init",
        severity = ErrorSeverity.WARN
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }.getOrNull()

    fun getDraft(conversaId: String): String {
        if (conversaId.isBlank()) return ""
        return AppErrorReporter.runCatchingReported(
            domain = ErrorDomain.STORAGE_SECURITY,
            code = "ERR-DRAFT-READ",
            operation = "ChatDraftStore.getDraft",
            severity = ErrorSeverity.WARN
        ) {
            prefs?.getString(keyFor(conversaId), "") ?: ""
        }.getOrDefault("")
    }

    fun saveDraft(conversaId: String, text: String) {
        if (conversaId.isBlank()) return
        AppErrorReporter.runCatchingReported(
            domain = ErrorDomain.STORAGE_SECURITY,
            code = "ERR-DRAFT-WRITE",
            operation = "ChatDraftStore.saveDraft",
            severity = ErrorSeverity.WARN
        ) {
            if (text.isBlank()) {
                prefs?.edit()?.remove(keyFor(conversaId))?.apply()
            } else {
                val bounded = if (text.length > MAX_DRAFT_CHARS) text.take(MAX_DRAFT_CHARS) else text
                prefs?.edit()?.putString(keyFor(conversaId), bounded)?.apply()
            }
        }
    }

    fun clearDraft(conversaId: String) {
        if (conversaId.isBlank()) return
        AppErrorReporter.runCatchingReported(
            domain = ErrorDomain.STORAGE_SECURITY,
            code = "ERR-DRAFT-CLEAR",
            operation = "ChatDraftStore.clearDraft",
            severity = ErrorSeverity.WARN
        ) {
            prefs?.edit()?.remove(keyFor(conversaId))?.apply()
        }
    }

    fun clearAll() {
        AppErrorReporter.runCatchingReported(
            domain = ErrorDomain.STORAGE_SECURITY,
            code = "ERR-DRAFT-CLEAR-ALL",
            operation = "ChatDraftStore.clearAll",
            severity = ErrorSeverity.WARN
        ) {
            prefs?.edit()?.clear()?.apply()
        }
    }

    private fun keyFor(conversaId: String): String = "draft_$conversaId"

    companion object {
        private const val PREFS_NAME = "lexicage_chat_drafts"
        const val MAX_DRAFT_CHARS = 2_000
    }
}
