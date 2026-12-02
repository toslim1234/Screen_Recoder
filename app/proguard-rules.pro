# R8 release obfuscation/shrinking is enabled by the release build type.
# Keep Android framework entry points stable.
-keep public class com.recorderx.app.MainActivity { public <init>(); }
-keep public class com.recorderx.app.GalleryActivity { public <init>(); }
-keep public class com.recorderx.app.RecordingService { public <init>(); }

# JNI symbol names are resolved by the native library; never rename this bridge.
-keep class com.recorderx.app.security.NativeGuard { *; }
-keep class com.recorderx.app.security.SecurityGate { *; }

# Retain source/line mapping only in the private build output, not in the APK.
-dontusemixedcaseclassnames
-allowaccessmodification
