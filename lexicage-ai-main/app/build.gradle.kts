import java.io.File
import java.util.Properties
import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.devtools.ksp)
    alias(libs.plugins.androidx.baselineprofile)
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

// P16(b): backend OpenCL (Adreno) opt-in, sem product flavors: ./gradlew assembleDebug -Plexicage.opencl=true
// Requer cabeçalhos OpenCL + libOpenCL.so (ICD loader) instalados no sysroot do NDK e Python3 no PATH
// (ver app/src/main/cpp/llama.cpp/docs/backend/OPENCL.md). O build padrão permanece somente CPU.
val lexicageOpenCl: Boolean = project.findProperty("lexicage.opencl")?.toString()?.trim()?.toBoolean() == true

android {
    namespace = "com.example"
    compileSdk = 36
    // D2: fixa o NDK (r28 alinha as .so a 16 KB por padrão, exigência da Play Store para targetSdk 35+).
    ndkVersion = "28.2.13676358"

    defaultConfig {
        applicationId = "com.aistudio.lexicage.cxhwfm"
        minSdk = 24
        targetSdk = 36
        versionCode = 280
        versionName = "2.8.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // abiFilters definidos por buildType (#18): release só arm64-v8a; debug também x86_64 (emulador).

        buildConfigField("boolean", "LEXICAGE_OPENCL", lexicageOpenCl.toString())

        externalNativeBuild {
            cmake {
                // -O3 é aplicado pelo CMakeLists.txt (builds não-Release) ou por CMAKE_BUILD_TYPE=Release.
                // libc++ compartilhada: várias .so C++ (libllama, libggml*, variantes de CPU) no mesmo processo.
                arguments += listOf(
                    "-DANDROID_STL=c++_shared",
                    "-DGGML_OPENCL=${if (lexicageOpenCl) "ON" else "OFF"}"
                )
                if (lexicageOpenCl) {
                    arguments += "-DGGML_OPENCL_USE_ADRENO_KERNELS=ON"
                }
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
            ndk {
                abiFilters += "arm64-v8a"
            }
            externalNativeBuild {
                cmake {
                    arguments += "-DCMAKE_BUILD_TYPE=Release"
                }
            }
        }
        debug {
            signingConfig = signingConfigs.getByName("debugConfig")
            buildConfigField("String", "GEMINI_API_KEY", "\"$debugGeminiKey\"")
            ndk {
                abiFilters += listOf("arm64-v8a", "x86_64")
            }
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
        jniLibs {
            // P1: as variantes libggml-cpu-*.so são descobertas por listagem de diretório e dlopen
            // por caminho (ggml_backend_load_all_from_path(nativeLibraryDir)); exige libs extraídas.
            useLegacyPackaging = true
            if (lexicageOpenCl) {
                // libOpenCL.so vem do fornecedor (/vendor/lib64); nunca empacotar o ICD loader do sysroot.
                excludes += "**/libOpenCL.so"
            }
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

baselineProfile {
    automaticGenerationDuringBuild = false
    saveInSrc = true
}

dependencies {
    // implementation(files("libs/lexicage-classes.jar"))

    implementation(libs.androidx.core.ktx)
    // A2: splash com logo vetorial animada (API 21+ via compat; nativa em 31+).
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.startup.runtime)
    implementation(libs.androidx.profileinstaller)
    baselineProfile(project(":baselineprofile"))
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
