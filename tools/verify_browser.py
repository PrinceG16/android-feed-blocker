#!/usr/bin/env python3
"""Exercise the TikTok web rule in an official browser on a dedicated Android emulator."""
from __future__ import annotations

import argparse
from contextlib import contextmanager
from dataclasses import dataclass
from hashlib import file_digest
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import os
from pathlib import Path
import re
from secrets import token_urlsafe
import threading
import time
from urllib.error import HTTPError
from urllib.parse import urlsplit
from urllib.request import HTTPRedirectHandler, Request, build_opener

from verify_phone_install import PACKAGE, SERVICE, Phone, VerificationError, service_bound, stillpoint_overlay_visible

APK_SHA256 = "ca722f43138d3d53617c6353d7f8ce296ef1898eed8a3c6ee227d74a7110c249"
TIKTOK_URL = "https://www.tiktok.com/@tiktok"
SEARCH_URL = "https://duckduckgo.com/?q=TikTok"
ARTICLE = "Stillpoint browser QA"
TIKTOK_LINK = "Open actual TikTok link"
SEARCH_LINK = "Search for TikTok"
LOOKALIKE_LINK = "Open lookalike hostname"
DOWNLOAD_NAME = "stillpoint-1.0.0.apk"


@dataclass(frozen=True)
class Browser:
    name: str
    package: str
    address_view: str

    @property
    def address_id(self) -> str:
        return f"{self.package}:id/{self.address_view}"


FIREFOX = Browser("Firefox", "org.mozilla.firefox", "mozac_browser_toolbar_url_view")
CHROME = Browser("Chrome", "com.android.chrome", "url_bar")


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def asset_redirect(asset_id: str, token: str | None) -> str:
    repo = os.environ.get("GITHUB_REPOSITORY", "")
    if not token or repo.casefold() != "princeg16/android-feed-blocker":
        raise VerificationError("Host GitHub repository credentials were unavailable")
    req = Request(f"https://api.github.com/repos/{repo}/releases/assets/{asset_id}", headers={
        "Authorization": f"Bearer {token}", "Accept": "application/octet-stream",
        "X-GitHub-Api-Version": "2022-11-28", "User-Agent": "Stillpoint Android QA",
    })
    try:
        with build_opener(NoRedirect()).open(req, timeout=20) as response:
            raise VerificationError(f"GitHub asset API returned HTTP {response.status} without a redirect")
    except HTTPError as error:
        location = error.headers.get("Location", "")
        target = urlsplit(location)
        if error.code == 302 and target.scheme == "https" and target.hostname in {
            "release-assets.githubusercontent.com", "objects.githubusercontent.com",
        }:
            return location
        raise VerificationError(f"GitHub asset API returned HTTP {error.code} without a usable CDN redirect") from None
    except OSError:
        raise VerificationError("GitHub asset API was unreachable from the runner") from None


class TestPage:
    def __init__(self, asset_id: str | None, token: str | None = None) -> None:
        self.asset_id = asset_id
        self.tiktok_opens = 0
        self.article_views = 0
        self.lookalike_opened = False
        self.download_sent = False
        self.download_path = f"/download/{token_urlsafe(18)}"
        self.download_error: str | None = None
        page = self

        class Handler(BaseHTTPRequestHandler):
            def do_GET(self) -> None:
                if self.path == page.download_path and page.asset_id is not None:
                    try:
                        cdn_url = asset_redirect(page.asset_id, token)
                    except VerificationError as error:
                        page.download_error = str(error)
                        self.send_error(502)
                        return
                    self.send_response(302)
                    self.send_header("Location", cdn_url)
                    self.send_header("Cache-Control", "no-store")
                    self.end_headers()
                    page.download_sent = True
                    return
                if self.path.startswith("/lookalike"):
                    page.lookalike_opened = True
                body = page.html().encode()
                self.send_response(200)
                self.send_header("Content-Type", "text/html; charset=utf-8")
                self.send_header("Referrer-Policy", "no-referrer")
                self.send_header("Content-Length", str(len(body)))
                self.end_headers()
                self.wfile.write(body)

            def do_POST(self) -> None:
                if self.path == "/tiktok-opened":
                    page.tiktok_opens += 1
                if self.path == "/article-shown":
                    page.article_views += 1
                self.send_response(204)
                self.end_headers()

            def log_message(self, *_args) -> None:
                # Suppress HTTP logs, including the private download path.
                pass

        self.server = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        self.port = self.server.server_port
        self.article_url = f"http://127.0.0.1:{self.port}/"
        self.lookalike_host = "tiktok.com.127.0.0.1.sslip.io"
        self.lookalike_url = f"http://{self.lookalike_host}:{self.port}/lookalike"
        self.download_url = f"http://127.0.0.1:{self.port}{self.download_path}"

    def html(self) -> str:
        return f"""<!doctype html><html lang="en"><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1"><title>{ARTICLE}</title>
<h1>{ARTICLE}</h1><p>This unrelated test page mentions TikTok.</p>
<p><a id="tiktok" href="{TIKTOK_URL}">{TIKTOK_LINK}</a></p>
<p><a href="{SEARCH_URL}">{SEARCH_LINK}</a></p>
<p><a href="{self.lookalike_url}">{LOOKALIKE_LINK}</a></p>
<script>document.getElementById('tiktok').addEventListener('click', () =>
  navigator.sendBeacon('/tiktok-opened'));
window.addEventListener('pageshow', () => navigator.sendBeacon('/article-shown'));</script></html>"""


