"""Exercise the signed public release from the updater on the Android 11 CI emulator."""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PACKAGE = "com.gexor.runtime"


def shell(*args):
    return subprocess.check_output(["adb", "shell", *args], text=True)


def tap(label, timeout):
    deadline = time.monotonic() + timeout
    root = ET.Element("hierarchy")
    while time.monotonic() < deadline:
        shell("uiautomator", "dump", "/sdcard/update-ui.xml")
        try:
            root = ET.fromstring(shell("cat", "/sdcard/update-ui.xml"))
        except ET.ParseError:
            continue
        for node in root.iter("node"):
            if node.get("text", "").casefold() not in label.casefold().split("|"):
                continue
            left, top, right, bottom = map(int, re.findall(r"\d+", node.get("bounds", "")))
            shell("input", "tap", str((left + right) // 2), str((top + bottom) // 2))
            return
        time.sleep(1)
    raise AssertionError("Timed out waiting for " + label + ". Visible labels: " +
                         repr([n.get("text") for n in root.iter("node") if n.get("text")]))


shell("appops", "set", PACKAGE, "REQUEST_INSTALL_PACKAGES", "allow")
shell("am", "start", "-W", "-n", PACKAGE + "/.MainActivity")
tap("Update available · Update now", 80)
# AOSP labels the final confirmation Install even when replacing an existing application.
tap("Install|Update", 100)
for attempt in range(30):
    if "versionCode=" + sys.argv[1] + " " in shell("dumpsys", "package", PACKAGE):
        print("In-app download and Android installation verified for build", sys.argv[1])
        break
    time.sleep(1)
else:
    raise AssertionError("Android did not install the expected release")
