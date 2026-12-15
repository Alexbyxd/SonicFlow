# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Keep line numbers for crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ============ Glide ============
-keep public class * implements com.bumptech.glide.module.GlideModule
-keep class * extends com.bumptech.glide.module.AppGlideModule {
    <init>(...);
}
-keep public enum com.bumptech.glide.load.ImageHeaderParser$** {
    **[] $VALUES;
    public *;
}
-keep class com.google.android.material.** { *; }
-dontwarn com.google.android.material.**

# ============ MediaStore / ContentProvider ============
-keep class android.provider.MediaStore { *; }
-keep class android.provider.MediaStore$Audio { *; }
-keep class android.provider.MediaStore$Audio$Media { *; }

# ============ Custom Views ============
-keep class com.alexbyxd.sonicflow.ui.custom.** { *; }

# ============ Palette ============
-keep class androidx.palette.graphics.** { *; }

# ============ Navigation ============
-keep class androidx.navigation.** { *; }

# ============ Lifecycle ============
-keep class * extends androidx.lifecycle.ViewModel { *; }
-keep class * extends androidx.lifecycle.LiveData { *; }

# ============ Lyrics & JSON Models ============
# Keep lyrics data classes (Gson needs field names to match JSON)
-keep class com.alexbyxd.sonicflow.data.lyrics.** { *; }
-keepattributes *Annotation*
-keepattributes Signature

# ============ Retrofit & OkHttp ============
-keep class retrofit2.** { *; }
-keep class okhttp3.** { *; }
-dontwarn retrofit2.**
-dontwarn okhttp3.**

# ============ Gson ============
-keep class com.google.gson.** { *; }
-keepclassmembers class * {
  @com.google.gson.annotations.SerializedName <fields>;
}

# ============ Jaudiotagger ============
-keep class org.jaudiotagger.** { *; }
-dontwarn org.jaudiotagger.**

# ============ App Models ============
-keep class com.alexbyxd.sonicflow.model.** { *; }

# ============ FFmpegKit ============
-keep class com.arthenica.ffmpegkit.** { *; }
-dontwarn com.arthenica.ffmpegkit.**

# ============ Rhino (org.mozilla.javascript) ============
-dontwarn java.beans.**
-dontwarn org.mozilla.javascript.**
-dontwarn javax.script.**

# ============ ML Kit (translate + language-id) ============
# ML Kit instantiates its ComponentRegistrar classes reflectively from
# MlKitInitProvider. The consumer rules the ML Kit AARs ship don't cover them,
# so without these keeps R8 strips the no-arg constructor and every ML Kit call
# fails instantly at runtime (release builds only), silently falling back to
# MyMemory and never downloading the on-device models.
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.internal.mlkit_**