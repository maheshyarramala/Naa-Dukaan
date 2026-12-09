# Naa Kirana Production R8 / ProGuard Configuration

# Preserve Kotlin metadata & kotlinx.serialization models (Navigation Routes + Backup DTOs)
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-keep class com.example.ui.navigation.** { *; }
-keep class com.example.data.repository.**Dto** { *; }
-keepclassmembers class com.example.data.repository.**Dto** {
    *** Companion;
}
-keepclasseswithmembers class * {
    public static kotlinx.serialization.KSerializer serializer(...);
}

# Room Database & Entities
-keep class com.example.data.local.NaaKiranaDatabase { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# Keep Android framework BiometricPrompt callback classes
-keepclassmembers class * extends android.hardware.biometrics.BiometricPrompt$AuthenticationCallback {
    public *;
}

# ML Kit Barcode Scanning
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**

# Strip verbose and debug Android logs in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Preserve crash line numbers for production diagnostics while keeping class names compact
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
