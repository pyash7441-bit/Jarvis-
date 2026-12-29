# ProGuard / R8 rules for Jarvis (safe for release builds if isMinifyEnabled = true)

# Room entities & DAOs
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.paging.**

# kotlinx.serialization (used by Firebase AI Logic function calling)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}

# Firebase AI Logic & ML Kit
-dontwarn com.google.firebase.**
-dontwarn com.google.mlkit.**

# Prevent stripping BroadcastReceivers / Services referenced in AndroidManifest.xml
-keep class com.jarvis.assistant.core.notifications.ReminderReceiver { *; }
-keep class com.jarvis.assistant.core.notifications.JarvisNotificationListener { *; }
-keep class com.jarvis.assistant.core.calls.CallerAnnouncerReceiver { *; }
-keep class com.jarvis.assistant.core.wakeword.WakeWordService { *; }
-keep class com.jarvis.assistant.widget.JarvisWidgetProvider { *; }
