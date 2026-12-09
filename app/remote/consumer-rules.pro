# ProGuard rules for :app:remote module consumers

# Keep WebRTC classes
-keep class org.webrtc.** { *; }
-keep interface org.webrtc.** { *; }

# Keep ZXing QR code classes
-keep class com.google.zxing.** { *; }
-keep interface com.google.zxing.** { *; }

# Keep CameraX classes
-keep class androidx.camera.** { *; }
-keep interface androidx.camera.** { *; }

# Keep Compose classes
-keep class androidx.compose.** { *; }
-keep interface androidx.compose.** { *; }

# Keep Kotlinx serialization
-keep class kotlinx.serialization.** { *; }
-keep interface kotlinx.serialization.** { *; }

# Keep our model classes
-keep class com.vanta.live.model.** { *; }
-keep interface com.vanta.live.model.** { *; }

# Keep our remote classes
-keep class com.vanta.live.remote.** { *; }
-keep interface com.vanta.live.remote.** { *; }

# Keep WebRTC module classes
-keep class com.vanta.live.webrtc.** { *; }
-keep interface com.vanta.live.webrtc.** { *; }