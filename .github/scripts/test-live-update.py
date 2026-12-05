"""Exercise the signed public release from the updater on the Android 11 CI emulator."""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PACKAGE = "com.gexor.runtime"


def shell(*args):
    return subprocess.check_output(["adb", "shell", *args], text=True)


def tap(label, timeout, attribute="text", click=True):
    deadline = time.monotonic() + timeout
    root = ET.Element("hierarchy")
    while time.monotonic() < deadline:
        shell("uiautomator", "dump", "/sdcard/update-ui.xml")
        try:
            root = ET.fromstring(shell("cat", "/sdcard/update-ui.xml"))
        except ET.ParseError:
            continue
        for node in root.iter("node"):
            if node.get(attribute, "").casefold() not in label.casefold().split("|"):
                continue
            if click:
                left, top, right, bottom = map(int, re.findall(r"\d+", node.get("bounds", "")))
                shell("input", "tap", str((left + right) // 2), str((top + bottom) // 2))
            return
        time.sleep(1)
    raise AssertionError("Timed out waiting for " + label + ". Visible labels: " +
                         repr([n.get("text") for n in root.iter("node") if n.get("text")]))


def open_settings_page(old_label, new_label):
    tap("Open navigation menu", 20, "content-desc")
    try:
        tap(old_label, 5)
    except AssertionError:
        tap("Settings", 20)
        tap(new_label, 20)


def test_live_update():
    shell("appops", "set", PACKAGE, "REQUEST_INSTALL_PACKAGES", "allow")
    shell("am", "start", "-W", "-n", PACKAGE + "/.MainActivity")
    try:
        tap("Update available · Update now", 45)
    except AssertionError:
        # A failed automatic request remains visible in Settings; exercise the real manual retry.
        tap("Open navigation menu", 20, "content-desc")
        tap("Settings", 20)
        try:
            tap("App updates", 5)
        except AssertionError:
            pass  # Older published releases expose update controls directly.
        tap("Check for updates", 30)
        try:
            tap("Update now", 90)
        except AssertionError:
            print(shell("logcat", "-d", "-s", "GEXOR-Update:W", "*:S"))
            raise
    # AOSP labels the final confirmation Install even when replacing an existing application.
    try:
        tap("Install|Update", 100)
    except AssertionError:
        print(shell("logcat", "-d", "-s", "GEXOR-Update:W", "*:S"))
        raise
    for attempt in range(30):
        if "versionCode=" + sys.argv[1] + " " in shell("dumpsys", "package", PACKAGE):
            print("In-app download and Android installation verified for build", sys.argv[1])
            break
        time.sleep(1)
    else:
        raise AssertionError("Android did not install the expected release")
    # PackageManager can report the new version before the installer closes its success dialog.
    # Dismiss it explicitly before the next script attempts to interact with GEXOR.
    tap("Done", 30)
    shell("am", "force-stop", PACKAGE)
    shell("am", "start", "-W", "-n", PACKAGE + "/.MainActivity")

def hide_keyboard_if_shown():
    # Back navigates away from Settings when an IME is not actually open.
    state = shell("dumpsys", "input_method")
    if re.search(r"\b(?:mInputShown|mIsInputViewShown)=true\b", state):
        shell("input", "keyevent", "4")


def seed_upgrade_settings():
    shell("svc", "wifi", "disable")
    shell("svc", "data", "disable")
    shell("am", "start", "-W", "-n", PACKAGE + "/.MainActivity")
    open_settings_page("Appearance", "Appearance")
    tap("Dark", 20)
    open_settings_page("Test report", "Diagnostics")
    # Build 148 labels the secure editor by content description, separately
    # from its visible caption. Tapping the caption does not focus the editor.
    try:
        tap("GitHub token", 8, "content-desc")
    except AssertionError:
        shell("input", "swipe", "160", "500", "160", "220", "350")
        tap("GitHub token", 20, "content-desc")
    shell("input", "text", "gexor-instrumentation-only")
    hide_keyboard_if_shown()
    tap("Enable automatic sync", 25)
    tap("Disconnect", 25, click=False)
    tap("Open navigation menu", 20, "content-desc")
    tap("AI integration", 20)
    tap("Gemini API key", 25, "content-desc")
    shell("input", "text", "gexor-gemini-instrumentation-only")
    hide_keyboard_if_shown()
    tap("Save key", 25)
    tap("Saved on device · Unverified", 25, click=False)

def seed_history():
    tap("Open navigation menu", 20, "content-desc")
    tap("Chat", 20)
    tap("Ask anything…", 20)
    shell("input", "text", "Migration-fixture-148")
    tap("Send", 20, "content-desc")
    tap("Copy response", 25, "content-desc", click=False)
    tap("New chat", 20, "content-desc")
    tap("How can I help you?", 20, click=False)


def verify_saved_credentials():
    # Network remains disabled. Never send fixture tokens to GitHub.
    shell("am", "force-stop", PACKAGE)
    shell("am", "start", "-W", "-n", PACKAGE + "/.MainActivity")
    open_settings_page("Test report", "Diagnostics")
    tap("GitHub token saved on device · Sync enabled", 25, click=False)
    tap("Retry saved connection", 25, click=False)
    tap("Open navigation menu", 20, "content-desc")
    tap("AI integration", 20)
    tap("Saved on device · Unverified", 25, click=False)
    print("Both encrypted credentials are readable after signed upgrade and cold restart.")

if __name__ == "__main__":
    if sys.argv[1] == "seed":
        seed_upgrade_settings()
    elif sys.argv[1] == "seed-history":
        seed_history()
    elif sys.argv[1] == "verify":
        verify_saved_credentials()
    else:
        test_live_update()
