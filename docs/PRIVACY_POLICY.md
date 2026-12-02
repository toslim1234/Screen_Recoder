# Recorder X Privacy Policy

**Effective date:** 2 December 2026

Recorder X is designed to record the screen when the device owner explicitly starts a recording and approves Android's system screen-capture prompt.

## Information collected

The current source project does not include an account system, advertising SDK, analytics SDK, crash-reporting SDK, or network permission. It does not send screen recordings or usage data to the developer. Screen video and, when enabled, microphone audio are saved locally on the device in the `Movies/RecorderX` media collection.

## Screen capture

A recording starts only after the user taps the in-app Start control and accepts Android's MediaProjection consent dialog. Android displays an ongoing foreground-service notification during capture. The user can stop the session from the app or the notification. The app does not attempt to capture secretly or bypass Android's capture indicators.

## Audio

Microphone audio is optional. If enabled, Android requests microphone permission and the app records microphone audio into the MP4 as AAC. If disabled, recordings contain video only. Internal/system playback audio is not recorded in this version.

## Storage and deletion

On Android 10 and newer, videos are created in the app's `Movies/RecorderX` MediaStore collection. On Android 9, the app writes to `Movies/RecorderX` using the legacy external-storage permission. Users can play or delete recordings from the in-app library or use Android's media/file tools.

## Sharing

Recorder X does not upload or share recordings automatically. If a user chooses to open or share a video using another app, that app's privacy practices apply.

## Children's privacy

The app does not knowingly collect personal information. No account or online service is provided by the current source.

## Changes and contact

Before publishing, the developer must replace this section with a monitored support contact and host this policy at a stable public HTTPS URL. Update the policy if the app's permissions, SDKs, or data practices change.
