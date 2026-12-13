"""Exercise an APK generated from the Play AAB on a fresh CI emulator only."""
from pathlib import Path
import re
import subprocess
import time
from xml.etree import ElementTree

PACKAGE = "com.nth.desktop3d"
OUT = Path("play-device")
OUT.mkdir(exist_ok=True)


def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=55)


def shell(*args):
    return adb("shell", *args).decode().strip()


def require(condition, message):
    if not condition:
        raise RuntimeError(message)


def capture(name):
    data = adb("exec-out", "screencap", "-p")
    require(data.startswith(b"\x89PNG"), "No screen capture")
    (OUT / (name + ".png")).write_bytes(data)


def ui():
    shell("uiautomator", "dump", "/sdcard/nth-current.xml")
    data = adb("exec-out", "cat", "/sdcard/nth-current.xml")
    root = ElementTree.fromstring(data)
    (OUT / "latest.xml").write_bytes(data)
    return [v for v in root.iter("node") if v.get("package") == PACKAGE]


def wait_for(test, label):
    end = time.monotonic() + 50
    while time.monotonic() < end:
        try:
            nodes = ui()
            if nodes and test(nodes):
                print("Verified", label, flush=True)
                return nodes
        except (subprocess.CalledProcessError, ElementTree.ParseError):
            pass
        time.sleep(0.6)
    raise RuntimeError("Missing " + label)


def has(nodes, text):
    return any(text.casefold() in n.get("text", "").casefold() for n in nodes)


def tap(nodes, label):
    target = next((v for v in nodes if v.get("text", "").casefold() == label.casefold()
                   and v.get("enabled") == "true" and v.get("clickable") == "true"), None)
    require(target is not None, "Missing control " + label)
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", target.get("bounds")))
    require(x2 > x1 and y2 > y1, "Off-screen control " + label)
    shell("input", "tap", str((x1+x2)//2), str((y1+y2)//2))
    time.sleep(0.6)


def launch():
    status = shell("am", "start", "-W", "-n", PACKAGE + "/.MainActivity")
    require("Status: ok" in status, status)
    time.sleep(2)


def home(nodes):
    return not has(nodes, "Step ") and not has(nodes, "Setup & permissions")


def main():
    require(shell("getprop", "ro.kernel.qemu") == "1", "CI emulator required")
    require(shell("getprop", "ro.build.version.sdk") == "37", "Expected API 37")
    require(PACKAGE not in shell("pm", "list", "packages", PACKAGE), "Clean install required")
    require("Success" in adb("install", "universal.apk").decode(), "Install failed")
    installed = shell("dumpsys", "package", PACKAGE)
    for line in Path("version.properties").read_text().splitlines():
        require(line in installed, "Installed version mismatch " + line)
    require("DEBUGGABLE" not in installed and "TEST_ONLY" not in installed, "Debug or test package")
    shell("wm", "dismiss-keyguard")
    shell("cmd", "window", "user-rotation", "lock", "0")
    launch()
    for index in range(1, 7):
        marker = "Step %d of 6" % index
        nodes = wait_for(lambda ns: has(ns, marker), marker)
        if index in (1, 3, 6):
            capture("setup-%d" % index)
        tap(nodes, "Finish" if index == 6 else "Next")
    wait_for(home, "Home after skipping optional access")
    capture("home-portrait")
    shell("cmd", "window", "user-rotation", "lock", "1")
    time.sleep(3)
    wait_for(home, "Home after rotation")
    capture("home-landscape")
    from struct import unpack
    for orientation in ("portrait", "landscape"):
        width, height = unpack(">II", (OUT / ("home-" + orientation + ".png")).read_bytes()[16:24])
        require((width > height) == (orientation == "landscape"), "Unexpected " + orientation + " orientation")
    shell("cmd", "window", "user-rotation", "lock", "0")
    shell("am", "force-stop", PACKAGE)
    launch()
    wait_for(home, "Home after cold restart")
    capture("home-restart")
    state = shell("dumpsys", "package", PACKAGE)
    for perm in ("ACCESS_COARSE_LOCATION", "READ_CALENDAR"):
        require("android.permission." + perm + ": granted=true" not in state, "Unexpected grant " + perm)
    require(PACKAGE not in shell("settings", "get", "secure", "enabled_accessibility_services"),
            "Unexpected gesture grant")
    require(PACKAGE not in shell("settings", "get", "secure", "enabled_notification_listeners"),
            "Unexpected notification grant")
    print("Release APK derived from the bundle passed clean install, setup, rotation, restart and grant checks.")


if __name__ == "__main__":
    try:
        main()
    except Exception:
        capture("failure")
        raise
