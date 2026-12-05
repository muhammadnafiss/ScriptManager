# Keep kotlinx.serialization generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.mlskin.manager.data.**$$serializer { *; }
-keepclassmembers class com.mlskin.manager.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.mlskin.manager.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
