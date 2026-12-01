#!/usr/bin/env python3
"""Exercise public YouTube routes logged out on an official Android Play emulator."""
from __future__ import annotations

from dataclasses import dataclass
import re
import sys
import time

from verify_browser import enable_service, secure_setting
from verify_phone_install import PACKAGE, Phone, VerificationError, resumed_component

YOUTUBE = "com.google.android.youtube"
SHORTS = "https://www.youtube.com/shorts/XS2A6aExLaA"
PORTRAIT = "https://www.youtube.com/watch?v=fiWUFea53KI"
SHORTS_IDS = (
    {"reel_player_page_container"},
    {"reel_watch_player", "reel_like_button"},
    {"reel_watch_fragment_root", "reel_recycler"},
)
WATCH_CONTAINER_IDS = {"player_view", "player_container", "watch_player", "watch_player_view"}
WATCH_CONTROL_IDS = {"regular_player_overlay", "time_bar", "time_bar_view", "play_pause_button"}
OPT_OUT = ("Skip", "Not now", "No thanks", "Use without an account", "Continue without an account")
GATES = {
    "update your app": "a YouTube update is required",
    "update available": "a YouTube update is offered",
    "switch to youtube.com": "the app directs viewers to YouTube.com",
    "sign in to continue": "a sign-in gate was shown",
    "sign in to confirm your age": "an age sign-in gate was shown",
    "choose an account": "an account chooser was shown",
    "you’re offline": "YouTube reported it was offline",
    "you're offline": "YouTube reported it was offline",
    "no connection": "YouTube reported no connection",
    "this video is unavailable": "YouTube reported the video unavailable",
    "video unavailable": "YouTube reported the video unavailable",
    "something went wrong": "YouTube showed a general error",
}


@dataclass
class Observation:
    foreground: bool = False
    player: bool = False
    playing: bool = False
    advanced: bool = False
    gate: str | None = None
    position: int | None = None


def current_app(phone: Phone) -> str:
    return resumed_component(phone).split("/", 1)[0]


def preflight(phone: Phone) -> None:
    accounts = phone.shell("dumpsys", "account")
    account_counts = re.findall(r"(?mi)^\s*Accounts:\s*(\d+)\s*$", accounts)
    if not account_counts or any(int(count) != 0 for count in account_counts):
        raise VerificationError("Could not confirm that the dedicated emulator has no accounts")

    metadata = phone.shell("dumpsys", "package", YOUTUBE)
    name = re.search(r"\bversionName=([0-9A-Za-z.\-_]+)", metadata)
    code = re.search(r"\bversionCode=(\d+)", metadata)
    if name is None or code is None or phone.package_state()[0] is None:
        raise VerificationError("Preinstalled YouTube or the Stillpoint test build was unavailable")
    if not phone.shell("pm", "path", YOUTUBE).strip().startswith("package:/product/"):
        raise VerificationError("The YouTube package was not preinstalled on the official emulator image")
    release = phone.shell("getprop", "ro.build.version.release").strip()
    sdk = phone.shell("getprop", "ro.build.version.sdk").strip()
    print(f"YOUTUBE DEVICE | Android {release} API {sdk}. "
          f"Preinstalled YouTube {name.group(1)} ({code.group(1)}). No accounts", flush=True)


def open_route(phone: Phone, url: str) -> None:
    phone.shell("am", "force-stop", YOUTUBE)
    phone.shell("am", "start", "-a", "android.intent.action.VIEW", "-d", url, "-p", YOUTUBE)


def media_state(phone: Phone) -> tuple[bool, int | None]:
    report = phone.shell("dumpsys", "media_session", required=False)
    for section in re.split(r"(?m)^\s*package=", report)[1:]:
        if section.splitlines()[0].strip() != YOUTUBE:
            continue
        state = re.search(r"PlaybackState\s*\{state=(\d+).*?position=(-?\d+)", section, re.DOTALL)
        if state is not None and state.group(1) == "3":
            return True, int(state.group(2))
    return False, None


