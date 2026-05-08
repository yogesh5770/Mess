# Add project specific ProGuard rules here.

# Keep Firebase/Firestore model classes - CRITICAL
# Without this, field names get obfuscated and Firestore queries fail silently
-keep class com.mess.app.user.model.** { *; }

# Keep Firebase Firestore classes
-keep class com.google.firebase.firestore.** { *; }
-keep class com.google.android.gms.** { *; }

# Keep OneSignal
-keep class com.onesignal.** { *; }
-dontwarn com.onesignal.**

# Keep OkHttp (used for network calls)
-keep class okhttp3.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**

# Keep Coil (image loading)
-keep class coil.** { *; }

# Keep data classes used by Firestore (prevents field name obfuscation)
-keepclassmembers class com.mess.app.user.model.* {
    <init>(...);
    <fields>;
}

# Keep Kotlin metadata
-keep class kotlin.Metadata { *; }

# Preserve line numbers for debugging
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile