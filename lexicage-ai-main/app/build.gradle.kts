import java.io.File
import java.util.Properties
import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.devtools.ksp)
}

val debugGeminiKey = run {
    val envFile = rootProject.file(".env")
    if (envFile.exists()) {
        val props = Properties()
        envFile.inputStream().use { props.load(it) }
        props.getProperty("GEMINI_API_KEY")?.trim().orEmpty()
            .takeIf { it != "MY_GEMINI_API_KEY" }
            .orEmpty()
    } else ""
}.replace("\\", "\\\\").replace("\"", "\\\"")

android {
    namespace = "com.example"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.aistudio.lexicage.cxhwfm"
        minSdk = 24
        targetSdk = 36
        versionCode = 280
        versionName = "2.8.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }

        externalNativeBuild {
            cmake {
                cppFlags += "-O3"
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    signingConfigs {
        create("debugConfig") {
            storeFile = rootProject.file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        val releaseStoreFile = project.findProperty("RELEASE_STORE_FILE") as String?
        if (releaseStoreFile != null && file(releaseStoreFile).exists()) {
            create("releaseConfig") {
                storeFile = file(releaseStoreFile)
                storePassword = project.findProperty("RELEASE_STORE_PASSWORD") as String? ?: ""
                keyAlias = project.findProperty("RELEASE_KEY_ALIAS") as String? ?: ""
                keyPassword = project.findProperty("RELEASE_KEY_PASSWORD") as String? ?: ""
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            buildConfigField("String", "GEMINI_API_KEY", "\"\"")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val releaseConfig = signingConfigs.findByName("releaseConfig")
            if (releaseConfig != null) {
                signingConfig = releaseConfig
            }
        }
        debug {
            signingConfig = signingConfigs.getByName("debugConfig")
            buildConfigField("String", "GEMINI_API_KEY", "\"$debugGeminiKey\"")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.maxHeapSize = "2048m"
                it.jvmArgs("-Xverify:none")
                it.forkEvery = 40L
                it.maxParallelForks = 1
            }
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    // implementation(files("libs/lexicage-classes.jar"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.okhttp)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.androidx.datastore.preferences)

    // Firebase dependencies unused (app uses direct Gemini REST API, Room, DataStore, and MediaPipe GenAI)
    // implementation(platform(libs.firebase.bom))
    // implementation(libs.firebase.ai)
    // implementation(libs.firebase.appcheck.recaptcha)
    // implementation(libs.firebase.appcheck.debug)

    implementation(libs.litertlm.android)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.pdfbox.android)
    implementation(libs.play.services.auth)
    implementation(libs.mlkit.digital.ink)
    implementation(libs.androidx.documentfile)
    implementation(libs.clarity.compose)
    implementation(libs.commons.compress)
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("sherpa-onnx*.aar"))))

    testImplementation(libs.junit)
    testImplementation(libs.androidx.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

fun verifyRoomImplementationsInApk(apkDir: File, requiredDescriptors: List<String>) {
    val apks = apkDir.listFiles { file -> file.isFile && file.extension.equals("apk", ignoreCase = true) }
        ?.toList()
        .orEmpty()
    if (apks.isEmpty()) {
        throw GradleException("Nenhum APK encontrado em ${apkDir.absolutePath} para validar implementações Room.")
    }
    apks.forEach { apk ->
        val missing = requiredDescriptors.toMutableSet()
        ZipFile(apk).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements() && missing.isNotEmpty()) {
                val entry = entries.nextElement()
                if (!entry.isDirectory && entry.name.endsWith(".dex", ignoreCase = true)) {
                    val dexContent = zip.getInputStream(entry).use { input ->
                        String(input.readBytes(), Charsets.ISO_8859_1)
                    }
                    missing.removeIf { descriptor -> dexContent.contains(descriptor) }
                }
            }
        }
        if (missing.isNotEmpty()) {
            throw GradleException(
                "APK ${apk.name} não contém as implementações Room obrigatórias: ${missing.joinToString()}"
            )
        }
    }
}

val requiredRoomDescriptors = listOf(
    "Lcom/example/data/local/LexiCageDatabase_Impl;",
    "Lcom/example/data/cache/LemmaCacheDatabase_Impl;"
)

val debugApkDir = layout.buildDirectory.dir("outputs/apk/debug").get().asFile
val releaseApkDir = layout.buildDirectory.dir("outputs/apk/release").get().asFile

tasks.matching { it.name == "assembleDebug" }.configureEach {
    doLast {
        verifyRoomImplementationsInApk(debugApkDir, requiredRoomDescriptors)
    }
}

tasks.matching { it.name == "assembleRelease" }.configureEach {
    doLast {
        verifyRoomImplementationsInApk(releaseApkDir, requiredRoomDescriptors)
    }
}
