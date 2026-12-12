# ProGuard & R8 Configuration - LexiCage AI

# Keep LexiCage core classes and Room entities
-keep class com.example.** { *; }

# Keep native methods and JNI bindings for llama.cpp / libllama_android.so
-keepclasseswithmembernames class * {
    native <methods>;
}

-keep class com.example.data.llm.NativeLlmManager {
    native <methods>;
    *;
}

-keep class com.example.data.llm.GgufInferenceEngine {
    native <methods>;
    *;
}

-keep interface com.example.data.llm.GgufTokenCallback { *; }
-keep class * implements com.example.data.llm.GgufTokenCallback { *; }

# Keep WorkManager Workers e AppWidgetProvider para R8 com isShrinkResources
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends android.appwidget.AppWidgetProvider { *; }

# Keep Room database schemas, entities, and DAOs
-keep class * extends androidx.room.RoomDatabase {
    public <init>();
    *;
}
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# Keep app Compose stable and immutable data models (scoped to com.example.** to avoid breaking R8 desugaring on androidx.compose.** @Stable interfaces)
-keep @androidx.compose.runtime.Immutable class com.example.** { *; }
-keep @androidx.compose.runtime.Stable class com.example.** { *; }

# Microsoft Clarity SDK & Compose Rules
-keep class com.microsoft.clarity.** { *; }
-dontwarn com.microsoft.clarity.**
-keepclassmembers public class com.microsoft.clarity.** {
    *;
}

# PdfBox-Android optional JPEG2000 decoder (not bundled in APK)
-dontwarn com.gemalto.jp2.JP2Decoder

# Sherpa-ONNX OfflineTts (Camada 2 Piper VITS - opcional via app/libs/sherpa-onnx*.aar)
-keep class com.k2fsa.sherpa.onnx.** { *; }
-dontwarn com.k2fsa.sherpa.onnx.**