@contextmanager
def test_page(phone: Phone, asset_id: str | None, token: str | None):
    page = TestPage(asset_id, token)
    port = f"tcp:{page.port}"
    thread = threading.Thread(target=page.server.serve_forever, daemon=True)
    thread.start()
    try:
        phone.command("reverse", port, port)
        yield page
    finally:
        try:
            phone.command("reverse", "--remove", port, required=False)
        finally:
            page.server.shutdown()
            page.server.server_close()


def secure_setting(phone: Phone, name: str, value: str) -> None:
    if value in {"null", ""}:
        phone.shell("settings", "delete", "secure", name)
    else:
        phone.shell("settings", "put", "secure", name, value)


def open_url(phone: Phone, browser: Browser, url: str) -> None:
    phone.shell("am", "start", "-a", "android.intent.action.VIEW", "-d", url, "-p", browser.package)


def host(nodes, browser: Browser) -> str:
    for node in nodes:
        if node.get("package") != browser.package or node.get("resource-id") != browser.address_id:
            continue
        address = node.get("text", "").strip()
        try:
            return (urlsplit(address if "://" in address else f"https://{address}").hostname or "").lower()
        except ValueError:
            return ""
    return ""


def wait_browser_article(phone: Phone, browser: Browser, page: TestPage) -> None:
    opt_out = ("Skip", "Not now", "No thanks", "No", "Maybe later", "Close", "Don't allow")
    continue_labels = ("Continue", "Start browsing", "Finish")
    if browser == CHROME:
        opt_out += ("Use without an account", "Continue without an account", "Don't sign in")
        continue_labels += ("Accept & continue", "Accept and continue", "Got it")
    open_url(phone, browser, page.article_url)
    for attempt in range(8):
        time.sleep(1)
        nodes = phone.nodes()
        if phone.find(nodes, (ARTICLE,), {browser.package}) is not None:
            return
        button = phone.find(nodes, opt_out, {browser.package, "android", "com.android.permissioncontroller"})
        if button is None:
            button = phone.find(nodes, continue_labels, {browser.package})
        if button is not None:
            phone.tap(button)
        elif attempt in {2, 5}:
            open_url(phone, browser, page.article_url)
    raise VerificationError(f"{browser.name} onboarding could not be cleared or the loopback control article did not load")


def wait_host(phone: Phone, browser: Browser, expected, description: str) -> str:
    time.sleep(1.2)
    return phone.wait_ui(lambda nodes: host(nodes, browser) if expected(host(nodes, browser)) else None,
                         description, seconds=16)


def tiktok_host(name: str) -> bool:
    return name == "tiktok.com" or name.endswith(".tiktok.com")


