# Keep source metadata and annotations needed by Room, Compose, and crash reports
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable

# Room entities, DAOs, databases, and KSP-generated *_Impl classes
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep @androidx.room.Dao class * { *; }
-keep @androidx.room.Database class * { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class * extends androidx.room.RoomOpenHelper$Delegate { *; }
-keep class com.groupchaos.app.data.db.**_Impl { *; }
-keep class com.groupchaos.app.data.db.**_Impl$* { *; }

# Android Application, Services, Receivers, and WorkManager Workers
-keep class com.groupchaos.app.GroupChaosApp { *; }
-keep class com.groupchaos.app.notifications.WhatsAppNotificationListener { *; }
-keep class com.groupchaos.app.overlay.FloatingSidePanelService { *; }
-keep class com.groupchaos.app.widget.GroupChaosWidgetProvider { *; }
-keep class com.groupchaos.app.cleanup.CleanupWorker { *; }

# ML Kit Text Recognition (bundled offline Latin recognizer)
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**

# Kotlin Coroutines & Compose runtime safety
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}
-keep class androidx.compose.runtime.** { *; }
-dontwarn androidx.compose.ui.tooling.**
