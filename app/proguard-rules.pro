# Add project specific ProGuard rules here.
# Preserve source file and line numbers for Play Console deobfuscated stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# SQLCipher native JNI bridge & helper classes
-keep class net.sqlcipher.** { *; }
-keep class net.zetetic.** { *; }
-dontwarn net.sqlcipher.**
-dontwarn net.zetetic.**

# TensorFlow Lite runtime
-keep class org.tensorflow.lite.** { *; }
-dontwarn org.tensorflow.lite.**

# Health Connect client models & IPC
-keep class androidx.health.connect.client.** { *; }
-dontwarn androidx.health.connect.client.**

# Biometric prompt
-keep class androidx.biometric.** { *; }

# Keep Room database / entities / DAOs referenced via reflection if needed
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# Firebase AI Logic & App Check serialization / Play Integrity
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepclassmembers class com.example.domain.** { *; }
-keep class com.google.firebase.appcheck.playintegrity.** { *; }
-dontwarn com.google.android.play.core.**
