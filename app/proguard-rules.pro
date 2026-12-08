# VYBORA R8 / ProGuard Configuration

# Keep Unity Ads SDK classes and callbacks
-keep class com.unity3d.ads.** { *; }
-keep class com.unity3d.services.** { *; }
-keep class com.unity3d.scar.** { *; }
-keepattributes SourceFile,LineNumberTable
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep Room database entities and generated implementations
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Keep CameraX & Media3 classes
-keep class androidx.camera.** { *; }
-keep class androidx.media3.** { *; }

# Keep Firebase AI Logic & App Check
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.appcheck.** { *; }
