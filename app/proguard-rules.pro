# Keep youtubedl-android reflection and bundled Python bridge classes
-keep class com.yausername.youtubedl_android.** { *; }
-keep class com.yausername.youtubedl_common.** { *; }

# Keep Jackson used internally by youtubedl-android for VideoInfo deserialization
-keep class com.fasterxml.jackson.** { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-dontwarn com.fasterxml.jackson.**

# Keep org.apache.commons used by youtubedl-android
-dontwarn org.apache.commons.**

# Keep Media3 ExoPlayer classes referenced via reflection
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
