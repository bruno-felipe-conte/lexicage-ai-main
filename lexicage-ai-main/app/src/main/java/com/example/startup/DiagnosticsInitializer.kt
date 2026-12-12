package com.example.startup

import android.content.Context
import androidx.startup.Initializer
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.AppMetricsTracker
import java.lang.ref.WeakReference

/**
 * D4: inicializa observabilidade local e métricas via App Startup antes de componentes dependentes.
 * Idempotente por [Context.getApplicationContext] para suportar múltiplas instâncias de teste Robolectric.
 */
class DiagnosticsInitializer : Initializer<Unit> {
    override fun create(context: Context) {
        val appContext = context.applicationContext ?: context
        if (lastInitializedContext?.get() === appContext) return
        AppErrorReporter.init(context = appContext, installUncaughtHandler = true)
        AppMetricsTracker.init(appContext)
        lastInitializedContext = WeakReference(appContext)
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = emptyList()

    companion object {
        @Volatile
        private var lastInitializedContext: WeakReference<Context>? = null
    }
}