# Stillpoint

Stillpoint is a native Kotlin Android app that blocks distracting surfaces inside other apps. You choose the rules and enable Stillpoint's Accessibility service in Android Settings. The dashboard shows when the service is connected and lets you pause blocking immediately.

## Install on your phone

**Version 1.1.2 · build 5 · Android 8.0 or later**

The private release contains one signed APK. [Download Stillpoint 1.1.2](https://github.com/PrinceG16/android-feed-blocker/releases/download/v1.1.2/stillpoint-1.1.2.apk) · [Private release](https://github.com/PrinceG16/android-feed-blocker/releases/tag/v1.1.2)

1. On your phone, sign in to the GitHub account that has access and download `stillpoint-1.1.2.apk`. If you separately download a test build as a ZIP from GitHub Actions, extract it in Files and open the APK inside. The Actions debug build uses a different signing key.
2. When the installer asks, open **Settings** and turn on **Allow from this source** for the browser or file manager that opened the APK. Return to the package installer and tap **Install**, then **Open**. Android's setting is also available under **Apps → Special app access → Install unknown apps**. [Google's installation help](https://support.google.com/pixelphone/answer/7391672)
3. Tap **Set up Accessibility** in Stillpoint and read the access explanation, then tap **Open Android settings**. Find **Stillpoint** under installed or downloaded services, turn it on, and confirm the Android prompt.
4. If the Accessibility switch is unavailable and Android reports a restricted setting, go to **Settings → Apps → Stillpoint → App info**. Open the three-dot menu, tap **Allow restricted settings** if offered, and confirm the device prompt. Return to Accessibility Settings and enable Stillpoint. The precise menu names vary by phone. [Google's restricted settings help](https://support.google.com/android/answer/12623953)
5. Return to Stillpoint. Check that the service is connected and enable **Block distractions** if it is paused. Review the individual rules to choose what to block.

If Stillpoint is already installed, open the new APK and tap **Update**. Keep the current installation in place so Android can preserve your preferences. Future in-place updates require the original signing key. Version 1.1.2 uses the same signing certificate as 1.1.1. Its APK SHA-256 is `eeabbbb5b0cb4fb6a646f6b9c9d5f7500a0dcafd536219b81664146cbe94386e`. [Verification report](VERIFICATION.md#version-112-local-build)

### Android developer verification

Google's guidance checked on 30 November 2026 says the 30 September 2026 enforcement phase covers participating stores on certified Android devices in Brazil, Indonesia, Singapore, and Thailand. Google explicitly excludes direct sideloads from that initial phase. Google announced a phased global expansion beginning in January 2027, eventually covering all installation sources on certified Android devices. [Android developer verification](https://developer.android.com/developer-verification) · [Distribution FAQ](https://developer.android.com/developer-verification/guides/faq) · [19 November rollout update](https://developer.android.com/blog/posts/android-developer-verification-2027)

Where Android enforces developer verification and the APK is unregistered, Google's optional advanced flow for unverified apps includes a one-time 24-hour security delay and device confirmation. Follow that device flow only if Android presents a developer verification block and you choose to allow unverified apps. The app-specific **Allow restricted settings** step above controls access to Accessibility. The verification report records prompts actually observed in testing. [Google's advanced flow instructions](https://support.google.com/android/answer/17588095)

## Blocking rules

| Target | Rule | Intended to stay accessible |
| --- | --- | --- |
| Instagram | Home feed and Reel playback | DMs, search, profiles, Stories, and posting |
| Facebook | Reel playback from the Reels tab or feed on supported layouts | Feed, search, profiles, and regular videos |
| YouTube | Shorts playback | Regular videos of any orientation, search, subscriptions, and playlists |
| Snapchat | Spotlight playback | Chats, Snaps, and the camera |
| Snapchat | Stories tab and Story playback, including friends' Stories | Chats, Snaps, and the camera |
| TikTok and TikTok Lite | Entire app, including when launched by a link | Other apps |
| TikTok in supported browsers | The `tiktok.com` hostname and its subdomains when the active address is available | Other hosts, search queries, and pages that merely mention TikTok |

The selective rules depend on accessibility signals exposed by each app. Stillpoint leaves ambiguous screens usable. App updates and layout variations can change those signals. The first frame or audio can occur before Android reports the playback screen. See the [route-by-route verification report](VERIFICATION.md) for tested versions and observed outcomes.

On Instagram Home, Stillpoint covers the feed region while keeping native navigation available when the app exposes its bounds. In a confirmed short-form player, Stillpoint attempts Back once. If playback is still present, the block screen offers a way back or out of the app.

Snapchat's **Stories tab and playback** switch sits below **Spotlight playback**. It covers the screen when Stillpoint recognizes the selected Stories tab or a supported Story card, and attempts to leave recognized Story playback. This includes friends' Stories. The switch retains the previous Discover setting. Snapchat may expose different accessibility signals on different devices or versions, and this update's behavior in live Snapchat remains unverified.

The web rule recognizes eligible address controls in Chrome, Chrome Beta, Chrome Dev, Chrome Canary, and Brave. It also recognizes Firefox layouts that expose the legacy, committed-address field. Firefox 161.0's newer toolbar did not provide a reliable active hostname in the test. Pages remain usable when the browser hides the address or exposes an unsupported toolbar. [Browser verification](VERIFICATION.md#blocking-behaviour)

## Dashboard preview

<img src="docs/stillpoint-dashboard.webp" width="360" alt="Stillpoint 1.0.0 dashboard on Android 14 before enabling Accessibility">

Stillpoint 1.0.0 on Android 14 before enabling Accessibility.

## Privacy and controls

Android's Accessibility permission lets Stillpoint inspect the foreground app and inspect relevant user interface nodes in supported apps. Stillpoint uses package identity, screen-specific structural signals, and the visible address field of supported browsers to make blocking decisions on the device. It stores your settings locally and has no Internet permission. It does not store or transmit screen contents, messages, credentials, or screenshots.

Use the dashboard's master switch to pause blocking immediately, or use the individual switches to change a rule. Android Settings also lets you turn off the service entirely. The dashboard reports service connection and blocking status together.

## Build and test

Use JDK 17, Android SDK Platform 36, SDK Build Tools 36.0.0, and Platform Tools. The checked-in wrapper uses Gradle 8.13. Set `ANDROID_HOME` to the SDK directory or set `sdk.dir` in an untracked `local.properties` file. For connected tests use an emulator or test device with Android 8.0 or later.

```sh
./gradlew clean :app:lint :app:testDebugUnitTest :app:assembleDebug
./gradlew :fixture:assembleDebug
adb install -r fixture/build/outputs/apk/debug/fixture-debug.apk
./gradlew :app:connectedDebugAndroidTest
./gradlew :app:assembleRelease
```

The fixture is a separate Android application used by the debug instrumentation suite. Its layouts and package mappings are confined to test and debug builds. The connected suite enables the service using the Android test shell and restores its previous settings during cleanup. The phone install path uses Android Settings.

To build a signed release, supply `STILLPOINT_KEYSTORE`, `STILLPOINT_STORE_PASSWORD`, `STILLPOINT_KEY_ALIAS`, and `STILLPOINT_KEY_PASSWORD` privately in the build environment. Keep the keystore outside the checkout. With no release signing environment, `:app:assembleRelease` produces an unsigned APK. Debug builds use Gradle's debug key for local development and CI.

```sh
./gradlew :app:assembleRelease
apksigner verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk
sha256sum app/build/outputs/apk/release/app-release.apk
```

[STATUS.md](STATUS.md) tracks the latest build and remaining verification work.
