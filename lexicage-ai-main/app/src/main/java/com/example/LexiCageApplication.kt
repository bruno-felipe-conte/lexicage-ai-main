package com.example

import android.app.Application
import com.example.data.I18n
import com.example.data.analytics.ClarityAnalyticsManager
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.AppMetricsTracker

/**
 * A2/D4 (relatório 2026-12-12): inicializações de processo saem de `MainActivity.onCreate`
 * (onde atrasavam o 1º frame após a splash) para o `Application`, que roda uma vez por processo
 * e também cobre o widget e os Workers sem Activity.
 */
class LexiCageApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        I18n.init(this)
        AppErrorReporter.init(context = this, installUncaughtHandler = true)
        AppMetricsTracker.init(this)
        ClarityAnalyticsManager.init(this)
    }
}
