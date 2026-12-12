package com.example.startup

import android.content.Context
import androidx.startup.Initializer
import com.example.data.analytics.ClarityAnalyticsManager
import java.lang.ref.WeakReference

/**
 * D4: inicializa telemetria opt-in Microsoft Clarity após [DiagnosticsInitializer].
 */
class ClarityInitializer : Initializer<Unit> {
    override fun create(context: Context) {
        val appContext = context.applicationContext ?: context
        if (lastInitializedContext?.get() === appContext) return
        ClarityAnalyticsManager.init(appContext)
        lastInitializedContext = WeakReference(appContext)
    }

    override fun dependencies(): List<Class<out Initializer<*>>> =
        listOf(DiagnosticsInitializer::class.java)

    companion object {
        @Volatile
        private var lastInitializedContext: WeakReference<Context>? = null
    }
}