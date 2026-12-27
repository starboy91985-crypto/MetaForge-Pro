-optimizationpasses 5
-dontusemixedcaseclassnames
-dontskipnonpubliclibraryclasses
-verbose
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep Room entities & DAOs
-keep class com.starboyzind.metaforgepro.data.db.** { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <init>();
}

# Keep AppConfig
-keep class com.starboyzind.metaforgepro.config.AppConfig { *; }

# Keep Biometric / Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn org.slf4j.**
