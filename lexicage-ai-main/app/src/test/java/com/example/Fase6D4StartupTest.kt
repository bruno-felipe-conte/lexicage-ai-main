package com.example

import android.app.Application
import android.content.Context
import androidx.startup.AppInitializer
import androidx.test.core.app.ApplicationProvider
import com.example.data.I18n
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import com.example.data.diagnostics.ErrorSeverity
import com.example.startup.ClarityInitializer
import com.example.startup.DiagnosticsInitializer
import com.example.startup.I18nInitializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = LexiCageApplication::class)
class Fase6D4StartupTest {

    @Test
    fun startup_initializersRegisteredAndEagerlyInitialized() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // Robolectric não sobe ContentProviders do manifesto automaticamente sem setupContentProvider.
        org.robolectric.Robolectric.setupContentProvider(androidx.startup.InitializationProvider::class.java)
        val initializer = AppInitializer.getInstance(context)

        assertTrue(initializer.isEagerlyInitialized(DiagnosticsInitializer::class.java))
        assertTrue(initializer.isEagerlyInitialized(I18nInitializer::class.java))
        assertTrue(initializer.isEagerlyInitialized(ClarityInitializer::class.java))
    }

    @Test
    fun startup_dependenciesAndIdempotencyAreConsistent() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val diag = DiagnosticsInitializer()
        val i18n = I18nInitializer()
        val clarity = ClarityInitializer()

        assertTrue(diag.dependencies().isEmpty())
        assertTrue(i18n.dependencies().isEmpty())
        assertEquals(listOf(DiagnosticsInitializer::class.java), clarity.dependencies())

        // Chamadas repetidas na mesma instancia Application nao lancam excecao
        diag.create(context)
        i18n.create(context)
        clarity.create(context)
    }

    @Test
    fun startup_appErrorReporterAndI18nWorkAfterInitialization() {
        AppErrorReporter.report(
            domain = ErrorDomain.LLM_CLOUD,
            code = "D4-SMOKE-STARTUP",
            operation = "Fase6D4StartupTest.smoke",
            severity = ErrorSeverity.WARN,
            userMessage = "Teste D4"
        )
        assertTrue(AppErrorReporter.events.value.any { it.code == "D4-SMOKE-STARTUP" })

        val resolved = I18n.tOr("plugin_workspace_back", "Voltar aos plugins")
        assertFalse(resolved.isBlank())
    }
}