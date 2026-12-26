"""Drive the installed launcher through its visible UI on a fresh disposable Android emulator."""

import json
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET


PACKAGE = "dev.quickhome"
HOME = PACKAGE + "/.MainActivity"
EVIDENCE = Path("smoke-evidence")


def adb(*args, data=None):
    return subprocess.run(["adb", "-e", *args], input=data, check=True,
                          capture_output=True, timeout=45).stdout


def shell(*args):
    return adb("shell", *args).decode(errors="replace").strip()


def screenshots(name):
    (EVIDENCE / (name + ".png")).write_bytes(adb("exec-out", "screencap", "-p"))


def hierarchy():
    destination = "/data/local/tmp/quickhome-smoke.xml"
    # Android returns success with no file while the first window is attaching.
    # Only read a fresh dump after UI Automator confirms it wrote that window.
    for _ in range(5):
        message = shell("uiautomator", "dump", destination)
        if "dumped to" in message.casefold():
            payload = adb("exec-out", "cat", destination)
            if payload.lstrip().startswith(b"<"):
                return ET.fromstring(payload)
            message = payload[:160].decode(errors="replace")
        time.sleep(0.6)
    raise RuntimeError("UI Automator could not capture a window: " + message)


def wait_for(check, message, timeout=15):
    end = time.monotonic() + timeout
    while time.monotonic() < end:
        result = check()
        if result is not None and result is not False:
            return result
        time.sleep(0.4)
    raise AssertionError(message)


def find_label(text):
    for node in hierarchy().iter("node"):
        if node.get("text") == text or node.get("content-desc") == text:
            return node
    return None


def label(text):
    return wait_for(lambda: find_label(text), "Missing UI label: " + text)


