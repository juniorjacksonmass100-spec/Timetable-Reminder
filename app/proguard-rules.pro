# R8 / ProGuard hardening rules for Timetable Reminder

# Obfuscation & repackaging to hinder reverse engineering
-repackageclasses 'o'
-allowaccessmodification

# Hide original source file names while preserving minimal crash readability
-renamesourcefileattribute SourceFile
-keepattributes Signature,InnerClasses,EnclosingMethod

# Strip debug & verbose/info/warning logs in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
}

# Room & SQLCipher
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**
-keep class net.zetetic.** { *; }
-dontwarn net.zetetic.**

# Biometric
-keep class androidx.biometric.** { *; }

# OkHttp / Okio / Conscrypt warnings
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# App data models serialized via JSONObject / Room
-keepclassmembers class com.example.data.model.** { *; }
-keepclassmembers class com.example.cloud.** { *; }

# Keep entry activities, broadcast receivers, and home screen widgets intact in release builds
-keep public class com.example.MainActivity { *; }
-keep public class com.example.ReminderAlarmActivity { *; }
-keep public class * extends android.appwidget.AppWidgetProvider { *; }
-keep public class * extends android.content.BroadcastReceiver { *; }
-keepclassmembers class com.example.widget.** { *; }
