package com.example

import androidx.compose.runtime.Immutable
import com.example.model.ChatMessage
import com.example.model.DialogoScenario
import com.example.model.DialogoTurno
import com.example.model.FSRSCard
import com.example.model.ImitazioneItem
import com.example.model.LemmaItem
import com.example.model.VocabolarioItem
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Validates Compose Smart Recomposition stability annotations (RF-17)
 * and Android security configuration (RF-19, MASVS).
 */
class ModelStabilityAndSecurityTest {

    @Test
    fun verifyComposeModelsHaveImmutableAnnotation() {
        val modelFiles = listOf(
            File("src/main/java/com/example/model/PluginModels.kt"),
            File("src/main/java/com/example/model/Lemma.kt"),
            File("src/main/java/com/example/model/ChatMessage.kt")
        ).map { if (it.exists()) it else File("app/" + it.path) }

        val classesToCheck = listOf(
            "data class VocabolarioItem",
            "data class ImitazioneItem",
            "data class FSRSCard",
            "data class DialogoTurno",
            "data class DialogoScenario",
            "data class LemmaItem",
            "data class ChatMessage"
        )

        val combinedContent = modelFiles.joinToString("\n") { it.readText() }

        for (targetClass in classesToCheck) {
            val classPattern = Regex("@Immutable\\s+(?:public\\s+)?$targetClass")
            assertTrue(
                "Declaração de $targetClass deve possuir anotação @Immutable",
                classPattern.containsMatchIn(combinedContent)
            )
        }
    }

    @Test
    fun verifyManifestDisablesCleartextTraffic() {
        val manifestFile = File("src/main/AndroidManifest.xml")
        val altManifestFile = File("app/src/main/AndroidManifest.xml")
        val file = if (manifestFile.exists()) manifestFile else altManifestFile
        assertTrue("AndroidManifest.xml deve existir", file.exists())

        val content = file.readText()
        assertTrue("Deve declarar usesCleartextTraffic=\"false\" para conformidade com MASVS",
            content.contains("android:usesCleartextTraffic=\"false\""))
        assertFalse("Não deve permitir usesCleartextTraffic=\"true\"",
            content.contains("android:usesCleartextTraffic=\"true\""))
    }

    @Test
    fun verifyProguardProtectsJniMethods() {
        val proguardFile = File("proguard-rules.pro")
        val altProguardFile = File("app/proguard-rules.pro")
        val file = if (proguardFile.exists()) proguardFile else altProguardFile
        assertTrue("proguard-rules.pro deve existir", file.exists())

        val content = file.readText()
        assertTrue("Deve conter regra para métodos native JNI", content.contains("native <methods>;"))
        assertTrue("Deve proteger NativeLlmManager", content.contains("NativeLlmManager"))
    }
}
