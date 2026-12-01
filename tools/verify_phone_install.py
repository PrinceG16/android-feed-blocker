#!/usr/bin/env python3
"""Drive a dedicated, English-language Android emulator through Files and Settings UI."""
from __future__ import annotations

import argparse
import os
from pathlib import Path
import re
import shlex
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PACKAGE = "com.princeg16.feedblocker"
SERVICE = f"{PACKAGE}.service.FocusAccessibilityService"
SETTINGS = {"com.android.settings"}
FILES = {"com.android.documentsui", "com.google.android.documentsui"}
INSTALLERS = {
    "com.android.packageinstaller",
    "com.google.android.packageinstaller",
    "com.android.permissioncontroller",
    "com.google.android.permissioncontroller",
}
DOWNLOADS = "content://com.android.providers.downloads.documents/root/downloads"
RULE = "Instagram, Home feed"
RESTRICTED = ("Restricted setting", "Restricted settings")
LOWER_FILE = "Stillpoint-QA-previous.apk"
FINAL_FILE = "Stillpoint-QA-update.apk"


class VerificationError(RuntimeError):
    pass


class Phone:
    def __init__(self) -> None:
        self.adb = [os.environ.get("ADB", "adb"), "-e"]
        if self.shell("getprop", "ro.kernel.qemu").strip() != "1":
            raise VerificationError("A dedicated Android emulator is required")
        size = self.shell("wm", "size")
        dimensions = re.findall(r"(?:Physical|Override) size: (\d+)x(\d+)", size)
        if not dimensions:
            raise VerificationError("Android display dimensions were unavailable")
        self.width, self.height = map(int, dimensions[-1])

    def command(self, *args: str, required: bool = True, timeout: int = 25) -> str:
        operation = " ".join(shlex.split(args[1])[:2]) if args[0] == "shell" else args[0]
        try:
            result = subprocess.run(
                [*self.adb, *args],
                stdout=subprocess.PIPE,
                stderr=subprocess.PIPE,
                text=True,
                errors="replace",
                timeout=timeout,
                check=False,
            )
        except (OSError, subprocess.TimeoutExpired) as error:
            raise VerificationError(f"ADB {operation} was unavailable or timed out") from error
        if required and result.returncode:
            raise VerificationError(f"ADB {operation} exited with status {result.returncode}")
        return result.stdout

    def shell(self, *args: str, required: bool = True) -> str:
        return self.command("shell", shlex.join(args), required=required)

    def nodes(self) -> list[ET.Element]:
        # The hierarchy is consumed in process and never written to the host or the report.
        output = self.command("exec-out", "uiautomator", "dump", "/dev/stdout", required=False)
        start = output.find("<hierarchy")
        end = output.rfind("</hierarchy>")
        if start < 0 or end < start:
            return []
        try:
            return list(ET.fromstring(output[start : end + len("</hierarchy>")]).iter("node"))
        except ET.ParseError:
            return []

    @staticmethod
    def find(
        nodes: list[ET.Element],
        labels: tuple[str, ...],
        packages: set[str],
    ) -> ET.Element | None:
        expected = {label.casefold() for label in labels}
        for node in nodes:
            if node.get("package") not in packages:
                continue
            values = (node.get("text", ""), node.get("content-desc", ""))
            if any(value.casefold() in expected for value in values):
                return node
        return None

    def wait_ui(self, predicate, description: str, seconds: int = 30):
        deadline = time.monotonic() + seconds
        while time.monotonic() < deadline:
            match = predicate(self.nodes())
            if match is not None and match is not False:
                return match
            time.sleep(0.4)
        raise VerificationError(f"Android UI did not show {description}")

    def wait_label(
        self,
        labels: tuple[str, ...],
        packages: set[str],
        seconds: int = 30,
    ) -> ET.Element:
        return self.wait_ui(lambda nodes: self.find(nodes, labels, packages), " / ".join(labels), seconds)

    @staticmethod
    def click_target(node: ET.Element, nodes: list[ET.Element]) -> ET.Element | None:
        # Preference titles are usually children of the clickable row.
        parent = {child: candidate for candidate in nodes for child in candidate}
        current = node
        while current is not None:
            if current.get("clickable") == "true":
                return current
            current = parent.get(current)
        return None

    def tap(self, node: ET.Element) -> None:
        bounds = re.fullmatch(r"\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", node.get("bounds", ""))
        if not bounds:
            raise VerificationError("An Android UI control did not have touch bounds")
        left, top, right, bottom = map(int, bounds.groups())
        left, top = max(0, left), max(0, top)
        right, bottom = min(self.width, right), min(self.height, bottom)
        if left >= right or top >= bottom:
            raise VerificationError("An Android UI control was outside the screen")
        self.shell("input", "tap", str((left + right) // 2), str((top + bottom) // 2))

    def scroll(self, down: bool) -> None:
        start, end = (78, 30) if down else (27, 78)
        x = str(self.width // 2)
        self.shell("input", "swipe", x, str(self.height * start // 100), x, str(self.height * end // 100), "330")

    def search_down(self, labels: tuple[str, ...], packages: set[str]) -> ET.Element:
        for _ in range(8):
            match = self.find(self.nodes(), labels, packages)
            if match is not None:
                return match
            self.scroll(down=True)
        raise VerificationError(f"Could not reach {' / '.join(labels)} by scrolling")

    def back(self) -> None:
        self.shell("input", "keyevent", "KEYCODE_BACK")

    def package_state(self) -> tuple[int | None, bool]:
        detail = self.shell("dumpsys", "package", PACKAGE)
        code = re.search(r"\bversionCode=(\d+)\b", detail)
        debug = re.search(r"\b(?:flags|pkgFlags)=\[[^\]\n]*\bDEBUGGABLE\b", detail)
        return (int(code.group(1)) if code else None, debug is not None)

    def wait_version(self, version: int) -> None:
        deadline = time.monotonic() + 45
        while time.monotonic() < deadline:
            if self.package_state()[0] == version:
                return
            time.sleep(0.5)
        raise VerificationError(f"Installed version code did not become {version}")


def open_download(phone: Phone, file_name: str) -> None:
    phone.shell(
        "am", "start", "-a", "android.intent.action.VIEW",
        "-d", DOWNLOADS, "-t", "vnd.android.document/root",
        required=False,
    )
    try:
        file = phone.wait_label((file_name,), FILES, seconds=7)
    except VerificationError:
        phone.shell("am", "start", "-a", "android.intent.action.MAIN", "-c", "android.intent.category.APP_FILES")
        nodes = phone.nodes()
        file = phone.find(nodes, (file_name,), FILES)
        if file is None:
            drawer = phone.wait_label(("Show roots", "Open navigation drawer", "Show navigation drawer"), FILES)
            phone.tap(drawer)
            phone.tap(phone.wait_label(("Downloads",), FILES))
            file = phone.wait_label((file_name,), FILES)
    phone.tap(file)


def install(phone: Phone, file_name: str, version: int) -> bool:
    open_download(phone, file_name)
    action = phone.wait_label(("Install", "Update", "Settings"), INSTALLERS)
    allowed_source = action.get("text", "").casefold() == "settings"
    if allowed_source:
        phone.tap(action)
        unknown_source = phone.wait_label(("Allow from this source",), SETTINGS)
        phone.tap(unknown_source)
        phone.back()
        try:
            action = phone.wait_label(("Install", "Update"), INSTALLERS, seconds=8)
        except VerificationError:
            open_download(phone, file_name)
            action = phone.wait_label(("Install", "Update"), INSTALLERS)
    phone.tap(action)
    phone.wait_version(version)
    return allowed_source


def dashboard_visible(nodes: list[ET.Element]) -> bool:
    return any(node.get("resource-id") == f"{PACKAGE}:id/dashboard_scroll" for node in nodes) or (
        Phone.find(nodes, ("Focus controls", "App rules", RULE), {PACKAGE}) is not None
    )


def resumed_component(phone: Phone) -> str:
    report = phone.shell("dumpsys", "activity", "activities")
    for line in report.splitlines():
        if "topResumedActivity" in line or "mResumedActivity" in line:
            component = re.search(r"\bu\d+ ([A-Za-z0-9_.]+/[A-Za-z0-9_.$]+)", line)
            if component is not None:
                return component.group(1)
    return "unavailable"


def launch(phone: Phone) -> str:
    try:
        phone.tap(phone.wait_label(("Open",), INSTALLERS, seconds=8))
        phone.wait_ui(dashboard_visible, "the Stillpoint dashboard", seconds=10)
        return "Package Installer Open button"
    except VerificationError:
        pass

    phone.shell("input", "keyevent", "KEYCODE_WAKEUP", required=False)
    phone.shell("wm", "dismiss-keyguard", required=False)
    try:
        # Android 14's Intent CLI accepts a raw mask for NEW_TASK | CLEAR_TASK.
        phone.shell(
            "am", "start", "-W", "-f", "0x10008000",
            "-a", "android.intent.action.MAIN",
            "-c", "android.intent.category.LAUNCHER", "-n", f"{PACKAGE}/.MainActivity",
        )
        phone.wait_ui(dashboard_visible, "the Stillpoint dashboard")
    except VerificationError as error:
        raise VerificationError(
            f"{error}. Resumed component={resumed_component(phone)}, "
            f"installed version code={phone.package_state()[0]}"
        ) from error
    return "ADB launcher action"


def rule_switch(phone: Phone) -> ET.Element:
    switch = phone.find(phone.nodes(), (RULE,), {PACKAGE})
    if switch is None:
        for _ in range(5):
            nodes = phone.nodes()
            switch = phone.find(nodes, (RULE,), {PACKAGE})
            if switch is not None or phone.find(nodes, ("Focus controls",), {PACKAGE}) is not None:
                break
            phone.scroll(down=False)
    if switch is None:
        switch = phone.search_down((RULE,), {PACKAGE})
    if switch.get("class") != "android.widget.Switch" or switch.get("checkable") != "true":
        raise VerificationError("The Instagram Home feed switch was not available")
    return switch


def open_service_settings(phone: Phone) -> bool:
    phone.wait_label(("Accessibility",), SETTINGS)
    for _ in range(8):
        nodes = phone.nodes()
        item = phone.find(nodes, ("Stillpoint",), SETTINGS)
        if item is not None:
            row = phone.click_target(item, nodes)
            target = row if row is not None else item
            phone.tap(target)
            return item.get("enabled") == "false" or target.get("enabled") == "false"
        submenu = phone.find(nodes, ("Installed apps", "Downloaded apps", "Installed services"), SETTINGS)
        target = phone.click_target(submenu, nodes) if submenu is not None else None
        if target is not None:
            phone.tap(target)
        else:
            phone.scroll(down=True)
    raise VerificationError("Stillpoint did not appear in Android Accessibility settings")


def allow_restricted_settings(phone: Phone) -> None:
    phone.shell("am", "start", "-a", "android.settings.APPLICATION_DETAILS_SETTINGS", "-d", f"package:{PACKAGE}")
    phone.wait_label(("Stillpoint",), SETTINGS)
    phone.tap(phone.wait_label(("More options",), SETTINGS))
    phone.tap(phone.wait_label(("Allow restricted settings",), SETTINGS))
    try:
        phone.tap(phone.wait_label(("Allow", "Continue"), SETTINGS, seconds=4))
    except VerificationError:
        pass
    phone.shell("am", "start", "-a", "android.settings.ACCESSIBILITY_SETTINGS")


def accessibility_enabled(phone: Phone) -> bool:
    entries = phone.shell("settings", "get", "secure", "enabled_accessibility_services").strip().split(":")
    return any(entry in {f"{PACKAGE}/{SERVICE}", f"{PACKAGE}/.service.FocusAccessibilityService"} for entry in entries)


def service_bound(phone: Phone) -> bool:
    dump = phone.shell("dumpsys", "accessibility")
    # Android 14 reports the service label in Bound services and the component
    # separately in Enabled services.
    bound = re.search(r"Bound services:\{(.*?)\n[ \t]*Enabled services:", dump, re.DOTALL)
    return bound is not None and (
        PACKAGE in bound.group(1) or re.search(r"Service\[label=Stillpoint[,\]]", bound.group(1)) is not None
    )


def stillpoint_overlay_visible(phone: Phone) -> bool:
    # A window dump does not open an Automation session that suppresses Stillpoint.
    windows = phone.shell("dumpsys", "window", "windows", required=False)
    return any(
        "ty=ACCESSIBILITY_OVERLAY" in entry and f"package={PACKAGE}" in entry
        for entry in re.split(r"(?m)^\s*Window #\d+ ", windows)[1:]
    )


def service_control(phone: Phone, nodes: list[ET.Element]) -> ET.Element | None:
    restricted = phone.find(nodes, RESTRICTED, SETTINGS)
    if restricted is not None:
        return restricted
    labeled = phone.find(nodes, ("Use Stillpoint", "Use service"), SETTINGS)
    if labeled is not None:
        return labeled
    if phone.find(nodes, ("Stillpoint",), SETTINGS) is None:
        return None
    # The Android 14 SettingsLib main switch uses this framework ID. The
    # preference's title can be omitted from the accessible switch bar.
    return next(
        (
            node for node in nodes
            if node.get("package") in SETTINGS
            and node.get("resource-id") == "android:id/switch_widget"
            and node.get("class") == "android.widget.Switch"
        ),
        None,
    )


def is_restricted_dialog(node: ET.Element) -> bool:
    labels = (node.get("text", ""), node.get("content-desc", ""))
    return any(label.casefold() in {"restricted setting", "restricted settings"} for label in labels)


def wait_service_state(phone: Phone, expected: bool) -> None:
    deadline = time.monotonic() + 25
    while time.monotonic() < deadline:
        if accessibility_enabled(phone) == expected and service_bound(phone) == expected:
            return
        time.sleep(0.5)
    state = "enabled and bound" if expected else "disabled and unbound"
    raise VerificationError(f"Android did not report Stillpoint {state} after the Settings action")


def enable_accessibility(phone: Phone) -> bool:
    for _ in range(5):
        setup = phone.find(phone.nodes(), ("Set up Accessibility",), {PACKAGE})
        if setup is not None:
            phone.tap(setup)
            break
        phone.scroll(down=False)
    else:
        raise VerificationError("Stillpoint's Accessibility onboarding was unavailable")

    phone.wait_label(("Enable Accessibility",), {PACKAGE})
    phone.wait_ui(
        lambda nodes: any(
            node.get("package") == PACKAGE
            and "Stillpoint uses Android Accessibility" in node.get("text", "")
            and "never stored or sent" in node.get("text", "")
            for node in nodes
        ),
        "the Accessibility access and privacy disclosure",
    )
    phone.tap(phone.wait_label(("Open Android settings",), {PACKAGE}))
    restricted = False
    for attempt in range(2):
        disabled_row = open_service_settings(phone)
        try:
            target = phone.wait_ui(
                lambda nodes: service_control(phone, nodes),
                "the Stillpoint switch or Android's Restricted setting dialog",
                seconds=10 if disabled_row else 25,
            )
        except VerificationError:
            if not disabled_row or attempt:
                raise
        else:
            if not is_restricted_dialog(target):
                phone.tap(target)
                confirmation = phone.wait_label(("Allow", *RESTRICTED), SETTINGS)
                if not is_restricted_dialog(confirmation):
                    phone.tap(confirmation)
                    wait_service_state(phone, expected=True)
                    return restricted
        if attempt:
            raise VerificationError("Android still restricted Accessibility after the App info action")
        restricted = True
        allow_restricted_settings(phone)
    raise VerificationError("Android Accessibility was not enabled")


def cycle_accessibility(phone: Phone) -> None:
    target = phone.wait_ui(lambda nodes: service_control(phone, nodes), "the enabled Stillpoint switch")
    if is_restricted_dialog(target):
        raise VerificationError("Android restricted the service while checking its off and on cycle")
    phone.tap(target)
    phone.tap(phone.wait_label(("Stop", "Turn off"), SETTINGS))
    wait_service_state(phone, expected=False)

    target = phone.wait_ui(lambda nodes: service_control(phone, nodes), "the disabled Stillpoint switch")
    if is_restricted_dialog(target):
        raise VerificationError("Android restricted the service while turning it on again")
    phone.tap(target)
    phone.tap(phone.wait_label(("Allow",), SETTINGS))
    wait_service_state(phone, expected=True)


def prepare_phone() -> Phone:
    phone = Phone()
    print(f"DEVICE | Android {phone.shell('getprop', 'ro.build.version.release').strip()} | "
          f"API {phone.shell('getprop', 'ro.build.version.sdk').strip()}", flush=True)
    phone.shell("input", "keyevent", "KEYCODE_WAKEUP")
    phone.shell("wm", "dismiss-keyguard")
    phone.shell("mkdir", "-p", "/sdcard/Download")
    return phone


def verify_clean_release(apk: Path, release_code: int) -> None:
    if not apk.is_file() or release_code < 1:
        raise VerificationError("An existing final APK and a positive release version code are required")
    phone = prepare_phone()
    if phone.package_state()[0] is not None:
        raise VerificationError("The clean install check requires an emulator without a prior Stillpoint install")

    remote_apk = f"/sdcard/Download/{FINAL_FILE}"
    try:
        phone.command("push", str(apk), remote_apk, timeout=60)
        print("DOWNLOAD | Unverified. ADB staged the exact signed APK in Android Downloads", flush=True)
        source_permission = install(phone, FINAL_FILE, release_code)
        print(f"CLEAN INSTALLER | Pass. Android Package Installer installed code {release_code}. "
              f"Unknown-source switch used={source_permission}", flush=True)
        phone.tap(phone.wait_label(("Open",), INSTALLERS))
        phone.wait_ui(dashboard_visible, "the Stillpoint dashboard")
        phone.wait_label(("Accessibility off",), {PACKAGE})
        if rule_switch(phone).get("checked") != "true":
            raise VerificationError("Instagram Home feed was not on in the clean install")
        print(f"CLEAN LAUNCH | Pass. Code {release_code} opened from Package Installer with its initial settings", flush=True)

        restricted = enable_accessibility(phone)
        print(f"CLEAN ACCESSIBILITY | Pass. Code {release_code} showed its disclosure and bound after Android Settings. "
              f"Restricted-settings action used={restricted}", flush=True)
    finally:
        try:
            phone.shell("rm", "-f", remote_apk, required=False)
        except VerificationError:
            pass


def verify(lower: Path, final: Path, previous_code: int, release_code: int) -> None:
    if not lower.is_file() or not final.is_file():
        raise VerificationError("Two existing APK files are required")
    if not 0 < previous_code < release_code:
        raise VerificationError("The release version code must exceed the installed version code")
    phone = prepare_phone()

    existing, debug = phone.package_state()
    if existing is not None:
        if not debug:
            raise VerificationError("An existing version is present. Only a previous debug test install may be removed")
        removal = phone.command("uninstall", PACKAGE)
        if "Success" not in removal:
            raise VerificationError("The previous debug test install could not be removed")
        print("SETUP | Removed the prior debug install using ADB", flush=True)

    lower_remote = f"/sdcard/Download/{LOWER_FILE}"
    final_remote = f"/sdcard/Download/{FINAL_FILE}"
    try:
        for source, remote in ((lower, lower_remote), (final, final_remote)):
            phone.command("push", str(source), remote, timeout=60)
        print("DOWNLOAD | Unverified. ADB staged both APKs in Android Downloads", flush=True)

        source_permission = install(phone, LOWER_FILE, previous_code)
        print(f"INSTALLER | Pass. Files opened Android Package Installer and installed code {previous_code}. "
              f"Unknown-source switch used={source_permission}", flush=True)
        launch_path = launch(phone)
        phone.wait_label(("Accessibility off",), {PACKAGE})
        print(f"FIRST LAUNCH | Pass. Stillpoint opened with Accessibility off via {launch_path}", flush=True)

        starting_rule = rule_switch(phone)
        if starting_rule.get("checked") != "true":
            raise VerificationError("Instagram Home feed was not on in the clean install")
        phone.tap(starting_rule)
        if rule_switch(phone).get("checked") != "false":
            raise VerificationError("Instagram Home feed did not switch off")

        accessibility_error = None
        try:
            restricted = enable_accessibility(phone)
        except VerificationError as error:
            print(f"ACCESSIBILITY | Failed. {error}", flush=True)
            accessibility_error = error
        else:
            print(f"ACCESSIBILITY | Pass. Disclosure shown, then enabled in Android Settings and service bound. "
                  f"Restricted-settings action used={restricted}", flush=True)
            try:
                cycle_accessibility(phone)
                print("ACCESSIBILITY CYCLE | Pass. Stopped and re-enabled in Settings. Service rebound", flush=True)
            except VerificationError as error:
                print(f"ACCESSIBILITY CYCLE | Failed. {error}", flush=True)
                accessibility_error = error

        try:
            install(phone, FINAL_FILE, release_code)
            print(f"UPDATE INSTALLER | Pass. Android Package Installer applied version code "
                  f"{release_code} over code {previous_code}", flush=True)
            launch_path = launch(phone)
            print(f"UPDATED LAUNCH | Pass. Stillpoint code {release_code} opened via {launch_path}", flush=True)
            if rule_switch(phone).get("checked") != "false":
                raise VerificationError("The update did not preserve the Instagram Home feed preference")
        except VerificationError as error:
            print(f"UPDATE | Failed. {error}", flush=True)
            raise
        print(f"UPDATE | Pass. Android Package Installer updated code {previous_code} to {release_code} "
              "and retained the rule set to off", flush=True)
        if accessibility_error is not None:
            raise accessibility_error
    finally:
        try:
            phone.shell("rm", "-f", lower_remote, final_remote, required=False)
        except VerificationError:
            pass


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("first_apk", type=Path, help="The release APK for a clean install, or the older APK for an update")
    parser.add_argument("final_apk", type=Path, nargs="?", help="The newer APK when checking an update")
    parser.add_argument("--previous-code", type=int, default=1)
    parser.add_argument("--release-code", type=int, default=2)
    args = parser.parse_args()
    try:
        if args.final_apk is None:
            verify_clean_release(args.first_apk.resolve(), args.release_code)
        else:
            verify(args.first_apk.resolve(), args.final_apk.resolve(), args.previous_code, args.release_code)
    except VerificationError as error:
        print(f"FAIL | {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
