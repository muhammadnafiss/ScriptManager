# Keep kotlinx.serialization generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.sfile.downloader.data.**$$serializer { *; }
-keepclassmembers class com.sfile.downloader.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.sfile.downloader.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
