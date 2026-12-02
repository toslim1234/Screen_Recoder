# RECORDER X 3.0.0

A local-first Android screen recorder. This project builds **APK files only** with GitHub Actions; it does not build Android App Bundles (AAB).

## Features
- H.264 MP4 screen recording through Android MediaProjection.
- Manual 480p / 720p / 1080p resolution, 24 / 30 / 60 FPS, and 1.5 / 3 / 6 Mbps video bitrate choices.
- Optional microphone capture encoded as AAC (requires runtime microphone permission).
- Video-only mode when microphone capture is disabled.
- Start countdown, automatic stop timer, pause/resume where supported, and stop/save notification action.
- Local video library with play, share, delete, file size/date and asynchronously loaded thumbnails.
- Encrypted local preferences using Android Keystore AES-GCM.
- No account, analytics, ad SDK, or network permission.

## Audio limitations
Microphone capture is implemented. Internal/system playback audio is **not implemented in this release**. Android 10+ provides AudioPlaybackCapture APIs, but reliable synchronized audio/video muxing requires a separate AudioRecord/MediaCodec/MediaMuxer pipeline and some source apps opt out. The app does not claim to record internal audio.

## Android compatibility
- Minimum supported version: Android 6.0 (API 23).
- Target/compile SDK: Android 16 / API 36.
- MediaStore is used on Android 10+; Android 6–9 use the legacy Movies/RecorderX folder and request storage permission where required.
- Pause/resume depends on platform MediaRecorder support and device encoder implementation.
- Screen capture always requires the system MediaProjection consent dialog. Android restrictions and vendor firmware may affect background behavior or available encoder sizes/frame rates.

## Build APKs
GitHub Actions runs unit tests and `assembleDebug`. It can also run `assembleRelease` when all release signing secrets are configured:
- `RECORDERX_KEYSTORE_BASE64`
- `RECORDERX_KEYSTORE_PASSWORD`
- `RECORDERX_KEY_ALIAS`
- `RECORDERX_KEY_PASSWORD`
- `RECORDERX_APP_SIGNER_SHA256`

Only APK artifacts are uploaded. No `bundleRelease` task is used.

The debug APK is for testing and is signed with the Android debug key. A signed release APK requires a keystore and signer fingerprint controlled by the app owner. The sample application ID `com.recorderx.app` must be checked for uniqueness before public distribution.

## Device testing checklist
1. Install debug APK and grant screen capture permission.
2. Test video-only recording, then microphone recording after granting permission.
3. Verify pause/resume, stop/save, notification controls, and gallery playback.
4. Test 480p/30 FPS first on low-memory devices; higher settings depend on hardware encoder support.
5. Check storage handling, app interruption, rotation, and battery/thermal behavior on each target device.
