# ProGuard rules for :app:remote module

# Keep public API
-keep public class com.vanta.live.remote.** { public *; }
-keep public interface com.vanta.live.remote.** { public *; }

# Keep BuildConfig
-keep class com.vanta.live.remote.BuildConfig { *; }

# Keep R class
-keep class com.vanta.live.remote.R { *; }
-keep class com.vanta.live.remote.R$* { *; }

# Keep Compose generated classes
-keep class androidx.compose.** { *; }

# Keep serialization
-keep class kotlinx.serialization.** { *; }

# Keep WebRTC
-keep class org.webrtc.** { *; }

# Keep ZXing
-keep class com.google.zxing.** { *; }

# Keep CameraX
-keep class androidx.camera.** { *; }