def report_host_diagnostic(phone: Phone, browser: Browser) -> None:
    nodes = phone.nodes()
    known_errors = ("Address Not Found", "Secure Connection Failed", "Unable to connect", "The connection was reset")
    error_page = phone.find(nodes, known_errors, {browser.package}) is not None or any(
        node.get("package") == browser.package and re.fullmatch(r"(?:NET::)?ERR_[A-Z_]+", node.get("text", "").strip())
        for node in nodes
    )
    structure = []
    for node in nodes:
        if node.get("package") != browser.package:
            continue
        resource = node.get("resource-id", "").removeprefix(f"{browser.package}:id/")
        if not re.fullmatch(r"[A-Za-z0-9_]*(?:toolbar|address|url)[A-Za-z0-9_]*", resource):
            continue
        class_name = node.get("class", "").rsplit(".", 1)[-1]
        if not class_name.isalnum():
            class_name = "unknown"
        text = node.get("text", "")
        description = node.get("content-desc", "")
        structure.append(f"{resource}/{class_name}:focused={node.get('focused') == 'true'},"
                         f"text={bool(text)},description={bool(description)},"
                         f"TikTokText={'tiktok.com' in text.casefold()},"
                         f"TikTokDescription={'tiktok.com' in description.casefold()}")
    known_address = any(node.get("resource-id") == browser.address_id for node in nodes)
    address_host = host(nodes, browser)
    address_state = (
        "TikTok" if tiktok_host(address_host) else
        "control" if address_host == "127.0.0.1" else
        "other" if address_host else "missing"
    )
    control_visible = phone.find(nodes, (ARTICLE,), {browser.package}) is not None
    print(f"{browser.name.upper()} STRUCTURE | {', '.join(sorted(set(structure))) or 'no candidate toolbar nodes'}; "
          f"supported address ID present={known_address}; address state={address_state}; "
          f"control article visible={control_visible}; browser error page={error_page}.", flush=True)


def click_tiktok(phone: Phone, page: TestPage, link) -> None:
    opens = page.tiktok_opens
    phone.tap(link)
    deadline = time.monotonic() + 8
    while page.tiktok_opens == opens and time.monotonic() < deadline:
        time.sleep(0.1)
    if page.tiktok_opens == opens:
        raise VerificationError("The control article did not confirm activation of the actual TikTok link")


def enable_service(phone: Phone, enabled_services: str) -> None:
    services = [entry for entry in enabled_services.split(":") if entry and entry != "null" and not entry.startswith(PACKAGE + "/")]
    secure_setting(phone, "enabled_accessibility_services", ":".join([*services, f"{PACKAGE}/{SERVICE}"]))
    secure_setting(phone, "accessibility_enabled", "1")
    wait_for_service(phone)


def wait_for_service(phone: Phone) -> None:
    deadline = time.monotonic() + 15
    while not service_bound(phone):
        if time.monotonic() >= deadline:
            raise VerificationError("Stillpoint did not bind after ADB test setup")
        time.sleep(0.4)


def wait_tiktok_block(phone: Phone, browser: Browser, page: TestPage, article_views: int,
                      context: str, description: str, *, already_on_tiktok: bool = False) -> None:
    # Android's shell UIAutomator dump temporarily suppresses other Accessibility
    # services. Observe the window manager and page callbacks before taking a dump.
    deadline = time.monotonic() + 12
    saw_overlay = False
    while time.monotonic() < deadline and page.article_views == article_views:
        saw_overlay = saw_overlay or stillpoint_overlay_visible(phone)
        time.sleep(0.2)

    nodes = phone.nodes()
    address_host = host(nodes, browser)
    article_visible = address_host == "127.0.0.1" and phone.find(nodes, (ARTICLE,), {browser.package}) is not None
    if article_visible and (already_on_tiktok or page.article_views > article_views):
        blocked = "automatic return to the control article"
    elif saw_overlay:
        blocked = "a Stillpoint Accessibility overlay"
    else:
        raise VerificationError(f"No Stillpoint overlay or confirmed return; TikTok hostname at end: {tiktok_host(address_host)}, "
                                f"control article visible: {article_visible}, page shown again: {page.article_views > article_views}")

    if not article_visible:
        phone.shell("input", "keyevent", "KEYCODE_BACK")
        phone.wait_label((ARTICLE,), {browser.package})
        blocked += " followed by a successful manual Back"
    print(f"{context} | Pass. {description} triggered {blocked} with Stillpoint enabled.", flush=True)


