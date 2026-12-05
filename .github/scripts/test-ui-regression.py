"""Exercise the redesigned V1 chat, drawer and settings on the signed offline CI fixture."""
import pathlib
import re
import runpy
import time
import xml.etree.ElementTree as ET

helpers = runpy.run_path(str(pathlib.Path(__file__).with_name("test-live-update.py")))
shell, tap, package = helpers["shell"], helpers["tap"], helpers["PACKAGE"]


def verify_drawer():
    tap("Open navigation menu", 20, "content-desc")
    tap("Settings", 20, click=False)
    size = shell("wm", "size")
    match = re.findall(r"(?:Physical|Override) size: (\d+)x(\d+)", size)
    assert match, "Cannot establish emulator display width"
    width = int(match[-1][0])
    deadline = time.monotonic() + 20
    while time.monotonic() < deadline:
        shell("uiautomator", "dump", "/sdcard/gexor-drawer.xml")
        root = ET.fromstring(shell("cat", "/sdcard/gexor-drawer.xml"))
        nodes = [n for n in root.iter("node") if "Navigation drawer" in n.get("content-desc", "")]
        for node in nodes:
            left, top, right, bottom = map(int, re.findall(r"\d+", node.get("bounds", "")))
            if abs((right - left) * 4 - width * 3) <= 4:
                print(f"Drawer measured {right-left}px of {width}px (75%).")
                return
        time.sleep(1)
    raise AssertionError("75% drawer bounds not verified")


def verify_redesign():
    # The signed upgrade test leaves the device offline and uses only synthetic data.
    shell("am", "force-stop", package)
    shell("am", "start", "-W", "-n", package + "/.MainActivity")
    tap("How can I help you?", 20, click=False)
    verify_drawer()
    tap("Chat history", 20)
    tap("Migration-fixture-148", 20, click=False)
    tap("Search all chats", 20)
    shell("input", "text", "Migration")
    tap("Migration-fixture-148", 20)
    tap("Reply details", 20, "content-desc")
    tap("Context details", 20, click=False)
    shell("input", "keyevent", "4")
    tap("New chat", 20, "content-desc")
    tap("How can I help you?", 20, click=False)
    tap("Open navigation menu", 20, "content-desc")
    tap("Settings", 20)
    tap("About GEXOR", 20)
    tap("Version " + pathlib.Path("VERSION").read_text().strip(), 20, click=False)
    try:
        tap("HASAN TECH STUDIO", 5, click=False)
    except AssertionError:
        shell("input", "swipe", "160", "400", "160", "160", "300")
        tap("HASAN TECH STUDIO", 20, click=False)
    tap("Back to settings", 20, "content-desc")
    tap("Appearance", 20)
    tap("Choose a theme", 20, click=False)
    tap("Back to settings", 20, "content-desc")
    tap("Back to chat", 20, "content-desc")
    tap("Ask anything…", 20)
    shell("input", "text", "QA-draft")
    shell("input", "keyevent", "4")
    tap("Open navigation menu", 20, "content-desc")
    tap("AI integration", 20)
    tap("Back to chat", 20, "content-desc")
    tap("QA-draft", 20, click=False)
    tap("Send", 20, "content-desc")
    tap("Retry response", 20, "content-desc", click=False)
    tap("Copy response", 20, "content-desc", click=False)
    tap("Retry response", 20, "content-desc")
    tap("Retry response", 20, "content-desc", click=False)
    tap("New chat", 20, "content-desc")
    tap("How can I help you?", 20, click=False)
    shell("am", "force-stop", package)
    shell("am", "start", "-W", "-n", package + "/.MainActivity")
    tap("How can I help you?", 20, click=False)
    tap("Open navigation menu", 20, "content-desc")
    tap("Chat history", 20)
    tap("QA-draft", 20)
    tap("Reply details", 20, "content-desc")
    tap("Gemini API calls", 20, click=False)
    shell("input", "keyevent", "4")
    shell("am", "force-stop", package)
    shell("am", "start", "-W", "-n", package + "/.MainActivity")
    tap("QA-draft", 20, click=False)
    tap("Retry response", 20, "content-desc", click=False)
    print("Drawer, settings, retry, direct New chat, saved history, reply details and cold restore passed.")


if __name__ == "__main__":
    verify_redesign()
