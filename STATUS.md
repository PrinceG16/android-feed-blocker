# Stillpoint status

## 1 December 2026 at 18:59 GMT

The project is owned by PrinceG16 in a verified private GitHub repository. Stillpoint supports Android 8.0 and later. The package is `com.princeg16.feedblocker`. [Private repository](https://github.com/PrinceG16/android-feed-blocker)

### Version 1.1.0

- **Feature** The separate **Discover stories** rule starts enabled. It covers confirmed public Discover cards and helps exit confirmed publisher playback. Friends' Stories and Spotlight have their own detection paths.
- **Build** The clean Gradle 8.13 build with Temurin 17.0.21.1 and Android SDK 36 produced the release and test APKs. All 16 unit tests passed. Both offline lint variants reported zero errors and one backup compatibility warning each. Hosted Android 14 passed all 16 instrumented tests and saved the private debug artifact. [Standard CI](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46714044534)
- **APK** The 693,863-byte version 1.1.0 (code 3) APK is signed with the 1.0.0 certificate. APK Signature Schemes v2 and v3 verified. Its SHA-256 is `208ea26acf4e506ec01feb829f61b9612d8218e96ce5813b72c96b54904a0ab4`. The APK is published in the verified private repository. An authenticated host download matched byte for byte and verified the signature. [Private release](https://github.com/PrinceG16/android-feed-blocker/releases/tag/v1.1.0)
- **Installer** Android 14 Package Installer installed 1.0.0 (code 2), then updated to the exact signed 1.1.0 APK (code 3). The changed Instagram Home preference survived. The run also verified first launch, both Android permission prompts, and Accessibility reconnection. [Passing installer run](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46717369972)
- **Android download** Chrome 113.0.5672.136 on Android 14 followed a host-authenticated private GitHub CDN redirect and saved the exact published APK. The three unrelated browser routes passed. The live TikTok blocking check could not confirm the block or return to the control article, and Chrome no longer exposed the TikTok hostname by the final diagnostic. [Chrome run](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46718269234)
- **Next action** Collect the Chrome rerun that observes Android’s window manager and browser page callbacks before reading the UI. The default shell UI dump can suppress Stillpoint’s Accessibility service, so that earlier harness is insufficient to settle the live TikTok route. The Android install and exact private download already passed. [Chrome rerun](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46721106363)
- **Native Snapchat** The official 14.32.0.54 APK installed and reached the foreground on the hosted Android 14 Play image. The logged-out session did not reach Discover or Stories. Live Discover, friends' Stories and Spotlight remain unverified. [Snapchat access probe](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46715880488)

### Version 1.0.0 baseline

- **Install** Android 14 Package Installer installed signed 0.9.0 (code 1) and updated to signed 1.0.0 (code 2). The app launched, Accessibility connected and reconnected through Android Settings, and a changed Instagram Home switch survived the update. [Installer run](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46649279678)
- **Browser** Android 14 Chrome 113.0.5672.136 passed the four live TikTok hostname routes. Chrome and Firefox 161.0 each saved the exact private APK. Firefox's newer address field left the TikTok route usable. [Chrome run](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46711965539) · [Firefox run](https://github.com/PrinceG16/android-feed-blocker/actions/runs/46711849348)
- **Evidence** The route-by-route report records the baseline release, fixture checks, official app and device versions, and gaps for live native apps and playback timing. [Verification report](VERIFICATION.md)

### Signing and quota

The temporary signing key is in access-restricted task-local storage outside Git. In-place updates require that same signing identity. A durable secure key store was unavailable.

The user manually redeemed the first reset. The official usage API returned HTTP 401, so the usage percentage is unknown. The remaining authorised free banked Full reset expires 1 December 2026 at 22:15 GMT. Its redemption window is 22:05 to 22:15 GMT that day and requires the stated quota threshold and verified eligibility. No other reset was used.
