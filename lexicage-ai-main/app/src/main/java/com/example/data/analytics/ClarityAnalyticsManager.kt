package com.example.data.analytics

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.compose.ui.Modifier
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.diagnostics.ErrorSeverity
import com.microsoft.clarity.Clarity
import com.microsoft.clarity.ClarityConfig
import com.microsoft.clarity.models.LogLevel
import com.microsoft.clarity.modifiers.clarityMask

/**
 * Gerenciador centralizado de telemetria e análise de usabilidade anônima via Microsoft Clarity.
 *
 * Princípios de Engenharia e Privacidade (LGPD / GDPR / Constituição de Engenharia):
 * 1. Opt-in Estrito: Desativado por padrão (false). Nenhuma telemetria é coletada sem consentimento.
 * 2. Mascaramento Incondicional: Superfícies críticas (caligrafia, mensagens do chat, chaves de API)
 *    são obrigatoriamente mascaradas via [Modifier.clarityMask()].
 * 3. Falha Silenciosa e Resiliente: Todas as interações com o SDK do Clarity são protegidas contra
 *    exceções para nunca interromper a execução do LexiCage AI ou testes unitários.
 */
object ClarityAnalyticsManager {

    private const val TAG = "ClarityAnalytics"
    private const val PREFS_NAME = "lexicage_clarity_prefs"
    private const val KEY_OPT_IN = "clarity_opt_in_enabled"
    private const val KEY_PROJECT_ID = "clarity_project_id"

    // Project ID padrão para análise de usabilidade (pode ser sobrescrito pelo usuário/admin)
    const val DEFAULT_PROJECT_ID = "lexicage_prod"

    @Volatile
    private var initialized: Boolean = false

    @Volatile
    private var testMode: Boolean = false

    private fun getPrefs(context: Context): SharedPreferences {
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    /**
     * Define o modo de teste para evitar invocações reais do SDK em testes unitários/Robolectric.
     */
    fun setTestMode(isTest: Boolean) {
        testMode = isTest
    }

    /**
     * Verifica se o usuário concedeu consentimento explícito para telemetria anônima.
     * Retorna `false` por padrão.
     */
    fun isOptInEnabled(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_OPT_IN, false)
    }

    /**
     * Obtém o ID do projeto do Microsoft Clarity atualmente configurado.
     */
    fun getProjectId(context: Context): String {
        return getPrefs(context).getString(KEY_PROJECT_ID, DEFAULT_PROJECT_ID) ?: DEFAULT_PROJECT_ID
    }

    /**
     * Define o ID do projeto do Microsoft Clarity.
     */
    fun setProjectId(context: Context, projectId: String) {
        getPrefs(context).edit().putString(KEY_PROJECT_ID, projectId.trim()).apply()
    }

    /**
     * Inicializa o SDK do Clarity caso o consentimento opt-in esteja ativo.
     * Deve ser chamado no onCreate() da Activity principal.
     */
    fun init(context: Context) {
        val appContext = context.applicationContext
        val optIn = isOptInEnabled(appContext)
        val projectId = getProjectId(appContext)

        if (!optIn) {
            Log.d(TAG, "Clarity não inicializado: opt-in do usuário está desativado (padrão).")
            return
        }

        if (projectId.isBlank()) {
            Log.w(TAG, "Clarity não inicializado: projectId está em branco.")
            return
        }

        if (testMode) {
            initialized = true
            Log.d(TAG, "Clarity inicializado em modo de teste simulado.")
            return
        }

        try {
            val config = ClarityConfig(
                projectId = projectId,
                logLevel = LogLevel.None
            )
            Clarity.initialize(appContext, config)
            initialized = true
            Log.i(TAG, "Microsoft Clarity inicializado com sucesso sob opt-in do usuário.")
        } catch (t: Throwable) {
            Log.e(TAG, "Falha segura ao inicializar Microsoft Clarity: ${t.message}", t)
            AppErrorReporter.report(
                domain = ErrorDomain.STORAGE_SECURITY,
                code = "CLARITY_INIT_FAIL",
                operation = "ClarityAnalyticsManager.initialize",
                throwable = t,
                userMessage = "Falha ao inicializar Microsoft Clarity: ${t.message ?: "erro desconhecido"}",
                severity = ErrorSeverity.WARN
            )
        }
    }

    /**
     * Alterna o consentimento opt-in do usuário e sincroniza com o runtime do Clarity.
     */
    fun setOptInEnabled(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        getPrefs(appContext).edit().putBoolean(KEY_OPT_IN, enabled).apply()

        if (testMode) {
            if (enabled) initialized = true
            return
        }

        try {
            if (enabled) {
                if (!initialized) {
                    init(appContext)
                } else {
                    Clarity.resume()
                    Log.i(TAG, "Microsoft Clarity retomado após opt-in do usuário.")
                }
            } else {
                if (initialized) {
                    Clarity.pause()
                    Log.i(TAG, "Microsoft Clarity pausado devido à revogação de consentimento.")
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Aviso ao alternar estado do Clarity: ${t.message}")
        }
    }

    /**
     * Pausa a gravação de sessão temporariamente.
     */
    fun pause() {
        if (testMode || !initialized) return
        try {
            Clarity.pause()
        } catch (t: Throwable) {
            Log.w(TAG, "Erro ao pausar Clarity: ${t.message}")
        }
    }

    /**
     * Retoma a gravação de sessão se o opt-in estiver ativo.
     */
    fun resume(context: Context) {
        if (!isOptInEnabled(context) || testMode || !initialized) return
        try {
            Clarity.resume()
        } catch (t: Throwable) {
            Log.w(TAG, "Erro ao retomar Clarity: ${t.message}")
        }
    }

    /**
     * Retorna se o Clarity já foi inicializado no ciclo de vida atual.
     */
    fun isInitialized(): Boolean = initialized
}

/**
 * Modificador utilitário para mascarar elementos sensíveis do LexiCage AI no Microsoft Clarity.
 */
fun Modifier.lexiClarityMask(): Modifier {
    return this.clarityMask()
}
