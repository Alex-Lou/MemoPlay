# kotlinx.serialization: keep the generated serializers of our @Serializable classes.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class app.lumo.** {
    *** Companion;
}
-keepclasseswithmembers class app.lumo.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# libVLC: its native code calls back into these classes by name.
-keep class org.videolan.libvlc.** { *; }
