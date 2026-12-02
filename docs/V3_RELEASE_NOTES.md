# RECORDER X 3.0.0 — implementation notes

- Updated app version to 3.0.0 (versionCode 12).
- Lowered minimum supported Android API to 23 after checking API-guarded storage and foreground-service paths.
- Added optional microphone audio capture to MP4 using AAC; microphone permission is requested only when the feature is enabled.
- Added microphone foreground-service type declaration for supported Android versions.
- Changed elapsed-time and countdown calculations to `SystemClock.elapsedRealtime()` so wall-clock changes do not distort timers.
- Moved gallery thumbnail extraction off the main/UI thread.
- Changed GitHub Actions to APK-only: debug APK always, signed release APK only when owner-provided signing secrets are configured.
- Removed AAB build and artifact paths.

Not included: internal/system playback audio capture, live FPS/GPU telemetry, video editor/transcoding, or floating overlay. These require additional dedicated implementation and device/API testing; no placeholder controls are presented as working features.
