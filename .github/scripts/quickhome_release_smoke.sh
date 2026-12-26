#!/usr/bin/env bash
# Exercise the R8/resource-shrunk APK on the same disposable emulator as the debug suite.
set -euo pipefail

[[ "$(adb -e shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
signed="$RUNNER_TEMP/quickhome-emulator-release.apk"
signer="$ANDROID_HOME/build-tools/34.0.0/apksigner"
keystore="$RUNNER_TEMP/quickhome-emulator.jks"
keytool -genkeypair -keystore "$keystore" -storepass android -keypass android \
  -alias androiddebugkey -dname 'CN=Quick Home emulator' -keyalg RSA -validity 2
"$signer" sign --ks "$keystore" --ks-key-alias androiddebugkey \
  --ks-pass pass:android --key-pass pass:android --out "$signed" \
  app/build/outputs/apk/release/app-release-unsigned.apk
"$signer" verify "$signed"
adb -e uninstall dev.quickhome
adb -e logcat -b crash -c
adb -e install "$signed"
adb -e shell cmd package set-home-activity dev.quickhome/.MainActivity
adb -e shell input keyevent KEYCODE_HOME

PYTHONPATH=.github/scripts python3 - <<'PY'
import time
import xml.etree.ElementTree as ET
from quickhome_smoke import EVIDENCE, PACKAGE, adb, hierarchy, screenshots, shell, tap, wait_for

def dock():
    tree = hierarchy()
    nodes = [n for n in tree.iter("node") if n.get("package") == PACKAGE]
    labels = {value for n in nodes for value in (n.get("text"), n.get("content-desc"))}
    if {"All apps", "Quick actions", "Search"} <= labels:
        return tree
    welcome = next((n for n in nodes if n.get("text") == "Got it"), None)
    if welcome is not None:
        tap(welcome)
    return None

try:
    wait_for(dock, "Optimized Home did not show the dock", timeout=30)
    pid = shell("pidof", PACKAGE)
    time.sleep(5)
    tree = dock()
    assert pid and shell("pidof", PACKAGE) == pid, "Optimized Home restarted"
    assert tree is not None, "Optimized Home lost its dock after launch"
    ET.ElementTree(tree).write(EVIDENCE / "optimized-home.xml", encoding="utf-8")
    screenshots("optimized-home")
finally:
    crash = adb("logcat", "-b", "crash", "-d")
    (EVIDENCE / "optimized-crash.txt").write_bytes(crash)
    if b"Process: dev.quickhome," in crash or b">>> dev.quickhome <<<" in crash:
        raise AssertionError("Optimized Home crashed. See optimized-crash.txt")
print("Optimized Quick Home kept all three dock buttons visible across the startup check.")
PY
