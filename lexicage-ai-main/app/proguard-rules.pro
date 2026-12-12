# ProGuard & R8 Configuration - LexiCage AI
#
# S1 (relatório 2026-12-12): o keep global `-keep class com.example.** { *; }` anulava
# a ofuscação/otimização do R8 em release. Agora só o que precisa sobreviver por reflexão,
# JNI, Room, WorkManager, AppWidget ou estabilidade Compose é preservado explicitamente.
# Activities/Application/Services/Workers referenciados no Manifest já são mantidos pelo AGP.

# --- Remoção de logs em release (sem efeitos colaterais) ---
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
}

# --- Atributos necessários a stack traces legíveis (mapping.txt gerado em app/build/outputs/mapping) ---
-keepattributes SourceFile,LineNumberTable,Signature,*Annotation*,EnclosingMethod,InnerClasses
-renamesourcefileattribute SourceFile

# --- Native methods e JNI bindings (llama.cpp / libllama_android.so) ---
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

# --- WorkManager Workers e AppWidgetProvider (isShrinkResources) ---
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends android.appwidget.AppWidgetProvider { *; }

# --- Room: database, entities, DAOs e classes de relação (@Embedded/@Relation) ---
-keep class * extends androidx.room.RoomDatabase {
    public <init>();
    *;
}
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.example.data.local.** { *; }

# --- Modelos de domínio serializados por nome/campo (org.json, enums persistidos em prefs) ---
-keep class com.example.model.** { *; }
-keepclassmembers enum com.example.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# --- Estabilidade Compose (@Immutable/@Stable) dentro do app ---
-keep @androidx.compose.runtime.Immutable class com.example.** { *; }
-keep @androidx.compose.runtime.Stable class com.example.** { *; }

# --- Microsoft Clarity SDK & Compose Rules ---
-keep class com.microsoft.clarity.** { *; }
-dontwarn com.microsoft.clarity.**
-keepclassmembers public class com.microsoft.clarity.** {
    *;
}

# --- PdfBox-Android optional JPEG2000 decoder (not bundled in APK) ---
-dontwarn com.gemalto.jp2.JP2Decoder

# --- Sherpa-ONNX OfflineTts (opcional via app/libs/sherpa-onnx*.aar; carregado por Class.forName) ---
-keep class com.k2fsa.sherpa.onnx.** { *; }
-dontwarn com.k2fsa.sherpa.onnx.**
