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
    # Exercise state transitions using the same signed Android 11 fixture.
    tap("Open navigation menu", 20, "content-desc")
    tap("Temporary chat", 20)
    tap("Temporary chat · Not saved or recalled", 20, click=False)
    tap("Ask anything…", 20)
    shell("input", "text", "QA-temporary-only")
    shell("input", "keyevent", "4")
    tap("Send", 20, "content-desc")
    tap("Retry response", 20, "content-desc", click=False)
    tap("New chat", 20, "content-desc")
    tap("How can I help you?", 20, click=False)
    tap("Open navigation menu", 20, "content-desc")
    tap("Chat history", 20)
    tap("Search all chats", 20)
    shell("input", "text", "QA-temporary-only")
    tap("No matching saved messages", 20, click=False)
    # Clear the search with the standard text-selection key sequence.
    tap("QA-temporary-only", 20)
    shell("input", "keyevent", "KEYCODE_MOVE_END")
    for _ in "QA-temporary-only":
        shell("input", "keyevent", "KEYCODE_DEL")
    shell("input", "keyevent", "4")
    tap("Active", 20, click=False)
    options = "Chat options · QA-draft"
    tap(options, 20, "content-desc")
    tap("Pin", 20)
    tap("Pinned", 20, click=False)
    tap(options, 20, "content-desc")
    tap("Archive", 20)
    tap("Active", 20)
    tap("Archived", 20, click=False)
    tap(options, 20, "content-desc")
    tap("Unarchive", 20)
    tap("Archived", 20)
    tap(options, 20, "content-desc")
    tap("Unpin", 20)
    tap("History settings", 20)
    def recall_checked():
        shell("uiautomator", "dump", "/sdcard/gexor-recall.xml")
        root = ET.fromstring(shell("cat", "/sdcard/gexor-recall.xml"))
        nodes = [n for n in root.iter("node") if n.get("content-desc") == "Automatic history recall switch"]
        assert len(nodes) == 1 and nodes[0].get("checkable") == "true", "Recall switch not exposed"
        return nodes[0].get("checked")
    before = recall_checked()
    tap("Automatic history recall switch", 20, "content-desc")
    assert recall_checked() != before, "Recall setting did not toggle"
    tap("Automatic history recall switch", 20, "content-desc")
    assert recall_checked() == before, "Recall setting did not restore"
    print("Drawer, settings, retry, direct New chat, saved history, reply details, cold restore, temporary chat, pin/archive and recall toggle passed.")


if __name__ == "__main__":
    verify_redesign()
