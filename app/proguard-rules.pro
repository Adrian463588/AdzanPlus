# ==============================================================================
# AdzanPlus Mobile App Hardening - R8 & ProGuard Optimization Rules
# OWASP MASVS-RESILIENCE Alignment
# ==============================================================================

# ------------------------------------------------------------------------------
# 1. General Optimization & Obfuscation
# ------------------------------------------------------------------------------
-optimizationpasses 5
-allowaccessmodification
-repackageclasses ''

# Strip debug and verbose logs from release binary
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Preserve line numbers and source files for sanitized crash debugging
-renamesourcefileattribute SourceFile
-keepattributes SourceFile,LineNumberTable

# ------------------------------------------------------------------------------
# 2. Kotlin & Coroutines Rules
# ------------------------------------------------------------------------------
-keepattributes *Annotation*, InnerClasses, EnclosingMethod, Signature
-dontwarn kotlin.**
-dontwarn kotlinx.coroutines.**

# ------------------------------------------------------------------------------
# 3. Kotlinx Serialization
# ------------------------------------------------------------------------------
-dontnote kotlinx.serialization.SerializationKt
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
}
-keepclassmembers class * {
    *** Companion;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class * implements kotlinx.serialization.KSerializer {
    <fields>;
    <methods>;
}

# ------------------------------------------------------------------------------
# 4. Jetpack Compose & Material 3
# ------------------------------------------------------------------------------
-dontwarn androidx.compose.**
-keep class androidx.compose.ui.platform.** { *; }

# ------------------------------------------------------------------------------
# 5. AndroidX Glance AppWidget
# ------------------------------------------------------------------------------
-keep class androidx.glance.** { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }

# ------------------------------------------------------------------------------
# 6. Dagger Hilt & Dependency Injection
# ------------------------------------------------------------------------------
-dontwarn dagger.hilt.**
-keep class * extends androidx.hilt.work.HiltWorker { *; }
-keep class * extends dagger.hilt.android.internal.managers.** { *; }

# ------------------------------------------------------------------------------
# 7. AndroidX Room Database & DataStore
# ------------------------------------------------------------------------------
-keep class * extends androidx.room.RoomDatabase { *; }
-dontwarn androidx.room.paging.**
-dontwarn androidx.datastore.**

# ------------------------------------------------------------------------------
# 8. Media3 Audio Playback
# ------------------------------------------------------------------------------
-keep class androidx.media3.exoplayer.** { *; }
-keep class androidx.media3.common.** { *; }
-dontwarn androidx.media3.**

# ------------------------------------------------------------------------------
# 9. App Domain & Security Verifier Rules
# ------------------------------------------------------------------------------
-keep class com.adzannotif.platform.security.** { *; }
