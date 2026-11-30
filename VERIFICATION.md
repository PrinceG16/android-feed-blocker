# Stillpoint verification report

This report tracks version 1.0.0, version code 2, application ID `com.princeg16.feedblocker`. Results are pending unless an observed outcome is recorded below.

## Release and phone install

| Check | Environment and method | Observed outcome |
| --- | --- | --- |
| Private repository | GitHub owner and visibility check before the first source push | The connected creation request returned HTTP 403. The user created the repository. GitHub confirmed owner `PrinceG16` and visibility `PRIVATE` before the infrastructure push at `6f4c556`. [Private repository](https://github.com/PrinceG16/android-feed-blocker) |
| Signed release APK | `stillpoint-1.0.0.apk` | Pending |
| Signature and SHA-256 | `apksigner verify --verbose --print-certs` and `sha256sum` of the exact delivered APK | Pending |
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
| Android debug builds | `./gradlew :app:assembleDebug :fixture:assembleDebug`, Gradle 8.13, Temurin 17.0.21.1, API 36 | Both APKs produced in Cloud. |
| Android lint | `./gradlew :app:lintDebug` | Pending |
| Unit tests | `./gradlew :app:testDebugUnitTest` | 11 passed and 2 failed. The failures covered an alternate Instagram Home selector and a Story exclusion. |
| Instrumented accessibility fixture | Install the debug fixture with ADB and run `./gradlew :app:connectedDebugAndroidTest` | Untested. The API 34 software emulator started and ADB reported it offline. |
| Private CI | GitHub Actions run and APK artifact | Initial run 46466420686 reported `sdkmanager: command not found`. The checkpoint adds official SDK provisioning for the next run. |

## Target routes

Android and app versions are recorded only for environments actually exercised. A fixture row demonstrates behavior against its own Android layouts. Unit tests demonstrate decisions for constructed inputs.

Browser selector research used the Chrome and Firefox Android toolbar sources. Community field reports provided additional leads for native app selectors. Runtime compatibility depends on the version and needs the route tests below. [Chrome toolbar source](https://chromium.googlesource.com/chromium/src/+/refs/heads/main/chrome/browser/ui/android/toolbar/java/src/org/chromium/chrome/browser/toolbar/LocationBarModel.java) · [Firefox toolbar source](https://github.com/mozilla-firefox/firefox/blob/main/mobile/android/android-components/components/browser/toolbar/src/main/java/mozilla/components/browser/toolbar/BrowserToolbar.kt) · [Instagram and YouTube selector notes](https://github.com/K3vinb5/free-social/blob/main/docs/rules/RULES.md) · [Facebook selector example](https://github.com/cyberlog101238/ReelCount/blob/main/app/src/test/java/com/reelcount/app/TrackingEngineTest.kt) · [Selected app rule examples](https://github.com/Xeven777/Scrolless/blob/main/core/domain/src/main/java/com/scrolless/app/core/model/BlockableApp.kt)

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
