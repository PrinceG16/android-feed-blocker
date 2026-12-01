# Stillpoint status

## 1 December 2026 at 23:55 GMT

The project is owned by PrinceG16 in a verified private GitHub repository. Stillpoint supports Android 8.0 and later. The package is `com.princeg16.feedblocker`. [Private repository](https://github.com/PrinceG16/android-feed-blocker)

### Version 1.1.1 compatibility update

- **Reported routes** The user showed missed public Discover playback on Snapchat 14.33.2.0 and missed playback in Facebook’s Reels tab. The matching Snapchat APK was inspected against a certificate published by Snapchat. Its Android Valdi module exposes raw Story card IDs. The public Story screenshot supplied the newer **Add** and **View Profile** pair, and the Facebook screenshot supplied the selected Reels tab and full-size player layout.
- **Build and tests** 17 JVM tests passed. The first Android suite passed 21 of 23 cases, including the Facebook cases and the Snapchat player. The two remaining tests exposed an overlap between a heading and the top of the first card. The updated check keeps the nearest Friends or Discover heading when it slightly overlaps the card. All 23 Android 14 tests passed after the correction. [First suite](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46771919740) · [Corrected suite](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46773141138)
- **APK** The corrected version 1.1.1 (code 4) is signed with the 1.1.0 certificate. APK signature schemes v2 and v3 verified. SHA-256 `c8c2bbfeb0c762216a763c4b4d060ea02871d064682b18b027a76db5be793f10`. Published in the private repository and downloaded again. The published bytes matched exactly. [Private release](https://github.com/PrinceG16/android-feed-blocker/releases/tag/v1.1.1)
- **Update** Android 14 Package Installer applied the exact signed code 4 APK over 1.1.0 (code 3) and the changed Instagram Home setting persisted. [Signed update](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46773548824)
- **Remaining gap** The compatibility fixes passed the modelled Android routes. The fixes on an authenticated Snapchat or Facebook account remain unverified. [Route-level report](VERIFICATION.md#version-111-compatibility-update)

### Version 1.1.0

Delivered. The phone install guide and the route-by-route verification report include the remaining live-app gaps. [Install guide](README.md#install-on-your-phone) · [Verification report](VERIFICATION.md)

- **Feature** The separate **Discover stories** rule starts enabled. It covers confirmed public Discover cards and helps exit confirmed publisher playback. Friends' Stories and Spotlight have their own detection paths.
- **Build** The clean Gradle 8.13 build with Temurin 17.0.21.1 and Android SDK 36 produced the release and test APKs. All 16 unit tests passed. Both offline lint variants reported zero errors and one backup compatibility warning each. Hosted Android 14 passed all 16 instrumented tests and saved the private debug artifact. [Standard CI](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46714044534)
- **APK** The 693,863-byte version 1.1.0 (code 3) APK is signed with the 1.0.0 certificate. APK Signature Schemes v2 and v3 verified. Its SHA-256 is `208ea26acf4e506ec01feb829f61b9612d8218e96ce5813b72c96b54904a0ab4`. The APK is published in the verified private repository. An authenticated host download matched byte for byte and verified the signature. [Private release](https://github.com/PrinceG16/android-feed-blocker/releases/tag/v1.1.0)
- **Installer** Android 14 Package Installer installed 1.0.0 (code 2), then updated to the exact signed 1.1.0 APK (code 3). The changed Instagram Home preference survived. The run also verified first launch, both Android permission prompts, and Accessibility reconnection. [Passing installer run](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46717369972)
- **Android download and browser** Chrome 113.0.5672.136 on Android 14 saved the exact published APK from a host-authenticated private GitHub CDN redirect. The live TikTok link returned to the source article with Stillpoint enabled. The unrelated article, DuckDuckGo query, and lookalike stayed usable. The extra check that enabled Accessibility on an already-open TikTok page received a return callback from the control page. It could not confirm the article marker in the UI, leaving that one route unverified. [Chrome rerun](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46721106363)
- **Fresh install** The exact signed APK passed the native package installer on a pristine Android 14 emulator. It opened from Package Installer with its initial settings. The disclosure, restricted-settings approval and native Accessibility switch led to a bound service. ADB staged the APK and the Chrome download was checked separately. [Pristine install run](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46722802524)
- **Native Snapchat** The official 14.32.0.54 APK installed and reached the foreground on the hosted Android 14 Play image. The logged-out session did not reach Discover or Stories. Live Discover, friends' Stories and Spotlight remain unverified. [Snapchat access probe](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46715880488)

### Version 1.0.0 baseline

- **Install** Android 14 Package Installer installed signed 0.9.0 (code 1) and updated to signed 1.0.0 (code 2). The app launched, Accessibility connected and reconnected through Android Settings, and a changed Instagram Home switch survived the update. [Installer run](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46649279678)
- **Browser** Android 14 Chrome 113.0.5672.136 passed the four live TikTok hostname routes. Chrome and Firefox 161.0 each saved the exact private APK. Firefox's newer address field left the TikTok route usable. [Chrome run](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46711965539) · [Firefox run](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46711849348)
- **Evidence** The route-by-route report records the baseline release, fixture checks, official app and device versions, and gaps for live native apps and playback timing. [Verification report](VERIFICATION.md)

### Signing and quota

The temporary signing key is in access-restricted task-local storage outside Git. In-place updates require that same signing identity. A durable secure key store was unavailable.

The user manually redeemed the first reset. The official usage API returned HTTP 401, so the usage percentage is unknown. The second authorised offer expired at 22:15 GMT. No additional reset was used.
