# Room Database entities and DAOs
-keep class com.yadikhwa.app.data.room.** { *; }
-keepclassmembers class com.yadikhwa.app.data.room.** { *; }
-keep class com.yadikhwa.app.data.model.** { *; }

# WorkManager Workers (instantiated via reflection)
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# BroadcastReceivers and Services declared in AndroidManifest.xml
-keep class com.yadikhwa.app.service.ZikrForegroundService { *; }
-keep class com.yadikhwa.app.service.KeepAliveWatcherService { *; }
-keep class com.yadikhwa.app.service.ZikrQuickTileService { *; }
-keep class com.yadikhwa.app.service.ServiceRestartReceiver { *; }
-keep class com.yadikhwa.app.service.BootAndUpdateReceiver { *; }

# Preserve Kotlin coroutines & DataStore cleanly
-dontwarn kotlinx.coroutines.**
