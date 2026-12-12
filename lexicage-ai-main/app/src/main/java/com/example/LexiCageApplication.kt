package com.example

import android.app.Application
import android.os.StrictMode

/**
 * D4: inicializações de processo são orquestradas por `androidx.startup.InitializationProvider`
 * via `com.example.startup.DiagnosticsInitializer`, `I18nInitializer` e `ClarityInitializer`.
 * Em debug, [StrictMode] registra leituras/escritas de disco e chamadas de rede na main thread apenas no logcat.
 */
class LexiCageApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectNetwork()
                    .penaltyLog()
                    .build()
            )
        }
    }
}