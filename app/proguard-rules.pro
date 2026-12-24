# Preserve line numbers and hide original source filenames for cleaner crash stack traces.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve annotations and signatures needed by kotlinx.serialization and Navigation Compose routes.
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
}

# Keep @Serializable models, companion serializer() methods, and generated $serializer classes.
-keep,allowobfuscation,allowshrinking class * {
    *** serializer(...);
}
-keepclassmembers class **$$serializer {
    static ** INSTANCE;
}
-keep,includedescriptorclasses class com.example.**$$serializer { *; }
-keepclassmembers class com.example.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.example.** { *; }

# Keep AndroidX Room database classes and entities safe from aggressive optimization.
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
