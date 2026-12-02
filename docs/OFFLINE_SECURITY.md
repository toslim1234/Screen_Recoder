# RECORDER X — Offline security hardening

This project uses layered, offline hardening. It raises the effort required to modify or repackage the app, but **does not make an Android app impossible to reverse engineer or bypass**. A device owner or sufficiently capable attacker can instrument a process at runtime.

## Layers included

1. **Release obfuscation:** R8 shrinking, optimization, and obfuscation are enabled for release builds. JNI bridge names are explicitly kept so native calls remain valid.
2. **Native guard:** a small C++17 NDK library is built for `arm64-v8a` and `armeabi-v7a`. Its JNI signer comparison uses a constant-time comparison and a native build marker. Native code is also reverse-engineerable; it is defense in depth, not a secret vault.
3. **Release signer pinning:** the installed-app signing certificate SHA-256 fingerprint is supplied at build time and embedded as a BuildConfig value. For Google Play installs this must be the Play App Signing certificate, not the upload-key certificate. At startup the app checks the installed APK signer against that pin and asks the native layer to compare it. A repackaged APK signed with a different certificate is rejected.
4. **Debug/release separation:** debug builds use a distinct application ID suffix and skip release signer pinning. Release builds reject debuggable packages and fail the signer check if no signer pin was embedded.
5. **Encrypted local settings:** recording preferences are stored with AES-256-GCM. The encryption key is generated in Android Keystore and is non-exportable through normal app APIs. Existing plaintext settings are migrated once and then cleared.
6. **Platform protections:** backup is disabled, the app does not permit cleartext traffic, and the capture service/provider are not exported.
7. **Release signing:** GitHub Actions creates a debug APK for testing. It creates a signed release APK only when the owner-provided keystore secrets and installed-app signer fingerprint are configured. This workflow does not build AAB files.

## GitHub Actions secrets

Configure these repository Actions secrets before requesting a release APK:

- `RECORDERX_KEYSTORE_BASE64` — base64-encoded upload keystore file
- `RECORDERX_KEYSTORE_PASSWORD` — keystore password
- `RECORDERX_KEY_ALIAS` — upload key alias
- `RECORDERX_KEY_PASSWORD` — upload key password
- `RECORDERX_APP_SIGNER_SHA256` — SHA-256 fingerprint of the **Play App Signing certificate** shown in Play Console → App integrity. This is the certificate on APKs installed from Google Play; it is usually different from the upload-key certificate.

For direct sideload distribution before Play App Signing is enabled, this fingerprint must instead match the certificate that signs the installed APK. Keep the keystore and passwords private. Never commit them to Git. Back up the original keystore securely: future updates must use the same Play App Signing upload key or a formally rotated key. If you intentionally rotate the signing certificate, update/rebuild the signer pin and handle the Play signing-key rotation correctly.

For a local release build, set `RECORDERX_KEYSTORE_PATH`, `RECORDERX_KEYSTORE_PASSWORD`, `RECORDERX_KEY_ALIAS`, `RECORDERX_KEY_PASSWORD`, and `RECORDERX_APP_SIGNER_SHA256` in the build environment. The expected installed-app signer fingerprint is embedded at build time. For Google Play distribution, do not substitute the upload-key fingerprint for the Play App Signing fingerprint.

## What this does not promise

- No Android APK is 100% uncrackable, unpatchable, or fully opaque.
- R8 and native compilation make static analysis harder; they do not eliminate it.
- Runtime instrumentation, rooted/custom devices, memory inspection, and patching the checks themselves remain possible for a determined attacker.
- AES-GCM protects data at rest. Data must be decrypted while the app uses it, and a compromised runtime may observe it.
- There is no remote revocation, server-side validation, Play Integrity verdict, or online license check in this offline edition.

The app must still be tested on real devices and the signed release APK must be verified before Play Store submission.
