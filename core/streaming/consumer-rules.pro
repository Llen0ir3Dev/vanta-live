# ProGuard rules for VANTA Live Streaming module
# This module uses kotlinx.coroutines, kotlinx.io, and kotlinx.serialization

# Keep serialization annotations
-keep @kotlinx.serialization.Serializable class * {
    <fields>;
}

# Keep StreamingEngine interface and implementations for DI
-keep interface com.vanta.live.streaming.StreamingEngine { *; }
-keep class com.vanta.live.streaming.RtmpClient { *; }
-keep class com.vanta.live.streaming.DefaultStreamingEngineFactory { *; }

# Keep data classes used across process boundaries
-keep class com.vanta.live.streaming.StreamingConfig { *; }
-keep class com.vanta.live.streaming.StreamHealth { *; }
-keep class com.vanta.live.streaming.EncodedFrame { *; }
-keep class com.vanta.live.streaming.StreamingSession { *; }
-keep class com.vanta.live.streaming.StreamingSessionState { *; }

# Keep enums
-keepclassmembers enum com.vanta.live.streaming.* {
    **[] $VALUES;
    public *;
}

# Kotlinx.coroutines internals
-keep class kotlinx.coroutines.** { *; }
-keep class kotlinx.coroutines.flow.** { *; }
-keep class kotlinx.coroutines.channels.** { *; }

# Kotlinx.io
-keep class kotlinx.io.** { *; }

# Prevent optimization issues with inline classes
-keep class kotlin.** { *; }