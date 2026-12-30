# UniPilot ProGuard / R8 Rules
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.unipilot.app.data.importer.**$$serializer { *; }
-keepclassmembers class com.unipilot.app.data.importer.** {
    *** Companion;
}
-keepclasseswithmembers class com.unipilot.app.data.importer.** {
    kotlinx.serialization.KSerializer serializer(...);
}
