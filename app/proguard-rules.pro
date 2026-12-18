# Preserve Glance ActionCallback zero-argument constructors under R8
-keep class * implements androidx.glance.appwidget.action.ActionCallback {
    public <init>();
}

# Preserve kotlinx.serialization classes
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class dev.sagor.chrono.**$$serializer { *; }
-keepclassmembers class dev.sagor.chrono.** {
    *** Companion;
}
-keepclasseswithmembers class dev.sagor.chrono.** {
    kotlinx.serialization.KSerializer serializer(...);
}
