# Keep all Rust JNI entrypoints and native signatures intact under R8
-keep class com.zerodb.audio.audio.ZeroDbNative {
    native <methods>;
    *;
}

# Keep Android system-bound services, widgets, and Quick Settings tiles
-keep class com.zerodb.audio.system.** { *; }
-keep class com.zerodb.audio.widget.** { *; }
-keep class com.zerodb.audio.data.media.ZeroDbNotificationListener { *; }
