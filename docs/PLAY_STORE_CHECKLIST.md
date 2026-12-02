# Google Play release checklist

This checklist is a release preparation guide, not a guarantee of acceptance.

## App identity and build

- [ ] Choose a final unique application ID. `com.recorderx.app` is a sample ID and must be checked for ownership/availability before publication.
- [ ] Set the final app name, version code and version name.
- [ ] Create and securely back up a Play App Signing upload key. Never commit the keystore or passwords.
- [ ] Configure CI signing secrets and verify the signed release APK. This project currently builds APKs only.
- [ ] Build with current stable Android Gradle Plugin, SDK and Build Tools.
- [ ] Run unit tests and test the signed release build, not only debug.

## Privacy and permissions

- [ ] Host the privacy policy at a stable public HTTPS URL and add the URL in Play Console.
- [ ] Complete the Data safety form truthfully based on the final shipped binary and all included SDKs.
- [ ] Explain MediaProjection use clearly in the store listing and in-app disclosure.
- [ ] Verify the Android screen-capture consent prompt appears for every new capture session.
- [ ] Verify the foreground service notification is visible and the user can stop recording.
- [ ] Do not add microphone, internal-audio, overlay, accessibility, or broad-storage permissions unless the shipped feature genuinely needs them.

## Quality assurance

- [ ] Test Android 6, Android 9, Android 10, Android 13, Android 14, Android 15 and Android 16 where available.
- [ ] Test multiple screen sizes, rotation, display cutouts, navigation modes and dark/light system settings.
- [ ] Test start, countdown, pause, resume, stop, auto-stop, process interruption and recovery.
- [ ] Test 480p/720p/1080p and 24/30/60 FPS on actual supported hardware. Do not advertise unsupported modes.
- [ ] Test low storage, denied permissions, notification permission denied, encoder initialization failure and playback with third-party players.
- [ ] Check that incomplete MediaStore rows are not left visible after failed recordings.
- [ ] Run Play Console pre-launch report and resolve crashes/ANRs.

## Store listing assets

- [ ] Final app icon (512 × 512 PNG).
- [ ] Feature graphic (1024 × 500 PNG/JPEG).
- [ ] Phone screenshots showing real, tested app screens.
- [ ] Short description, full description and support contact.
- [ ] Content rating questionnaire and app access declarations, if applicable.

## Current target API policy

As of 2 December 2026, Google's published policy says new apps and app updates submitted from 31 August 2026 must target Android 16 (API 36) or higher. Re-check the official policy before submission because deadlines and exceptions can change.
