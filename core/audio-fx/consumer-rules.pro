# VANTA Live Audio FX - Consumer ProGuard Rules
# Keep all public API classes for library consumers

-keep class com.vanta.live.audiofx.** { *; }

# WebRTC classes used via JNI - keep native method names
-keep class org.webrtc.** { *; }

# Kotlin serialization
-keep class kotlinx.serialization.** { *; }