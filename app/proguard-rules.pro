# Keep kotlinx.serialization serializers for enums and data classes used via reflection-free codegen.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

# kotlinx.serialization
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class ir.timeir.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Adhan library (pure Java, no reflection) — nothing required, but keep enum values safe.
-keepclassmembers enum * { public static **[] values(); public static ** valueOf(java.lang.String); }