def tap(node):
    left, top, right, bottom = map(int, re.findall(r"\d+", node.attrib["bounds"]))
    shell("input", "tap", str((left + right) // 2), str((top + bottom) // 2))


def tap_label(text):
    tap(label(text))


def foreground(package):
    def is_front():
        stack = shell("dumpsys", "activity", "activities")
        return bool(re.search(r"(?:topResumedActivity|mResumedActivity)[^\n]*\s" +
                              re.escape(package) + r"/", stack))
    wait_for(is_front, "Activity failed to reach the foreground: " + package)


def go_home():
    shell("input", "keyevent", "KEYCODE_HOME")
    foreground(PACKAGE)
    label("All apps")


def seed_favorite():
    component = shell("cmd", "package", "resolve-activity", "--brief",
                      "-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER",
                      "-p", "com.android.settings").splitlines()[-1]
    app, activity = component.split("/")
    assert app == "com.android.settings", component
    if activity.startswith("."):
        activity = app + activity
    prefs = ET.Element("map")
    ET.SubElement(prefs, "string", name="state").text = json.dumps({
        "version": 1, "active": 0, "profiles": [{"name": "Home", "ids": [app + "/" + activity]}],
        "homeView": "favorites", "accent": "#506d3e"
    })
    shell("run-as", PACKAGE, "mkdir", "-p", "shared_prefs")
    adb("exec-in", "run-as", PACKAGE, "tee", "shared_prefs/quickhome.xml", data=ET.tostring(prefs))


def exercise_widget(width, height):
    for fraction in (0.20, 0.12, 0.30):
        x, y = str(width // 2), str(int(height * fraction))
        shell("input", "swipe", x, y, x, y, "950")
        menu = find_label("Add widget")
        if menu is not None:
            tap(menu)
            break
        shell("input", "keyevent", "KEYCODE_BACK")
    else:
        raise AssertionError("Home wallpaper did not open the Add widget menu")
    for _ in range(12):
        provider = find_label("Clock and date")
        if provider is not None:
            tap(provider)
            break
        shell("input", "swipe", str(width // 2), str(int(height * 0.8)),
              str(width // 2), str(int(height * 0.3)), "350")
    else:
        raise AssertionError("The widget picker did not list Clock and date")

    def bound():
        # The installed clock is also listed under Providers. Require a widget instance
        # that links our host to this provider in the Widgets section.
        dump = shell("dumpsys", "appwidget")
        block = re.search(r"(?ms)^\s*Widgets:\s*\n(.*?)(?=^\s*(?:Hosts|Providers|Grants):|\Z)", dump)
        if not block:
            return False
        for widget in re.split(r"(?m)^\s*\[\d+\]\s+id=", block[1]):
            if re.search(r"host=.*" + re.escape(PACKAGE), widget) and re.search(
                r"provider=.*dev\.victorialauncher\.widget\.ClockWidgetProvider", widget
            ):
                return True
        return False

    def bind_or_consent():
        if bound():
            return True
        # The activity may take another frame to display the system consent dialog.
        return next((n for n in hierarchy().iter("node")
                     if n.get("resource-id") == "android:id/button1" or
                     n.get("text", "").casefold() in ("create", "allow")), None)

    consent = wait_for(bind_or_consent, "Android did not offer widget binding")
    if consent is not True:
        tap(consent)
    wait_for(bound, "Android did not bind the clock widget to Quick Home")
    label("All apps")
    wait_for(lambda: next((n for n in hierarchy().iter("node")
                          if n.get("resource-id", "").endswith(":id/widget_time")), None),
             "The bound clock did not appear on Home")
    screenshots("clock-widget")
    print("Android bound a clock widget to Quick Home.", flush=True)


def main():
    if shell("getprop", "ro.kernel.qemu") != "1":
        raise RuntimeError("Use a fresh Android emulator.")
    if shell("pm", "list", "packages", PACKAGE):
        raise RuntimeError("Use a fresh emulator with Quick Home absent.")
    EVIDENCE.mkdir(exist_ok=True)
    adb("install", "app/build/outputs/apk/debug/app-debug.apk")
    seed_favorite()
    shell("cmd", "package", "set-home-activity", HOME)
    start = shell("am", "start", "-W", "-a", "android.intent.action.MAIN", "-c",
                  "android.intent.category.HOME", "-n", HOME)
    (EVIDENCE / "initial-home-launch.txt").write_text(start + "\n", encoding="utf-8")
    assert "Status: ok" in start, start
    foreground(PACKAGE)
    wait_for(lambda: next((node for node in hierarchy().iter("node")
                          if node.get("text") in ("All apps", "Got it")), None),
             "Home failed to compose its first screen")
    welcome = find_label("Got it")
    if welcome is not None:
        tap(welcome)
    label("Settings")
    screenshots("migrated-home")
    tap_label("Settings")
    foreground("com.android.settings")
    go_home()
    print("The legacy HOME component and migrated favorite both launched.", flush=True)

    tap_label("All apps")
    # The list includes Calendar or Settings on the API 35 Google APIs image.
    wait_for(lambda: next((n for n in hierarchy().iter("node")
                          if n.get("text") in ("Calendar", "Calculator", "Camera", "Contacts")), None),
             "All apps did not open the installed app list")
    go_home()
    tap_label("Quick actions")
    tap_label("Bluetooth")
    foreground("com.android.settings")
    go_home()
    tap_label("Search")
    field = wait_for(lambda: next((n for n in hierarchy().iter("node")
                                  if n.get("class") == "android.widget.EditText"), None),
                     "The Search dock button did not open an editable field")
    tap(field)
    shell("input", "text", "Setti")
    match = label("Settings")
    screenshots("app-search")
    tap(match)
    foreground("com.android.settings")
    go_home()
    print("All apps, Quick actions, and Search opened. A search result launched.", flush=True)
    size = re.findall(r"(\d+)x(\d+)", shell("wm", "size"))[-1]
    exercise_widget(*map(int, size))


if __name__ == "__main__":
    try:
        main()
    finally:
        if EVIDENCE.is_dir():
            captures = {
                "last_crash.txt": ["shell", "run-as", PACKAGE, "cat", "files/last_crash.txt"],
                "crash-buffer.txt": ["logcat", "-b", "crash", "-d"],
                "exit-info.txt": ["shell", "dumpsys", "activity", "exit-info", PACKAGE],
            }
            for name, args in captures.items():
                result = subprocess.run(["adb", "-e", *args], capture_output=True, timeout=30)
                (EVIDENCE / name).write_bytes(result.stdout + result.stderr)
                if name == "last_crash.txt" and result.returncode == 0:
                    print(result.stdout.decode(errors="replace"), flush=True)
            # Keep failure evidence even if UI Automator cannot read the last window.
            try:
                screenshots("last-screen")
                ET.ElementTree(hierarchy()).write(EVIDENCE / "last-window.xml", encoding="utf-8")
            finally:
                (EVIDENCE / "logcat.txt").write_bytes(adb("logcat", "-d", "-t", "1200"))
