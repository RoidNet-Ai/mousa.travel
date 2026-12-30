#!/usr/bin/env python3
"""Drive the release APK on the emulator: core flow, screenshots, back test."""
import os
import re
import subprocess
import time
import xml.etree.ElementTree as ET

PKG = "com.mousa.travel"
OUT = "captures"
os.makedirs(OUT, exist_ok=True)


def sh(*args, check=False):
    r = subprocess.run(args, capture_output=True, text=True)
    if check and r.returncode != 0:
        raise SystemExit(f"cmd failed {args}: {r.stdout} {r.stderr}")
    return r.stdout.strip()


def adb(*args):
    return sh("adb", *args)


def shot(name):
    time.sleep(1.2)
    adb("shell", "screencap", "-p", f"/sdcard/{name}.png")
    adb("pull", f"/sdcard/{name}.png", f"{OUT}/{name}.png")
    print("SHOT", name, os.path.getsize(f"{OUT}/{name}.png"))


def dump():
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    adb("pull", "/sdcard/ui.xml", f"{OUT}/ui.xml")
    return ET.parse(f"{OUT}/ui.xml").getroot()


def find(text):
    root = dump()
    for node in root.iter("node"):
        if text in (node.get("text") or "") or text in (node.get("content-desc") or ""):
            m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds") or "")
            if m:
                x1, y1, x2, y2 = map(int, m.groups())
                return (x1 + x2) // 2, (y1 + y2) // 2
    return None


def tap_text(text, required=True):
    pos = find(text)
    print("TAP_TEXT", text, pos)
    if pos is None:
        if required:
            raise SystemExit("text not found on screen: " + text)
        return False
    adb("shell", "input", "tap", str(pos[0]), str(pos[1]))
    time.sleep(1.2)
    return True


def swipe_up():
    adb("shell", "input", "swipe", "540", "1800", "540", "700", "450")
    time.sleep(1.0)


def focus():
    out = adb("shell", "dumpsys", "activity", "activities")
    m = re.findall(r"(?:topResumedActivity|ResumedActivity).*", out)
    if m:
        return m[0]
    out = adb("shell", "dumpsys", "window")
    m = re.findall(r"mFocusedApp=.*", out)
    return m[0] if m else out[:200]


def flow(prefix, words):
    # words: choose, city, checklist tab, ready tab, settings tab, home tab,
    #        add hint, add button, gifts text
    shot(prefix + "-01-home")
    tap_text(words["choose"])
    shot(prefix + "-02-type")
    tap_text(words["city"])
    shot(prefix + "-03-list")
    for item in words["check"]:
        tap_text(item, required=False)
    swipe_up()
    shot(prefix + "-04-list2")
    swipe_up(); swipe_up(); swipe_up(); swipe_up()
    shot(prefix + "-05-myitems")
    # Add a custom item if the input is visible; otherwise scroll more.
    for _ in range(4):
        if find(words["addbtn"]):
            break
        swipe_up()
    tap_text(words["hint"], required=False)
    adb("shell", "input", "text", "Gifts")
    time.sleep(0.6)
    adb("shell", "input", "keyevent", "111")  # hide keyboard
    time.sleep(0.6)
    tap_text(words["addbtn"])
    swipe_up(); swipe_up(); swipe_up(); swipe_up(); swipe_up()
    shot(prefix + "-06-added")
    tap_text(words["ready"])
    shot(prefix + "-07-ready")
    tap_text(words["settings"])
    shot(prefix + "-08-settings")
    tap_text(words["home"])


def main():
    print("FOCUS_START", focus())
    en = {"choose": "Choose your trip type", "city": "City trip",
          "ready": "Ready", "settings": "Settings", "home": "Home",
          "hint": "Write a new item", "addbtn": "Add item",
          "check": ["Passport or ID card", "Ticket or booking", "Wallet"]}
    flow("en", en)
    # Switch to Arabic from Settings, then mirror the flow.
    tap_text("Settings")
    tap_text("التبديل إلى العربية")
    tap_text("الرئيسية")
    ar = {"choose": "اختر نوع الرحلة", "city": "رحلة مدينة",
          "ready": "الجاهزية", "settings": "الإعدادات", "home": "الرئيسية",
          "hint": "اكتب غرضًا جديدًا", "addbtn": "إضافة غرض",
          "check": ["جواز السفر أو الهوية", "التذكرة أو الحجز", "المحفظة"]}
    flow("ar", ar)
    # Back to English home for the back-press proof.
    tap_text("الإعدادات")
    tap_text("Switch to English")
    tap_text("Home")
    print("FOCUS_HOME", focus())
    adb("shell", "input", "keyevent", "4")  # first back: warn and stay
    time.sleep(0.8)
    shot("back-first-press")
    f1 = focus()
    print("FOCUS_AFTER_FIRST_BACK", f1)
    assert PKG in f1, "app exited on first back press"
    # Screenshot above takes over 2s, so warn once more then exit within 2s.
    adb("shell", "input", "keyevent", "4")
    time.sleep(0.5)
    adb("shell", "input", "keyevent", "4")  # second back within 2s: exit
    time.sleep(1.5)
    f2 = focus()
    print("FOCUS_AFTER_SECOND_BACK", f2)
    assert PKG not in f2, "app did not exit on second back press"
    print("BACK_TEST_OK first=stay second=exit")
    # Launcher icon proof.
    adb("shell", "input", "keyevent", "3")
    time.sleep(1.2)
    shot("launcher")
    adb("shell", "input", "swipe", "540", "2000", "540", "800", "400")
    time.sleep(1.2)
    shot("app-drawer")
    print("DRAWER_HAS_APP", find("Travel Checklist") is not None)
    # Relaunch proves no crash on second open.
    adb("shell", "monkey", "-p", PKG, "-c", "android.intent.category.LAUNCHER", "1")
    time.sleep(2)
    print("FOCUS_RELAUNCH", focus())
    shot("relaunch")
    log = adb("logcat", "-d", "-t", "400")
    fatal = [l for l in log.splitlines() if "FATAL EXCEPTION" in l and PKG in log]
    print("FATAL_LINES", len([l for l in log.splitlines() if "FATAL EXCEPTION" in l]))


if __name__ == "__main__":
    main()