def test_routes(phone: Phone, browser: Browser, page: TestPage, enabled_services: str) -> bool:
    wait_browser_article(phone, browser, page)
    failed = False
    control_reached = False
    try:
        click_tiktok(phone, page, phone.wait_label((TIKTOK_LINK,), {browser.package}))
        reached = wait_host(phone, browser, tiktok_host, "the actual TikTok hostname with Stillpoint disabled")
    except VerificationError as error:
        failed = True
        print(f"TIKTOK CONTROL | Unverified. {error}", flush=True)
        report_host_diagnostic(phone, browser)
    else:
        control_reached = True
        print(f"TIKTOK CONTROL | Pass. {browser.name} exposed {reached} with Stillpoint disabled; playback was not measured.", flush=True)

    article_views = page.article_views
    enable_service(phone, enabled_services)
    if control_reached:
        try:
            wait_tiktok_block(phone, browser, page, article_views, "TIKTOK WARM BLOCK",
                              "Enabling Stillpoint on the open TikTok page", already_on_tiktok=True)
        except VerificationError as error:
            failed = True
            print(f"TIKTOK WARM BLOCK | Unverified. {error}", flush=True)
            report_host_diagnostic(phone, browser)

    wait_browser_article(phone, browser, page)
    link = phone.wait_label((TIKTOK_LINK,), {browser.package})
    if control_reached:
        try:
            wait_for_service(phone)
            article_views = page.article_views
            click_tiktok(phone, page, link)
            wait_tiktok_block(phone, browser, page, article_views, "TIKTOK BLOCK", "The actual public link")
        except VerificationError as error:
            failed = True
            print(f"TIKTOK BLOCK | Unverified. {error}", flush=True)
            report_host_diagnostic(phone, browser)
    else:
        print("TIKTOK BLOCK | Unverified. The control run did not expose the official hostname.", flush=True)

    try:
        wait_browser_article(phone, browser, page)
        phone.wait_label((TIKTOK_LINK, SEARCH_LINK, LOOKALIKE_LINK), {browser.package})
    except VerificationError as error:
        failed = True
        print(f"UNRELATED ARTICLE | Unverified. {error}", flush=True)
    else:
        print("UNRELATED ARTICLE | Pass. The active non-TikTok article containing the word TikTok remained usable.", flush=True)

    try:
        open_url(phone, browser, SEARCH_URL)
        search_host = wait_host(phone, browser, lambda name: name == "duckduckgo.com" or name.endswith(".duckduckgo.com"),
                                "the search engine hostname after submitting a TikTok query")
    except VerificationError as error:
        failed = True
        print(f"SEARCH | Unverified. {error}", flush=True)
    else:
        print(f"SEARCH | Pass. {browser.name} retained {search_host} after the TikTok query; result content was not asserted.", flush=True)

    try:
        open_url(phone, browser, page.lookalike_url)
        wait_host(phone, browser, lambda name: name == page.lookalike_host, "the lookalike hostname")
        if not page.lookalike_opened:
            raise VerificationError(f"{browser.name} retained the lookalike address, but the local lookalike endpoint did not load")
    except VerificationError as error:
        failed = True
        print(f"LOOKALIKE | Unverified. {error}", flush=True)
    else:
        print("LOOKALIKE | Pass. The non-TikTok lookalike hostname remained open and loaded the test page.", flush=True)
    return failed


def test_download(phone: Phone, browser: Browser, page: TestPage, name: str, expected_sha256: str) -> None:
    path = f"/sdcard/Download/{name}"
    if phone.shell("ls", "-d", path, required=False).strip() == path:
        raise VerificationError("The guest download filename already exists")
    open_url(phone, browser, page.download_url)
    deadline = time.monotonic() + 50
    accepted = False
    try:
        while time.monotonic() < deadline:
            if page.download_error:
                raise VerificationError(page.download_error)
            digest = phone.shell("sha256sum", path, required=False).split()
            if digest and digest[0].casefold() == expected_sha256.casefold() and page.download_sent:
                print(f"PRIVATE DOWNLOAD | Pass. Logged-out {browser.name} followed the host-authenticated GitHub CDN redirect and saved a fresh APK matching SHA-256 {expected_sha256}.", flush=True)
                return
            if not accepted:
                button = phone.find(phone.nodes(), ("Download", "Download anyway", "Keep"), {browser.package})
                if button is not None:
                    phone.tap(button)
                    accepted = True
            time.sleep(1)
        raise VerificationError(f"{browser.name} did not save a fresh private APK with the expected SHA-256")
    finally:
        phone.shell("rm", "-f", path, required=False)


