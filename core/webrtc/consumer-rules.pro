# WebRTC consumer ProGuard rules
# Keep WebRTC classes and native interfaces

-keep class org.webrtc.** { *; }
-keep interface org.webrtc.** { *; }

# Keep Kotlin serialization
-keep class kotlinx.serialization.** { *; }

# Keep our signaling classes
-keep class com.vanta.live.webrtc.** { *; }

# Keep OkHttp/WebSocket
-keep class okhttp3.** { *; }
-keep class okio.** { *; }

# Keep coroutines
-keep class kotlinx.coroutines.** { *; }