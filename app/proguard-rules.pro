# Keep VideoLAN LibVLC native JNI bindings and callbacks intact
-keep class org.videolan.libvlc.** { *; }
-dontwarn org.videolan.libvlc.**

# Keep kotlinx.serialization generated serializers and model classes
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.croma.tv.model.**$$serializer { *; }
-keepclassmembers class com.croma.tv.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.croma.tv.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.croma.tv.model.** { *; }

# Keep AndroidX MediaSession & DataStore
-keep class android.support.v4.media.** { *; }
-dontwarn android.support.v4.media.**
