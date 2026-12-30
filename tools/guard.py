#!/usr/bin/env python3
"""Owner-rules guard: fails CI if a standing rule is removed."""
import pathlib
import re
import sys

root = pathlib.Path(".")
manifest = (root / "app/src/main/AndroidManifest.xml").read_text()
java = (root / "app/src/main/java/com/mousa/travel/MainActivity.java").read_text()
gradle = (root / "app/build.gradle").read_text()
fails = []
if "uses-permission" in manifest:
    fails.append("manifest must declare zero permissions")
if "WebView" in java or "android.webkit" in java:
    fails.append("no WebView allowed")
for needle in ("Press back again to exit", "اضغط مرة ثانية للخروج",
               "now - lastBackAt < 2000", "screen != Screen.HOME"):
    if needle not in java:
        fails.append("double-back-to-exit guard missing: " + needle)
if re.search(r"[٠-٩]", java):
    fails.append("Arabic-Indic digits found; Latin digits only")
if "targetSdk 36" not in gradle:
    fails.append("targetSdk must be 36")
if "com.mousa.travel" not in gradle:
    fails.append("applicationId must stay com.mousa.travel")
for needle in ('t("Edit"', 't("Delete"', "confirmDelete", "editItem"):
    if needle not in java:
        fails.append("user items must stay editable/deletable: " + needle)
if fails:
    print("GUARD_FAILED")
    for f in fails:
        print("-", f)
    sys.exit(1)
print("GUARD_OK zero-permissions no-webview double-back latin-digits target36 edit-delete")
