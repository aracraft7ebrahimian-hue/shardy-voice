# Preserve JNI native bridge class for TinyASR
-keep class com.offlineai.app.engine.asr.TinyAsrNative {
    *;
}

# Preserve FloatingVoiceService and overlay views
-keep class com.shardy.voice.floating.** {
    *;
}
