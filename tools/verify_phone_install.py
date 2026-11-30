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
LOWER_FILE = "Stillpoint-QA-0.9.0.apk"
FINAL_FILE = "Stillpoint-1.0.0.apk"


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
            raise VerificationError(f"ADB {args[0]} was unavailable or timed out") from error
        if required and result.returncode:
            raise VerificationError(f"ADB {args[0]} exited with status {result.returncode}")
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


def launch(phone: Phone, via_installer: bool) -> None:
    opened = False
    if via_installer:
        try:
            phone.tap(phone.wait_label(("Open",), INSTALLERS, seconds=8))
            opened = True
        except VerificationError:
            pass
    if not opened:
        phone.shell(
            "am", "start", "-a", "android.intent.action.MAIN",
            "-c", "android.intent.category.LAUNCHER", "-n", f"{PACKAGE}/.MainActivity",
        )
    phone.wait_label(("Focus controls",), {PACKAGE})


def rule_switch(phone: Phone) -> ET.Element:
    switch = phone.search_down((RULE,), {PACKAGE})
    if switch.get("class") != "android.widget.Switch" or switch.get("checkable") != "true":
        raise VerificationError("The Instagram Home feed switch was not available")
    return switch


def open_service_settings(phone: Phone) -> None:
    phone.wait_label(("Accessibility",), SETTINGS)
    for _ in range(8):
        nodes = phone.nodes()
        item = phone.find(nodes, ("Stillpoint",), SETTINGS)
        if item is not None:
            phone.tap(item)
            return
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
        open_service_settings(phone)
        target = phone.wait_label(("Use Stillpoint",), SETTINGS)
        phone.tap(target)
        dialog = phone.wait_label(("Allow", "Restricted setting", "Restricted settings"), SETTINGS)
        if dialog.get("text", "").casefold() == "allow":
            phone.tap(dialog)
            break
        if attempt:
            raise VerificationError("Android still showed Restricted setting after the App info action")
        restricted = True
        allow_restricted_settings(phone)

    deadline = time.monotonic() + 25
    while time.monotonic() < deadline:
        if accessibility_enabled(phone) and service_bound(phone):
            return restricted
        time.sleep(0.5)
    raise VerificationError("Android did not report Stillpoint enabled and bound after the Settings flow")


def verify(lower: Path, final: Path) -> None:
    if not lower.is_file() or not final.is_file():
        raise VerificationError("Two existing APK files are required")
    phone = Phone()
    print(f"DEVICE | Android {phone.shell('getprop', 'ro.build.version.release').strip()} | "
          f"API {phone.shell('getprop', 'ro.build.version.sdk').strip()}", flush=True)

    existing, debug = phone.package_state()
    if existing is not None:
        if not debug:
            raise VerificationError("An existing version is present. Only a previous debug test install may be removed")
        removal = phone.command("uninstall", PACKAGE)
        if "Success" not in removal:
            raise VerificationError("The previous debug test install could not be removed")
        print("SETUP | Removed the prior debug install using ADB", flush=True)

    phone.shell("input", "keyevent", "KEYCODE_WAKEUP")
    phone.shell("wm", "dismiss-keyguard")
    phone.shell("mkdir", "-p", "/sdcard/Download")
    lower_remote = f"/sdcard/Download/{LOWER_FILE}"
    final_remote = f"/sdcard/Download/{FINAL_FILE}"
    try:
        for source, remote in ((lower, lower_remote), (final, final_remote)):
            phone.command("push", str(source), remote, timeout=60)
        print("DOWNLOAD | Unverified. ADB staged both APKs in Android Downloads", flush=True)

        source_permission = install(phone, LOWER_FILE, 1)
        print(f"INSTALLER | Pass. Files opened Android Package Installer and installed code 1. "
              f"Unknown-source switch used={source_permission}", flush=True)
        launch(phone, via_installer=True)
        phone.wait_label(("Accessibility off",), {PACKAGE})
        print("FIRST LAUNCH | Pass. Stillpoint opened with Accessibility off", flush=True)

        starting_rule = rule_switch(phone)
        if starting_rule.get("checked") != "true":
            raise VerificationError("Instagram Home feed was not on in the clean install")
        phone.tap(starting_rule)
        if rule_switch(phone).get("checked") != "false":
            raise VerificationError("Instagram Home feed did not switch off")

        restricted = enable_accessibility(phone)
        print(f"ACCESSIBILITY | Pass. Disclosure shown, then enabled in Android Settings and service bound. "
              f"Restricted-settings action used={restricted}", flush=True)

        install(phone, FINAL_FILE, 2)
        launch(phone, via_installer=True)
        if rule_switch(phone).get("checked") != "false":
            raise VerificationError("The update did not preserve the Instagram Home feed preference")
        print("UPDATE | Pass. Android Package Installer updated code 1 to 2 and retained the rule set to off", flush=True)
    finally:
        try:
            phone.shell("rm", "-f", lower_remote, final_remote, required=False)
        except VerificationError:
            pass


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("lower_apk", type=Path)
    parser.add_argument("final_apk", type=Path)
    args = parser.parse_args()
    try:
        verify(args.lower_apk.resolve(), args.final_apk.resolve())
    except VerificationError as error:
        print(f"FAIL | {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