def observe_ui(phone: Phone, *, shorts: bool, seconds: int = 32) -> Observation:
    deadline = time.monotonic() + seconds
    result = Observation()
    skipped = False
    while time.monotonic() < deadline:
        foreground = current_app(phone) == YOUTUBE
        result.foreground |= foreground
        if foreground:
            playing, position = media_state(phone)
            if playing:
                result.advanced |= result.position is not None and position is not None and position > result.position
                result.position = position
            result.playing |= playing
        nodes = phone.nodes()
        ids = {
            node.get("resource-id", "").removeprefix(f"{YOUTUBE}:id/")
            for node in nodes if node.get("package") == YOUTUBE
        }
        short_player = any(signature <= ids for signature in SHORTS_IDS)
        regular_player = bool(ids & WATCH_CONTAINER_IDS and ids & WATCH_CONTROL_IDS) and not short_player
        result.player |= short_player if shorts else regular_player
        for node in nodes:
            if node.get("package") not in {YOUTUBE, "android", "com.google.android.gms"}:
                continue
            for attribute in ("text", "content-desc"):
                label = node.get(attribute, "").strip().casefold()
                if label in GATES:
                    result.gate = GATES[label]
        if result.player and result.playing:
            return result
        opt_out = phone.find(nodes, OPT_OUT, {YOUTUBE, "android", "com.google.android.gms"})
        if opt_out is not None and not skipped:
            phone.tap(opt_out)
            skipped = True
        elif result.gate is not None and not result.player:
            return result
        time.sleep(0.5)
    return result


def observe_block(phone: Phone, *, baseline: Observation) -> bool:
    if not baseline.player:
        print("YOUTUBE SHORTS BLOCK | Untested. No verified native Shorts control player", flush=True)
        return False

    deadline = time.monotonic() + 28
    seen_youtube = False
    playing = False
    while time.monotonic() < deadline:
        foreground = current_app(phone)
        seen_youtube |= foreground == YOUTUBE
        playing |= foreground == YOUTUBE and media_state(phone)[0]
        # Dumpsys does not attach a UI Automator connection that suppresses Stillpoint.
        windows = phone.shell("dumpsys", "window", "windows", required=False)
        overlay = any(
            "ty=ACCESSIBILITY_OVERLAY" in entry and f"package={PACKAGE}" in entry
            for entry in re.split(r"(?m)^\s*Window #\d+ ", windows)[1:]
        )
        if overlay or (seen_youtube and foreground not in {YOUTUBE, "unavailable"} and foreground):
            proof = "Stillpoint accessibility overlay" if overlay else "automatic return from YouTube"
            print(f"YOUTUBE SHORTS BLOCK | Pass. Observed {proof}. "
                  f"YouTube reported playing in sampled checks={playing}. Initial frames/audio not measured", flush=True)
            return True
        time.sleep(0.3)
    print(f"YOUTUBE SHORTS BLOCK | Unverified. No observable Stillpoint overlay or automatic return. "
          f"YouTube foreground observed={seen_youtube}, app-reported playing={playing}", flush=True)
    return False


def report_route(label: str, route: Observation) -> None:
    if route.player:
        print(f"{label} | Native player visible. App-reported playing={route.playing}, "
              f"position advanced in samples={route.advanced}", flush=True)
    else:
        reason = route.gate or ("no native player evidence" if route.foreground else "YouTube did not reach foreground")
        print(f"{label} | Unverified. {reason}", flush=True)


def verify() -> bool:
    phone = Phone()
    preflight(phone)
    original_services = phone.shell("settings", "get", "secure", "enabled_accessibility_services").strip()
    original_enabled = phone.shell("settings", "get", "secure", "accessibility_enabled").strip()
    other_services = ":".join(
        item for item in original_services.split(":")
        if item and item != "null" and not item.startswith(f"{PACKAGE}/")
    )
    try:
        secure_setting(phone, "enabled_accessibility_services", other_services)
        if not other_services:
            secure_setting(phone, "accessibility_enabled", "0")
        open_route(phone, SHORTS)
        baseline = observe_ui(phone, shorts=True)
        report_route("YOUTUBE SHORTS CONTROL", baseline)

        enable_service(phone, other_services)
        print("YOUTUBE SETUP | ADB enabled Stillpoint for this dedicated emulator only", flush=True)
        open_route(phone, SHORTS)
        blocked = observe_block(phone, baseline=baseline)

        open_route(phone, PORTRAIT)
        portrait = observe_ui(phone, shorts=False)
        report_route("YOUTUBE REGULAR PORTRAIT", portrait)
        print("YOUTUBE EVIDENCE | Public HTTPS intents issued with ADB. "
              "Playback is reported only from native player and media session observations", flush=True)
        return blocked and portrait.player and portrait.playing
    finally:
        phone.shell("am", "force-stop", YOUTUBE, required=False)
        secure_setting(phone, "enabled_accessibility_services", original_services)
        secure_setting(phone, "accessibility_enabled", original_enabled)


if __name__ == "__main__":
    try:
        sys.exit(0 if verify() else 1)
    except VerificationError as error:
        print(f"YOUTUBE | Unverified. {error}", file=sys.stderr, flush=True)
        sys.exit(1)
