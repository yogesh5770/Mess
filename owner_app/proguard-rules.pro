# Add project specific ProGuard rules here.

# Keep Firebase/Firestore model classes - CRITICAL
-keep class com.mess.app.owner.model.** { *; }

# Keep Firebase Firestore classes
-keep class com.google.firebase.firestore.** { *; }
-keep class com.google.android.gms.** { *; }

# Keep OneSignal
-keep class com.onesignal.** { *; }
-dontwarn com.onesignal.**

# Keep Coil (image loading)
-keep class coil.** { *; }

# Keep data classes used by Firestore (prevents field name obfuscation)
-keepclassmembers class com.mess.app.owner.model.* {
    <init>(...);
    <fields>;
}

# Keep Kotlin metadata
-keep class kotlin.Metadata { *; }

# Preserve line numbers for debugging
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
