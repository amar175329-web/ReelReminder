# Release R8 / ProGuard rules for ReelReminder (G4)
# Room, Compose, Coil, and OkHttp ship consumer rules; explicit guards below
# protect serialized enums, Room entities/DAOs, and WebView callbacks.

# Preserve source line numbers in stack traces (paired with mapping.txt).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room: entities, converters, database, and generated *_Impl classes.
-keep class com.reelreminder.app.data.AppDatabase { *; }
-keep class com.reelreminder.app.data.AppDatabase_Impl { *; }
-keep class com.reelreminder.app.data.Converters { *; }
-keep @androidx.room.Entity class com.reelreminder.app.data.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }

# Keep enum names/values serialized by Room TypeConverters, BackupCodec, and DebugPrefs.
-keepclassmembers enum com.reelreminder.app.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    public static kotlin.enums.EnumEntries getEntries();
}

# Coil (image loading) consumer rules cover core internals; suppress optional okio/slf4j warnings.
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.slf4j.**
-dontwarn javax.annotation.**

# WebView: keep custom WebViewClient/ChromeClient subclasses and any future @JavascriptInterface methods.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep public class * extends android.webkit.WebViewClient {
    public *;
}

# WorkManager: keep our CoroutineWorker constructor for reflection instantiation.
-keep class com.reelreminder.app.cloud.CloudBackupWorker { *; }
