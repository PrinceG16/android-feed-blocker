# Stillpoint verification report

This report tracks version 1.0.0, version code 2, application ID `com.princeg16.feedblocker`. Results are pending unless an observed outcome is recorded below.

## Release and phone install

| Check | Environment and method | Observed outcome |
| --- | --- | --- |
| Private repository | GitHub owner and visibility check before the first source push | The connected creation request returned HTTP 403. The user created the repository. GitHub confirmed owner `PrinceG16` and visibility `PRIVATE` before the infrastructure push at `6f4c556`. [Private repository](https://github.com/PrinceG16/android-feed-blocker) |
| Signed release candidate | `stillpoint-1.0.0.apk`, 689,767 bytes, version 1.0.0 (code 2) | The first upload from Cloud returned HTTP 401. The repository-owned workflow verified and attached the candidate to private draft 463696177 as asset 814635553. [Delivery run 46522930610](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46522930610) |
| Candidate signature and SHA-256 | `apksigner verify --verbose --print-certs`, `sha256sum`, and private release asset metadata | APK signature schemes v2 and v3 verified with RSA-3072 certificate `CN=Stillpoint Release`. Certificate SHA-256 `f7037d7d796ab52407ac6481cfa50a7dd1c4e356e741d09c8f9a6755f6c8c353`. Local and uploaded APK SHA-256 `ee653993be1f295e201281f895eb22eb4809b36e9dafb5f52c0b0ec55ca945af`. |
| Signing continuity | Release key held in a task-only, access-restricted location outside the checkout | A temporary key was created. No durable secure key store was available in this task. In-place updates require this same signing identity. If the key is lost, future builds cannot update this install in place. |
| Private download | Open the private delivery link from cloud Android and download the exact release APK | Pending |
| Standard package installer | Open the APK in Android's on-device installer and accept installation | Pending |
| First launch | Open Stillpoint and inspect onboarding and dashboard | Pending |
| Enable Accessibility | Enable the service in Android Settings and confirm the dashboard detects the connection | Pending |
| In-place update | Install a lower version code with the same signing key, change one rule, install build 2 over it, then verify persistence | Pending |
| Device and regional restrictions | Record any installer, Play Protect, developer verification, or restricted-settings prompts actually shown | Pending |

## Build and test checks

| Check | Command or evidence source | Observed outcome |
| --- | --- | --- |
| Clean Android build | 30 November 2026, Cloud, Gradle 8.13, Temurin 17.0.21.1, Android SDK 36, Build Tools 36.0.0 | Passed in 1m 23s. Assembled the debug app, fixture, instrumentation, and unsigned release APKs. |
| Android lint | 30 November 2026, `./gradlew :app:lint` | Debug and release each reported 0 errors and 5 warnings. Four warnings were version notices for Gradle and the three AndroidX test dependencies. The other concerned the Android 12 data extraction rules attribute with a minimum API of 26. |
| Unit tests | 30 November 2026, `./gradlew :app:testDebugUnitTest`, JVM, constructed rule inputs | 13 passed, including the two Instagram cases that failed at the earlier checkpoint. The cases cover Home, a shared Reel, Facebook viewer markers, Shorts versus a regular portrait video, Spotlight versus Stories, TikTok package identity, and hostname matching. [RuleEngineTest](app/src/test/java/com/princeg16/feedblocker/RuleEngineTest.kt) |
| Cloud emulator | Android 14 (API 34), AOSP build `UE1A.230829.036.A1`, x86_64, Android Emulator 37.3.10, software acceleration | The Play image stayed offline to ADB. The AOSP image booted with user 0 unlocked following a GNSS watchdog restart. The debug, instrumentation and fixture APKs were installed with ADB. System process, Quickstep and System UI ANRs blocked the local fixture run at this checkpoint. |
| Hosted build and debug APK | GitHub Actions, private run 46471054442 | Build job passed lint, unit tests and assembly and uploaded `stillpoint-ci-debug` (artifact 15401848715). [Run 46471054442](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46471054442) |
| Hosted instrumented tests | GitHub Actions Android 14 (API 34) emulator, run 46471054442 | Ran 12 tests. Both dashboard tests passed, covering onboarding disclosure and persisted switches. All 10 accessibility fixture tests failed while the test harness suppressed normal services. The harness now enables the AndroidX UI Automator and instrumentation keep-services flags. Run 46522816420 booted Android and started the corrected test suite. [Hosted results](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46471054442) · [Corrected harness rerun](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46522816420) |
| Free device lab fallback | Firebase Test Lab Spark plan | A Firebase project with authorised Google credentials was unavailable. No builds or tests were submitted to Firebase. [Test Lab setup](https://firebase.google.com/docs/test-lab/android/command-line) |

## Target routes

Runtime rows give the Android and app versions exercised. A fixture row demonstrates behaviour against its own Android layouts. Unit tests demonstrate the decisions made for constructed inputs.

Browser selector research used the Chrome and Firefox Android toolbar sources. Community field reports provided additional leads for native app selectors. Runtime compatibility depends on the version and needs the route tests below. [Chrome toolbar source](https://chromium.googlesource.com/chromium/src/+/refs/heads/main/chrome/browser/ui/android/toolbar/java/src/org/chromium/chrome/browser/toolbar/LocationBarModel.java) · [Firefox toolbar source](https://github.com/mozilla-firefox/firefox/blob/main/mobile/android/android-components/components/browser/toolbar/src/main/java/mozilla/components/browser/toolbar/BrowserToolbar.kt) · [Instagram and YouTube selector notes](https://github.com/K3vinb5/free-social/blob/main/docs/rules/RULES.md) · [Facebook selector example](https://github.com/cyberlog101238/ReelCount/blob/main/app/src/test/java/com/reelcount/app/TrackingEngineTest.kt) · [Selected app rule examples](https://github.com/Xeven777/Scrolless/blob/main/core/domain/src/main/java/com/scrolless/app/core/model/BlockableApp.kt)

### Official app acquisition

| App | Official source | What was available in Cloud |
| --- | --- | --- |
| Instagram | [Meta Google Play listing](https://play.google.com/store/apps/details?id=com.instagram.android) | Play listing located. Samsung Galaxy Store detail lookup returned HTTP 404. |
| Facebook | [Meta Google Play listing](https://play.google.com/store/apps/details?id=com.facebook.katana) · [Samsung install guidance](https://www.samsung.com/uk/support/mobile-devices/how-do-i-install-the-facebook-app-on-my-samsung-galaxy-device/) | Play listing located. Samsung's instructions point to Play and the Galaxy Store detail lookup returned HTTP 404. |
| YouTube | [YouTube download guidance](https://support.google.com/youtube/answer/3227660) · [Google Play listing](https://play.google.com/store/apps/details?id=com.google.android.youtube) | Google's instructions point to Play for Android phones. Extracted the bundled, signature-verified YouTube APK version `18.18.38` from the official Android 14 Google Play system image. |
| Snapchat | [Snapchat's Android device support](https://help.snapchat.com/hc/en-us/articles/7012377684756-What-devices-does-Snapchat-support) · [Direct APK route](https://www.snapchat.com/additionaldownloads/) | Downloaded the official `com.snapchat.android` APK, version `14.32.0.54` (code `327472`). Its native libraries are ARM64 and ARMv7. |
| TikTok and TikTok Lite | [TikTok download hub](https://www.tiktok.com/download) · [TikTok Play listing](https://play.google.com/store/apps/details?id=com.zhiliaoapp.musically) · [TikTok Lite Play listing](https://play.google.com/store/apps/details?id=com.tiktok.lite.go) | The desktop hub showed a QR code. The regular QR and Android Lite download routes returned AppsFlyer intents with `market://details` fallbacks for the two Play packages. The tested routes yielded no downloadable APK. |
| Firefox | [Mozilla's Android installation guidance](https://support.mozilla.org/en-US/kb/install-firefox-your-phone-or-tablet) · [Mozilla archive](https://archive.mozilla.org/pub/fenix/releases/161.0/android/fenix-161.0-android-x86_64/) | Downloaded the official x86_64 `org.mozilla.firefox` APK, version `161.0` (code `2016197110`). |
| Chrome | [Google's Android 14 Play system image archive](https://dl.google.com/android/repository/sys-img/google_apis_playstore/x86_64-34_r14.zip) | Extracted the bundled, signature-verified Chrome APK version `113.0.5672.136` and its Trichrome library from the x86_64 image (revision 14, verified SDK SHA-1 `01d32617fd1937e540faf8731d70cf50e35af854`). |

Static resource inspection of the downloaded APKs found the Firefox address field ID and Snapchat's `spotlight_container` ID. The Snapchat ID belongs to a full-size layout root in that APK. Whether these nodes are visible to Accessibility on each route requires a running app.

### Blocking behaviour

| App or browser | Version | Android | Route | Evidence | Outcome |
| --- | --- | --- | --- | --- | --- |
| Instagram | — | — | Cold launch or return to Home, then reach DMs from the block | — | Untested |
| Instagram | — | — | Open a test DM, send a reply, tap a shared Reel, then return to the same usable conversation | — | Untested |
| Instagram | — | — | Enter Reel through tab, search, profile, notification, or external link | — | Untested |
| Instagram | — | — | Search, profile, Story, and posting | — | Untested |
| Facebook | — | — | Open a Reel from the feed, then return and scroll the feed | — | Untested |
| Facebook | — | — | Open Reel from a dedicated tab, profile, search, notification, or shared link | — | Untested |
| Facebook | — | — | Cold launch, return to feed, search, and profiles | — | Untested |
| YouTube | — | — | Open a Short from Home, the Shorts tab, search, channel, notification, or shared link | — | Untested |
| YouTube | — | — | Play a regular portrait video and use search, subscriptions, and playlists | — | Untested |
| YouTube | — | — | Cold launch and return to an open Short or regular video | — | Untested |
| Snapchat | — | — | Enter Spotlight through tab or shared entry, then switch to a friend's Story | — | Untested |
| Snapchat | — | — | Cold launch, return to app, open chats or Snaps, and use camera | — | Untested |
| TikTok | — | — | Cold launch, warm return, link launch, then switch to an unrelated app | — | Untested |
| TikTok Lite | — | — | Cold launch, warm return, link launch, then switch to an unrelated app | — | Untested |
| Browser | — | — | TikTok URL, an unrelated page mentioning TikTok, a search query, and a lookalike hostname | — | Untested |

## Service and edge cases

| Check | Environment and evidence | Observed outcome |
| --- | --- | --- |
| Master switch disables blocking and clears any block UI | — | Untested |
| Individual rule switch disables only that rule | — | Untested |
| Permission off and on again through Android Settings | — | Untested |
| Foreground changes and unrelated screens stay usable | — | Untested |
| Missing signals and alternate layouts stay usable | — | Untested |
| Repeated events and Back do not create a navigation loop | — | Untested |
| Playback before interception, including brief frames or audio | — | Untested |
