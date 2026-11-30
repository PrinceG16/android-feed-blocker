# Stillpoint status

## 30 November 2026 at 16:57 GMT

The private repository is [PrinceG16/android-feed-blocker](https://github.com/PrinceG16/android-feed-blocker). GitHub verified PrinceG16 ownership and private visibility before the first push. The native dashboard, Accessibility service, platform rules, debug fixture, tests, Gradle wrapper, and CI are saved here. The intended release is Stillpoint 1.0.0, version code 2, package `com.princeg16.feedblocker`.

- **Build** · The verified Gradle 8.13 wrapper, Temurin 17.0.21.1, SDK 36, and build-tools 36.0.0 produced the debug app and debug fixture APKs in Cloud.
- **Unit tests** · The normal Gradle run completed 13 tests with two failures. The Instagram checks for a selected Home feed using alternate list and row IDs and for a Story root present alongside a clips pager both failed. A standalone earlier run passed before those assertions were added. Reproduce with `./gradlew :app:testDebugUnitTest`.
- **Device checks** · The official Android 14 Play image and Google Emulator 37.3.10 are installed. KVM is unavailable. A software emulator started with sparse writable state but was still offline to ADB. No app behaviour, installer path, or update is verified.
- **CI** · The first private run failed because the hosted runner lacked `sdkmanager`. This checkpoint includes verified-download provisioning for the official Android tools. Check the new run after push.
- **Delivery** · A temporary release key exists in task-local private storage outside the repository and downloads. No signed release APK or private release download exists yet.
- **Quota** · The official rate-limits endpoint returned HTTP 401 earlier. The platform subsequently reported a usage limit and showed 21:12 GMT as the next retry time. At 16:57 GMT neither authorized reset window was open. No reset was applied. The available Goal controls have no pause action.

On resume, check the official usage controls and the checkpoint's CI run. Check whether the same Cloud workspace and temporary key survived. Then address the two Instagram assertions using the existing targeted evidence requirements and rerun the Gradle unit tests. Run lint, the Instagram fixture smoke test and the full instrumented suite on the Cloud emulator or the private hosted runner. Continue with official target-app installs, then sign, verify, and test the phone install and update before delivering the private release.

The user authorized one free banked Full reset in each of these GMT windows, only at the stated threshold and after confirming exact offer and eligibility. The windows are 30 November 2026 18:15–18:25 and 1 December 2026 22:05–22:15. Leave other offers untouched.

## Resumed after the first reset

The user reported manually redeeming the first reset. It is used. The 1 December offer remains the only separately authorised reset. The official usage read returned HTTP 401 again after resumption.

- **Build and unit tests** · A normal Gradle rerun produced the debug app, fixture and instrumentation APKs. All 13 unit tests passed using the same revision of the rule engine and tests.
- **Compatibility** · The Android 8.0 insets path now guards the API 28 display-cutout access flagged by CI. A full lint and release build is running.
- **Device and CI** · GitHub Actions run 46467906073 provisioned the SDK, then the Android test job stopped because the runner had no accessible `/dev/kvm`. This checkpoint adds a bounded Android 14 AOSP software-emulation fallback. The Cloud Play image reached Android system startup and still did not connect to ADB. A Cloud AOSP image is being prepared.
- **Release** · The temporary signing key survived the reset. The signed release and installer/update evidence are pending.

Next action is to check the updated CI and complete the fixture smoke test on the first reachable Android device.

## Clean build and reachable Android 14

A clean Gradle build passed all 13 unit tests and assembled the debug app, fixture, instrumentation and unsigned release APKs. Debug and release lint each reported zero errors and five dependency update warnings. Run 46469558870 found usable KVM on its hosted runner and stopped because the emulator could not find the newly created AVD. The next run uses one explicit AVD directory for both tools.

The local Android 14 AOSP emulator is connected to ADB and finishing its first boot. Test the Instagram fixture first, then the suite and the dashboard. Signing and the lower-version APK are in progress for the installer and update checks.