def verify(apk: Path | None, browser: Browser, asset_id: str | None, digest: str | None, download_name: str) -> int:
    token = os.environ.pop("GH_TOKEN", None)
    if browser == FIREFOX:
        if apk is None or not apk.is_file():
            raise VerificationError("The official Firefox APK was unavailable")
        with apk.open("rb") as stream:
            if file_digest(stream, "sha256").hexdigest() != APK_SHA256:
                raise VerificationError("The official Firefox APK had an unexpected SHA-256")
    phone = Phone()
    if not phone.package_state()[1]:
        raise VerificationError("A debug Stillpoint build must be installed")
    if browser == FIREFOX:
        if "Success" not in phone.command("install", "-r", str(apk), timeout=160):
            raise VerificationError("ADB did not finish installing Firefox successfully")
    else:
        packages = phone.shell("pm", "list", "packages", "-s", browser.package).splitlines()
        installed = phone.shell("pm", "path", browser.package, required=False)
        if f"package:{browser.package}" not in {line.strip() for line in packages}:
            raise VerificationError("Android did not list Chrome as a system package on the Play test image")
        if not any(line.startswith("package:") for line in installed.splitlines()):
            raise VerificationError("Android listed system Chrome but did not expose an installed APK for the test user")
    package = phone.shell("dumpsys", "package", browser.package)
    match = re.search(r"\bversionName=([0-9]+(?:\.[0-9]+)+)\s*$", package, re.MULTILINE)
    if match is None:
        raise VerificationError(f"Installed {browser.name} did not report a version")
    version = match.group(1)
    if browser == FIREFOX and version != "161.0":
        raise VerificationError("Installed Firefox did not report version 161.0")
    source = "installed via ADB from Mozilla" if browser == FIREFOX else "bundled with Android Play image"
    print(f"DEVICE | Android {phone.shell('getprop', 'ro.build.version.release').strip()} | "
          f"API {phone.shell('getprop', 'ro.build.version.sdk').strip()} | {browser.name} {version} {source}", flush=True)
    services = phone.shell("settings", "get", "secure", "enabled_accessibility_services").strip()
    accessibility = phone.shell("settings", "get", "secure", "accessibility_enabled").strip()
    failed = False
    try:
        secure_setting(phone, "enabled_accessibility_services", "null")
        secure_setting(phone, "accessibility_enabled", "0")
        with test_page(phone, asset_id, token) as page:
            try:
                failed = test_routes(phone, browser, page, services)
            except VerificationError as error:
                failed = True
                print(f"BROWSER ROUTES | Unverified beyond reported stages. {error}", flush=True)
            if asset_id is not None and digest is not None:
                try:
                    test_download(phone, browser, page, download_name, digest)
                except VerificationError as error:
                    failed = True
                    print(f"PRIVATE DOWNLOAD | Unverified. {error}", flush=True)
    finally:
        secure_setting(phone, "enabled_accessibility_services", services)
        secure_setting(phone, "accessibility_enabled", accessibility)
    return int(failed)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("firefox_apk", type=Path, nargs="?")
    parser.add_argument("--preinstalled-chrome", action="store_true")
    parser.add_argument("--private-asset-id")
    parser.add_argument("--download-sha256")
    parser.add_argument("--download-name", default=DOWNLOAD_NAME)
    arguments = parser.parse_args()
    if arguments.preinstalled_chrome == (arguments.firefox_apk is not None):
        parser.error("Provide the official Firefox APK or choose --preinstalled-chrome")
    if arguments.private_asset_id or arguments.download_sha256:
        if not re.fullmatch(r"[1-9][0-9]*", arguments.private_asset_id or "") or not re.fullmatch(r"[a-fA-F0-9]{64}", arguments.download_sha256 or ""):
            parser.error("Optional private download needs a numeric release asset ID and a full APK SHA-256")
        if not re.fullmatch(r"stillpoint-[0-9]+\.[0-9]+\.[0-9]+\.apk", arguments.download_name):
            parser.error("Expected a versioned Stillpoint APK download name")
    try:
        browser = CHROME if arguments.preinstalled_chrome else FIREFOX
        return verify(arguments.firefox_apk, browser, arguments.private_asset_id, arguments.download_sha256,
                      arguments.download_name)
    except (VerificationError, OSError) as error:
        print(f"BROWSER QA | Unverified. {error}", flush=True)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
