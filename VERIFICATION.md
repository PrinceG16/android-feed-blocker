# Stillpoint verification report

Verification for Stillpoint, application ID `com.princeg16.feedblocker`.

## Version 1.1.0 upgrade

Version 1.1.0 (code 3) adds a separate Snapchat **Discover stories** rule for public Discover. The existing Spotlight rule stays independent. Friends' Stories, chats, Snaps, and camera remain intended allowed routes. The new rule is enabled by default and existing selections retain their stored keys.

Static inspection of Snapchat 14.32.0.54 found the `df_large_story` card ID, shared `opera_viewer` and dedicated publisher footer controls. A card needs a visible, structurally corresponding English **Discover** or **For You** heading. Stillpoint can cover up to 12 confirmed cards at a time. A publisher player needs the shared viewer and a corresponding actionable **Tap to view the full Story** footer. The shared viewer alone, text alone, ambiguous placement and layouts without these markers remain usable. Snapchat also documents that a friend's public Story can appear in the Friends section. [Snapchat's Friends and public Stories guidance](https://help.snapchat.com/hc/en-us/articles/7012355810324-Can-my-friends-see-my-public-My-Story-on-the-Stories-page)

| Check | Result |
| --- | --- |
| Signed release | Published `stillpoint-1.1.0.apk` (693,863 bytes, asset 818684240) in the verified private repository. The authenticated Cloud download matched byte for byte. `apksigner` verified v2 and v3 with the 1.0.0 signing certificate. APK SHA-256 `208ea26acf4e506ec01feb829f61b9612d8218e96ce5813b72c96b54904a0ab4`. The compiled APK requests no app permissions and its DEX contains no fixture package mapping. The release uses the temporary key described below. [Private release](https://github.com/PrinceG16/android-feed-blocker/releases/tag/v1.1.0) · [Direct APK download](https://github.com/PrinceG16/android-feed-blocker/releases/download/v1.1.0/stillpoint-1.1.0.apk) |
| Private download on Android | Passed. On the hosted Android 14 (API 34) Play image, logged-out Chrome 113.0.5672.136 followed a host-authenticated GitHub CDN redirect through an ADB reverse bridge and saved a fresh APK with the exact published SHA-256. Android's installer test staged its two APKs separately with ADB. [Chrome download run](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46718269234) |
| Live TikTok web regression | On the same Android 14 Play image, Chrome 113.0.5672.136 exposed the TikTok hostname with Stillpoint off. With the service on, the check observed neither the block nor a return to the control article. Its final address field no longer exposed tiktok.com, so the blocking outcome is unverified. The unrelated article, DuckDuckGo query, and lookalike hostname stayed usable. The browser blocking fixture passed in 1.1.0. [Chrome regression run](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46718269234) |
| Android installer | Passed on hosted Android 14 (API 34) AOSP. The harness verified the candidate SHA-256 and the matching signing identity, then staged both signed files via ADB. Android Files opened Package Installer, the unknown-source switch was enabled, and Package Installer installed 1.0.0 (code 2). [Installer run](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46717369972) |
| First launch | Passed. The installer’s **Open** button launched 1.0.0 with Accessibility off. The harness launched updated 1.1.0 (code 3) using an ADB launcher action. [Installer run](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46717369972) |
| Accessibility | Passed. Stillpoint's disclosure appeared. Android's **Allow restricted settings** action and Accessibility switch enabled the service. Turning the service off and on through Android Settings successfully reconnected it. [Installer run](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46717369972) |
| Update and preferences | Passed. Package Installer installed the exact signed 1.1.0 APK over code 2. Instagram Home stayed off after the update. An earlier harness attempt verified the hash and encountered a shell syntax error before opening the installer. [Passing installer run](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46717369972) |
| Build, lint and tests | Clean Cloud Gradle build, 16 passing unit tests, and zero lint errors with one backup compatibility warning per offline lint variant. The standard Android 14 hosted run passed all 16 instrumented tests and uploaded the private debug artifact, ID 15523283608. [Standard CI run](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46714044534) |
| Real Snapchat public Discover route, friends' Stories, and Spotlight regression | Live Discover, friends' Stories, and Spotlight remained unverified. The official Snapchat 14.32.0.54 APK (code 327472) installed on the hosted Android 14 Play image with x86_64 and arm64-v8a support. Snapchat reached the foreground, but the logged-out attempt did not reach a Discover or Stories screen. [Native Snapchat access probe](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46715880488) |

### Snapchat Discover fixture routes

The new cases used the debug Accessibility service against the separate `1.0-fixture` app on hosted Android 14 (API 34) AOSP. ADB installed the fixture, and the harness used the Android test shell to enable Accessibility and start fixture screens. [Passing CI run](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46714044534)

| Route | Observed fixture result |
| --- | --- |
| Open the mixed Stories screen and tap two Discover cards | Passed. Both taps were intercepted. Turning the rule off removed the masks and turning it on restored them. |
| Open a friend's Story and open Chat from the mixed Stories screen | Passed. Both destinations opened while Discover was enabled. |
| Open a publisher Story from a shared-link fixture | Passed. The confirmed publisher player returned to the source screen through Android Back. |
| Open a card with only one of the two Discover signals, then view a friend's Story with matching caption text | Passed. The cards and the friend caption stayed usable. |
| Turn Discover off, then enter the publisher player and Spotlight | Passed. The publisher player stayed open and Spotlight returned to the friend's Story. |

No live Discover card, playback, or first-frame timing was observed. Snaps and camera were outside the new Discover fixtures.

The results below apply to version 1.0.0 (code 2) unless a row says otherwise.

## Release and phone install

| Check | Environment and method | Observed outcome |
| --- | --- | --- |
| Private repository | GitHub owner and visibility check before the first source push | The connected creation request returned HTTP 403. The user created the repository. GitHub confirmed owner `PrinceG16` and visibility `PRIVATE` before the infrastructure push at `6f4c556`. [Private repository](https://github.com/PrinceG16/android-feed-blocker) |
| Signed private release | `stillpoint-1.0.0.apk`, 689,767 bytes, version 1.0.0 (code 2) | The first upload from Cloud returned HTTP 401. The repository-owned workflow attached the verified APK as asset 814635553. The release is published inside the private repository. [Private release](https://github.com/PrinceG16/android-feed-blocker/releases/tag/v1.0.0) · [Direct APK download](https://github.com/PrinceG16/android-feed-blocker/releases/download/v1.0.0/stillpoint-1.0.0.apk) · [Delivery run](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46522930610) |
| Release signature and SHA-256 | Authenticated download of the published release, exact file comparison, `apksigner` and `sha256sum` | APK signature schemes v2 and v3 verified with RSA-3072 certificate `CN=Stillpoint Release`. Certificate SHA-256 `f7037d7d796ab52407ac6481cfa50a7dd1c4e356e741d09c8f9a6755f6c8c353`. Local and published APK SHA-256 `ee653993be1f295e201281f895eb22eb4809b36e9dafb5f52c0b0ec55ca945af`. |
| Signing continuity | Release key held in a task-only, access-restricted location outside the checkout | A temporary key was created. No durable secure key store was available in this task. In-place updates require this same signing identity. If the key is lost, future builds cannot update this install in place. |
| Private download | Authenticated Cloud download and official Firefox 161.0 and Chrome 113.0.5672.136 on hosted Android 14 (API 34) | Passed. The host downloaded the published APK byte for byte. In separate runs, the logged-out browsers followed a host-authenticated private GitHub CDN redirect through an ADB reverse bridge and saved a fresh APK with the exact published SHA-256. The hosted installer staged its copies separately with ADB. [Firefox transfer](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46711849348) · [Chrome transfer](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46711965539) |
| Standard package installer | Hosted Android 14 (API 34), both signed builds, APKs staged with ADB | Passed. Android Files opened the standard Package Installer. After **Allow from this source**, it installed 0.9.0 (code 1) and updated it to the exact 1.0.0 (code 2) APK. [Hosted run 46649279678](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46649279678) |
| First launch | Hosted Android 14 (API 34), signed code 1 and updated code 2 | Passed. The test opened code 1 from the installer's **Open** button and saw Accessibility off. After update it opened code 2 through an ADB launcher intent and verified the updated dashboard. |
| Enable Accessibility | Hosted Android 14 native Settings, signed code 1 | Passed. Stillpoint showed the disclosure, and the tester used **Allow restricted settings** through App info. Android confirmed the service bound. The tester turned it off and on again and confirmed it rebound. [Hosted run 46649279678](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46649279678) |
| In-place update and preference retention | Same application ID and signing certificate, code 1 to code 2 | Passed. The tester turned off Instagram Home in code 1, applied the exact signed code 2 APK through Android Package Installer and verified that the setting stayed off. [Hosted run 46649279678](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46649279678) |
| Device and regional restrictions | Hosted Android 14 AOSP, signed code 1 | Observed and cleared the unknown-source restriction and app-specific Accessibility restriction. The hosted AOSP emulator did not exercise Google developer-verification enforcement on a certified device. |

## Build and test checks

| Check | Command or evidence source | Observed outcome |
| --- | --- | --- |
| Clean Android build | 30 November 2026, Cloud, Gradle 8.13, Temurin 17.0.21.1, Android SDK 36, Build Tools 36.0.0 | Passed in 1m 23s. Assembled the debug app, fixture, instrumentation, and unsigned release APKs. |
| Android lint | 30 November 2026, `./gradlew :app:lint` | Debug and release each reported 0 errors and 5 warnings. Four warnings were version notices for Gradle and the three AndroidX test dependencies. The other concerned the Android 12 data extraction rules attribute with a minimum API of 26. |
| Unit tests | 1 December 2026, `./gradlew :app:testDebugUnitTest`, JVM, constructed rule inputs | 14 passed. The cases cover Home, a shared Reel, Facebook viewer markers, Shorts versus a regular portrait video, Spotlight versus Stories, TikTok package identity, hostname matching and ambiguous Firefox display text. [RuleEngineTest](app/src/test/java/com/princeg16/feedblocker/RuleEngineTest.kt) |
| Cloud emulator | Android 14 (API 34), AOSP build `UE1A.230829.036.A1`, x86_64, Android Emulator 37.3.10, software acceleration | The Play image stayed offline to ADB. The AOSP image booted with user 0 unlocked following a GNSS watchdog restart. The debug, instrumentation and fixture APKs were installed with ADB. System process, Quickstep and System UI ANRs blocked the local fixture run. A later warm reboot repeatedly reported `netd` exit status 1 and did not return to a usable UI. |
| Hosted build and debug APK | GitHub Actions, private standard run 46709274327 | Passed lint, unit tests and assembly. Uploaded private `stillpoint-ci-debug` ZIP, artifact 15522400007. [Standard CI run](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46709274327) |
| Hosted instrumented tests | GitHub Actions Android 14 (API 34) emulator | The standard run 46709274327 and signed installer run 46649279678 each passed all 12 tests, comprising both dashboard tests and all 10 Accessibility fixtures. Earlier runs exposed service suppression and two fixture issues. The tests now retain Accessibility, check the resumed system launcher through Android's shell, and explicitly expose the synthetic Facebook texture class. [Passing hosted run](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46649279678) |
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
| Firefox | [Mozilla's Android installation guidance](https://support.mozilla.org/en-US/kb/install-firefox-your-phone-or-tablet) · [Mozilla archive](https://archive.mozilla.org/pub/fenix/releases/161.0/android/fenix-161.0-android-x86_64/) | Verified the official x86_64 `org.mozilla.firefox` APK, version `161.0` (code `2016197110`), and installed it with ADB on Android 14 AOSP and the hosted emulator. |
| Chrome | [Google's Android 14 Play system image archive](https://dl.google.com/android/repository/sys-img/google_apis_playstore/x86_64-34_r14.zip) | Extracted the bundled, signature-verified Chrome APK version `113.0.5672.136` and its Trichrome library from the x86_64 image (revision 14, verified SDK SHA-1 `01d32617fd1937e540faf8731d70cf50e35af854`). |

Static resource inspection of the downloaded APKs found the Firefox address field ID and Snapchat's `spotlight_container` ID. The Snapchat ID belongs to a full-size layout root in that APK. Whether these nodes are visible to Accessibility on each route requires a running app.

Firefox 161.0 exposed a `composable_toolbar` wrapper in the hosted run. Its address display can use the same accessibility description for a known URL and for search terms. An address-shaped search term could therefore resemble a live hostname. Stillpoint leaves this toolbar usable and uses the eligible legacy Firefox address field where present. [Firefox 161.0 toolbar middleware](https://github.com/mozilla-firefox/firefox/blob/FIREFOX_161_0_RELEASE/mobile/android/fenix/app/src/main/java/org/mozilla/fenix/components/toolbar/BrowserToolbarMiddleware.kt#L1038) · [Firefox 161.0 address accessibility semantics](https://github.com/mozilla-firefox/firefox/blob/FIREFOX_161_0_RELEASE/mobile/android/android-components/components/compose/browser-toolbar/src/main/java/mozilla/components/compose/browser/toolbar/ui/Origin.kt#L135)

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
| YouTube | 18.18.38 | 14 (API 34), AOSP `UE1A.230829.036.A1` | Open a public Short through an Android external-link intent | Official native APK installed with ADB, local software emulator | Attempted. [Public Short](https://www.youtube.com/shorts/XS2A6aExLaA) did not reach a native player and Firefox stayed focused. Shorts tab, feed, search, profile and notification entry remain untested. |
| YouTube | 18.18.38 | 14 (API 34), AOSP `UE1A.230829.036.A1` | Open a regular portrait Watch URL | Official native APK installed with ADB, local software emulator | Attempted. Native startup timed out at 24,306 ms. The Watch activity then reached the foreground with YouTube branding and no usable playback tree. Playback was unverified. [Public portrait video](https://www.youtube.com/watch?v=fiWUFea53KI) |
| YouTube | 18.18.38 | 14 (API 34), AOSP `UE1A.230829.036.A1` | Cold launch, return to an open player, search, subscriptions and playlists | Official native APK installed with ADB, local software emulator | Initial cold launch left Firefox focused. Later routes remained untested because no usable YouTube player appeared. |
| Snapchat | — | — | Enter Spotlight through tab or shared entry, then switch to a friend's Story | — | Untested |
| Snapchat | — | — | Cold launch, return to app, open chats or Snaps, and use camera | — | Untested |
| TikTok | — | — | Cold launch, warm return, link launch, then switch to an unrelated app | — | Untested |
| TikTok Lite | — | — | Cold launch, warm return, link launch, then switch to an unrelated app | — | Untested |
| Firefox | 161.0 | 14 (API 34) | Open a public `www.tiktok.com` link with the blocker off, then compare with the blocker on | Official Firefox, hosted emulator | Unverified. The link was activated, but the baseline exposed `composable_toolbar` without the address field Stillpoint uses. The blocking comparison could not run. [Run 46599598832](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46599598832) |
| Firefox | 161.0 | 14 (API 34) | Load an unrelated local article mentioning TikTok | Official Firefox with a synthetic web page, hosted emulator | Passed in both hosted runs. The article stayed usable while Stillpoint was connected. [Repeat run 46711849348](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46711849348) |
| Firefox | 161.0 | 14 (API 34) | Open a DuckDuckGo query for TikTok and a lookalike hostname | Official Firefox, hosted emulator | Unverified. The observed toolbar did not expose either hostname through the address field used by the check. |
| Firefox | 161.0 | 14 (API 34), AOSP `UE1A.230829.036.A1` | Open the local control article and the authenticated download entry | Official Firefox installed with ADB, local software emulator, signed Stillpoint | Unverified. The Android UI dump timed out after 25 seconds. After tapping **Wait** in the Android system ANR, the same system ANR still owned focus during the download attempt. |
| Chrome | 113.0.5672.136 | 14 (API 34), official Play x86_64 | Open a public TikTok link with blocking off and on | Official Chrome bundled in the Play image, hosted KVM emulator | Passed. The control exposed `tiktok.com` with Stillpoint disabled. With Stillpoint enabled, the same link automatically returned to the control article. Media playback and timing were unmeasured. [Hosted Chrome run](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46711965539) |
| Chrome | 113.0.5672.136 | 14 (API 34), official Play x86_64 | Load an unrelated article mentioning TikTok | Official Chrome, synthetic control web page | Passed. The article stayed usable with Stillpoint enabled. |
| Chrome | 113.0.5672.136 | 14 (API 34), official Play x86_64 | Submit a TikTok query to DuckDuckGo | Official Chrome, public search address | Passed. Chrome retained `duckduckgo.com`. Search result contents were unmeasured. |
| Chrome | 113.0.5672.136 | 14 (API 34), official Play x86_64 | Visit a non-TikTok lookalike hostname | Official Chrome, synthetic control web page | Passed. The lookalike hostname stayed open and loaded the test page. |

The first hosted Play image run stopped with 7,357.68 MB available for a 7,372.80 MB userdata partition. The next stopped with `adb: device unauthorized` at the 360-second boot limit. The dedicated-key run 46708972717 booted, passed all 12 instrumented tests, and opened preinstalled YouTube 18.18.38 without an account. The public Shorts control produced no native player evidence and the regular portrait Watch intent did not foreground YouTube. The shortened system package identity check made the later Chrome run possible. Instagram and Facebook remained untested because an official APK could not be obtained through the available Play paths. The Snapchat APK contains ARM libraries, while the local AOSP image reported x86-only ABI. The baseline did not run Snapchat. The version 1.1.0 native launch attempt is recorded above. The first-party TikTok and TikTok Lite download routes redirected to Play without an APK, so native app rules were exercised on fixtures only. [Initial disk failure](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46650276165) · [ADB authorization failure](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46651665014) · [YouTube runtime checks](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46708972717)

### Instrumented fixture routes

The fixtures below ran with the real debug Accessibility service against the separate `com.princeg16.feedblocker.fixture` app, version `1.0-fixture` (code 1), on the hosted Android 14 (API 34) emulator. The layouts and reply flow are synthetic. The harness used ADB to install the fixture and Android's test shell to set Accessibility permissions. [Run 46524253473](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46524253473) · [Fixture test code](app/src/androidTest/java/com/princeg16/feedblocker/service/AccessibilityFixtureTest.kt)

| Fixture route | Observed result |
| --- | --- |
| Instagram cold Home, messages, shared Reel, return to conversation | Passed. The Home block left navigation reachable. The test sent a synthetic reply, opened a synthetic Reel, returned by Android Back and sent another reply in the same conversation. |
| Instagram alternate Home and allowed destinations | Passed. Stories, search, posting and profile destinations remained reachable in the fixture. |
| Facebook feed, Reel, return to feed, ambiguous screen | Passed. The Reel returned to the fixture feed. An ambiguous screen remained open. |
| Facebook alternate player with fullscreen video | Passed. Composer controls alone stayed open. Their combination with the fixture's fullscreen video signal returned to the feed through Android Back. |
| YouTube regular portrait layout, Short and alternate Short | Passed. The portrait fixture stayed open. Both Shorts routes returned to the previous fixture screen. |
| Snapchat friend's Story, Spotlight and alternate Spotlight | Passed. The Story fixture stayed open. Both Spotlight routes returned to the Story. |
| TikTok app and Lite package mappings | Passed. Both mappings resumed the Android launcher and allowed switching to Settings and an unrelated fixture screen. |
| Browser confirmed TikTok hostname and allowed controls | Passed. The TikTok address triggered Back. Unrelated, search, lookalike and in-progress entry states remained usable. |

## Service and edge cases

| Check | Environment and evidence | Observed outcome |
| --- | --- | --- |
| Master switch disables blocking and clears a block | Android 14 hosted fixture and debug app | Passed against Instagram Home fixture. |
| Individual rule switch disables only that rule | Android 14 hosted dashboard and Instagram Home fixture | Passed. The dashboard test checked persisted controls and an unchanged neighbouring rule. The fixture test cleared and restored an active block with its individual rule. |
| Permission off and on again | Android 14 hosted fixture and signed code 1 in native Android Settings | Passed in both paths. The fixtures set permission through the test shell. The signed test stopped and re-enabled the service through Settings. |
| Allowed screens and cross-app switching | Android 14 hosted fixture | Passed. The allowed Instagram and browser routes stayed usable. Both whole-app mappings allowed switching to Android Settings and the unrelated fixture screen. |
| Missing signals and alternate layouts | Android 14 hosted fixture | Ambiguous Facebook and normal portrait YouTube layouts remained accessible. Confirmed alternate Instagram, YouTube and Snapchat fixtures passed as recorded above. |
| Repeated events and Back do not create a navigation loop | Android 14 hosted fixture | Passed. A stuck Shorts fixture received exactly one automatic Back during repeated events. |
| Playback before interception, including brief frames or audio | Official target app with real media | Untested. The fixtures exercise navigation and contain no playable clips. |
