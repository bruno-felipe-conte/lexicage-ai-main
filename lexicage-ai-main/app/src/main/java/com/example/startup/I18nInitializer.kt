package com.example.startup

import android.content.Context
import androidx.startup.Initializer
import com.example.data.I18n
import java.lang.ref.WeakReference

/**
 * D4: inicializa o catálogo de recursos pt-BR (`I18n`) sem dependências de outros initializers.
 */
class I18nInitializer : Initializer<Unit> {
    override fun create(context: Context) {
        val appContext = context.applicationContext ?: context
        if (lastInitializedContext?.get() === appContext) return
        I18n.init(appContext)
        lastInitializedContext = WeakReference(appContext)
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = emptyList()

    companion object {
        @Volatile
        private var lastInitializedContext: WeakReference<Context>? = null
    }
}