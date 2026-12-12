package com.example

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Teste de higiene estática (E49 / Parte A):
 * Garante que literais de italiano predefinido e ramificações AppLanguage.IT / StudyLanguage
 * não retornem fora de [LanguageCatalog], migrações históricas ou allowlist temporária BUR-14.
 */
class NoHardcodedLanguageLiteralTest {

    private val bur14ParallelAllowlist = emptySet<String>()

    private val allowedPaths = setOf(
        "LanguageCatalog.kt",
        "LexiCageDatabase.kt"
    ) + bur14ParallelAllowlist

    private fun resolveAppRoot(): File {
        val direct = File("src/main/java")
        if (direct.exists()) return File(".")
        val nested = File("app/src/main/java")
        if (nested.exists()) return File("app")
        error("Não foi possível localizar app/src/main/java a partir de ${File(".").absolutePath}")
    }

    @Test
    fun mainSource_hasZeroLegacyLanguageSwitchesOrHardcodedItalianLiteralsOutsideCatalog() {
        val appRoot = resolveAppRoot()
        val javaRoot = File(appRoot, "src/main/java")

        val forbiddenPatterns = listOf(
            Regex("""\bAppLanguage\.IT\b"""),
            Regex("""\bStudyLanguage\."""),
            Regex("""\bitStrings\b"""),
            Regex("""\bLocale\.ITALIAN\b"""),
            Regex("""\bLocale\.ITALY\b"""),
            Regex("""\?:\s*[\w.]*italianIsoCode\b"""),
            Regex("""(?<![!=<>])=\s*[\w.]*italianIsoCode\b"""),
            Regex("""Como se diz este termo em italiano"""),
            Regex(""""Tutor di italiano""""),
            Regex(""""Come posso aiutarla"""),
            Regex(""""Buongiorno\b"""),
            Regex(""""Il Gattopardo""")
        )

        val violations = mutableListOf<String>()
        javaRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                if (file.name in allowedPaths) return@forEach
                val lines = file.readLines()
                lines.forEachIndexed { idx, line ->
                    val trimmed = line.trim()
                    if (trimmed.startsWith("//") || trimmed.startsWith("*")) return@forEachIndexed
                    forbiddenPatterns.forEach { pat ->
                        if (pat.containsMatchIn(line)) {
                            violations += "${file.name}:${idx + 1} matches ${pat.pattern}: $trimmed"
                        }
                    }
                }
            }

        assertTrue(
            "Literais/ramos de idioma proibidos encontrados:\n${violations.joinToString("\n")}",
            violations.isEmpty()
        )
    }

    @Test
    fun resources_haveNoValuesItDirectory_andReversePromptUsesPlaceholder() {
        val appRoot = resolveAppRoot()
        val valuesItDir = File(appRoot, "src/main/res/values-it")
        assertFalse("res/values-it não deve existir", valuesItDir.exists())

        val stringsXml = File(appRoot, "src/main/res/values/strings.xml").readText()
        assertTrue(
            "flashcard_reverse_prompt deve conter placeholder %1\$s",
            stringsXml.contains("name=\"flashcard_reverse_prompt\"") && stringsXml.contains("%1\$s")
        )
        assertFalse(
            "flashcard_reverse_prompt não pode fixar italiano",
            stringsXml.contains("este termo em italiano")
        )
    }
}
