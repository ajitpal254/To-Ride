#!/usr/bin/env python3
"""Full test of To-Ride: unit + lint, Firebase rules, payment server, then an emulator UI tour.

    python scripts/full_test.py                  # everything
    python scripts/full_test.py --only device    # any of: unit,rules,server,device
    python scripts/full_test.py --selftest       # checks the script's own UI parsing

The UI tour signs in with TORIDE_TEST_EMAIL / TORIDE_TEST_PASSWORD (never stored). It only reads
from Firebase: forms are submitted with invalid input, so nothing is written to the database.
Screenshots land in build/full-test/<light|dark>/. Standard library only; emulator only.
"""
import argparse
import os
import re
import shlex
import shutil
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PKG = "com.example.registration"
APK = ROOT / "app/build/outputs/apk/debug/app-debug.apk"
OVERLAY = ROOT / "app/src/debug/AndroidManifest.xml"
OUT = ROOT / "build/full-test"
# Screens with no UI route that does not write data first; exported in the test build only.
EXPORTED = ["RateTrip", "ReportTrip", "BikeDetail"]

results = []


def record(name, ok, detail=""):
    results.append((name, ok, detail))
    print(f"[{'PASS' if ok else 'FAIL'}] {name}" + (f": {detail}" if detail else ""), flush=True)


def run(cmd, cwd=ROOT, timeout=900):
    """Runs a command; returns (exit code, combined output). A hang counts as a failure."""
    try:
        p = subprocess.run([str(c) for c in cmd], cwd=cwd, timeout=timeout, stdout=subprocess.PIPE,
                           stderr=subprocess.STDOUT, encoding="utf-8", errors="replace")
        return p.returncode, p.stdout
    except (subprocess.TimeoutExpired, OSError) as e:
        return 1, str(e)


def stage(name, cmd, cwd=ROOT):
    print(f"... {name}", flush=True)
    code, out = run(cmd, cwd)
    if code:
        OUT.mkdir(parents=True, exist_ok=True)
        log = OUT / (re.sub(r"\W+", "-", name) + ".log")
        log.write_text(out, encoding="utf-8")
        record(name, False, f"exit {code}, see {log}")
    else:
        record(name, True)
    return code == 0


def gradle(*tasks):
    return [ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew"), *tasks, "--console=plain", "-q"]


def npm_stage(name, folder):
    npm = shutil.which("npm")
    if not npm:
        return record(name, False, "npm not found on PATH")
    if (ROOT / folder / "node_modules").exists() or stage(f"{name} install", [npm, "install"], ROOT / folder):
        stage(name, [npm, "test"], ROOT / folder)


def sdk_dir():
    for var in ("ANDROID_HOME", "ANDROID_SDK_ROOT"):
        if os.environ.get(var):
            return Path(os.environ[var])
    props = ROOT / "local.properties"
    if props.exists():
        for line in props.read_text(encoding="utf-8").splitlines():
            if line.startswith("sdk.dir="):
                return Path(line[8:].replace("\\:", ":").replace("\\\\", "\\"))
    sys.exit("Android SDK not found: set ANDROID_HOME or sdk.dir in local.properties")


def find_node(xml, rid=None, text=None):
    """Center (x, y) of the first node with this resource id or containing this text, else None."""
    for n in ET.fromstring(xml).iter("node"):
        if (rid and n.get("resource-id", "").endswith(":id/" + rid)) or (text and text in n.get("text", "")):
            x1, y1, x2, y2 = map(int, re.findall(r"-?\d+", n.get("bounds")))
            return (x1 + x2) // 2, (y1 + y2) // 2
    return None


class Device:
    def __init__(self, avd):
        sdk = sdk_dir()
        exe = ".exe" if os.name == "nt" else ""
        self.adb_path = sdk / "platform-tools" / ("adb" + exe)
        self.started = None
        self.serial = self.running()
        if self.serial:
            return
        OUT.mkdir(parents=True, exist_ok=True)
        print(f"... booting emulator {avd}", flush=True)
        log = open(OUT / "emulator.log", "w")
        self.started = subprocess.Popen([str(sdk / "emulator" / ("emulator" + exe)), "-avd", avd,
                                         "-no-snapshot-save", "-no-audio"], stdout=log, stderr=log)
        deadline = time.time() + 300
        while time.time() < deadline and self.started.poll() is None:
            self.serial = self.serial or self.running()
            if self.serial and self.sh("getprop sys.boot_completed").strip() == "1":
                return
            time.sleep(3)
        self.close()
        sys.exit(f"Emulator {avd} did not boot, see {OUT / 'emulator.log'}")

    def running(self):
        # Emulators only: this script clears app data and must never touch a real phone.
        m = re.search(r"^(emulator-\d+)\s+device", run([self.adb_path, "devices"])[1], re.M)
        return m.group(1) if m else None

    def adb(self, *args):
        return run([self.adb_path, "-s", self.serial, *args], timeout=180)

    def sh(self, command):
        return self.adb("shell", command)[1]

    def close(self):
        if self.started:
            if self.serial:
                self.adb("emu", "kill")
            try:
                self.started.wait(60)
            except subprocess.TimeoutExpired:
                self.started.kill()

    def ui(self):
        out = self.adb("exec-out", "uiautomator", "dump", "/dev/tty")[1]
        m = re.search(r"<\?xml.*</hierarchy>", out, re.S)
        self.ui_error = "" if m else " (UI dump failed: " + out.strip()[-200:] + ")"
        return m.group(0) if m else "<hierarchy/>"

    def wait(self, rid=None, text=None, timeout=20):
        deadline = time.time() + timeout
        while time.time() < deadline:
            pos = find_node(self.ui(), rid, text)
            if pos:
                return pos
            time.sleep(1)
        raise AssertionError(f"'{rid or text}' not on screen{self.ui_error}")

    def tap(self, rid=None, text=None):
        x, y = self.wait(rid, text)
        self.sh(f"input tap {x} {y}")

    def type(self, rid, value):
        self.tap(rid)
        self.sh("input text " + shlex.quote(value.replace(" ", "%s")))

    def foreground(self, expected, timeout=20):
        deadline = time.time() + timeout
        while time.time() < deadline:
            top = re.search(r"topResumedActivity=.*?u0 (\S+)", self.sh("dumpsys activity activities"))
            if top and expected in top.group(1):
                return
            time.sleep(1)
        raise AssertionError(f"{expected} did not open")

    def shot(self, path):
        with open(path, "wb") as f:
            subprocess.run([str(self.adb_path), "-s", self.serial, "exec-out", "screencap", "-p"], stdout=f, timeout=60)

    def back_to(self, rid):
        for _ in range(4):
            if find_node(self.ui(), rid):
                return True
            self.sh("input keyevent 4")
            time.sleep(1)
        return False


def build_test_apk():
    if OVERLAY.exists():
        record("build test APK", False, f"{OVERLAY} already exists; remove it first")
        return False
    activities = "".join(f'<activity android:name=".{a}" android:exported="true" tools:node="merge" />'
                         for a in EXPORTED)
    OVERLAY.parent.mkdir(parents=True, exist_ok=True)
    OVERLAY.write_text('<?xml version="1.0" encoding="utf-8"?>\n'
                       '<manifest xmlns:android="http://schemas.android.com/apk/res/android" '
                       f'xmlns:tools="http://schemas.android.com/tools"><application>{activities}'
                       '</application></manifest>\n', encoding="utf-8")
    try:
        return stage("build test APK", gradle(":app:assembleDebug"))
    finally:
        OVERLAY.unlink()


def sign_in(d, email, password):
    d.sh(f"am force-stop {PKG}")
    d.sh(f"am start -n {PKG}/.MainActivity")
    d.type("emailtxt", email)
    d.type("passtxt", password)
    d.sh("input keyevent 4")  # close the keyboard
    d.tap("btnlogin")
    d.wait("rent", timeout=40)


def tour(d, mode, email, password):
    """Visits every screen once; one failed screen does not stop the rest."""
    shots = OUT / mode
    shots.mkdir(parents=True, exist_ok=True)
    d.sh("cmd uimode night " + ("yes" if mode == "dark" else "no"))
    d.sh(f"pm clear {PKG}")
    for p in ("ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION", "POST_NOTIFICATIONS"):
        d.sh(f"pm grant {PKG} android.permission.{p}")
    number = [0]

    def shot(name):
        number[0] += 1
        d.shot(shots / f"{number[0]:02}-{name}.png")

    def screen(name, steps, signed_in=True):
        try:
            if signed_in and not d.back_to("rent"):
                sign_in(d, email, password)
            steps()
            record(f"{mode}: {name}", True)
        except AssertionError as e:
            shot("FAILED-" + name)
            record(f"{mode}: {name}", False, str(e))

    def start(activity, extras=""):
        d.sh(f"am start -n {PKG}/.{activity} {extras}")

    def login_and_register():
        d.sh(f"am start -n {PKG}/.MainActivity")
        d.wait("btnlogin")
        shot("login")
        d.tap("btnlogin")  # empty fields must be refused without a crash
        d.wait("btnlogin")
        d.tap("btnsup")
        d.wait("reg_name")
        shot("register")

    def dashboard():
        d.wait("rent")
        shot("dashboard")

    def rent():
        d.tap("rent")
        d.foreground("UserMapsActivity")
        time.sleep(6)  # map tiles
        shot("rent-map")

    def lend():
        d.tap("lend")
        d.foreground("LenderMaps")
        time.sleep(6)
        shot("lend")

    def history():
        d.tap("history")
        d.foreground("TripHistory")
        time.sleep(3)
        if "Could not load your trips" in d.ui():
            raise AssertionError("trip query was refused")
        shot("history")

    def sos():
        d.tap("sos")
        d.wait("btnCall")
        shot("sos")
        d.tap("btnCall")  # opens the dialer only; nothing is ever dialled
        d.foreground("dialer")
        d.sh("am force-stop com.google.android.dialer")
        d.wait("btnShare")
        d.adb("emu", "geo", "fix", "-79.79", "43.67")
        d.tap("btnShare")
        d.wait(text="maps.google.com")
        shot("sos-share")

    def profile():
        d.tap("user")
        d.wait("txt1")
        time.sleep(2)
        shot("profile")

    def rate_and_report():
        start("RateTrip", "--es tripId full-test-no-such-trip")
        d.wait("btnSubmitRating")
        shot("rate")
        d.tap("btnSubmitRating")  # no stars: refused on the device
        d.tap("btnReport")
        d.type("etReport", "hi")  # too short: refused on the device
        d.sh("input keyevent 4")
        d.tap("btnSendReport")
        d.wait("btnSendReport")
        shot("report")

    def bike_detail():
        start("BikeDetail")
        d.foreground("BikeDetail")
        time.sleep(3)
        shot("bike-detail")

    def hours_and_billing():
        d.tap("rent")
        d.foreground("UserMapsActivity")
        time.sleep(6)
        # The seeded marker sits at the map's start position, the centre of the screen.
        w, h = map(int, re.findall(r"(\d+)x(\d+)", d.sh("wm size"))[-1])
        d.sh(f"input tap {w // 2} {h // 2 - 40}")
        d.wait("btnContinue")
        d.tap("btnMore")
        d.wait(text="3 h")
        shot("hours")
        d.tap("btnContinue")
        d.wait("btnPay")
        shot("billing")

    screen("login and register", login_and_register, signed_in=False)
    screen("sign in and dashboard", dashboard)
    screen("rent map", rent)
    screen("hours and billing", hours_and_billing)
    screen("lend", lend)
    screen("trip history", history)
    screen("SOS", sos)
    screen("profile", profile)
    screen("rate and report", rate_and_report)
    screen("bike detail", bike_detail)


def device_stage(avd):
    email, password = os.environ.get("TORIDE_TEST_EMAIL"), os.environ.get("TORIDE_TEST_PASSWORD")
    if not (email and password):
        return record("UI tour", False, "set TORIDE_TEST_EMAIL and TORIDE_TEST_PASSWORD")
    if not build_test_apk():
        return
    shutil.rmtree(OUT / "light", ignore_errors=True)
    shutil.rmtree(OUT / "dark", ignore_errors=True)
    d = Device(avd)
    try:
        code, out = d.adb("install", "-r", str(APK))
        record("install APK", code == 0, "" if code == 0 else out.strip()[-300:])
        if code:
            return
        d.sh("settings put secure stylus_handwriting_enabled 0")  # its tutorial popup covers forms
        d.adb("logcat", "-b", "all", "-c")
        for mode in ("light", "dark"):
            tour(d, mode, email, password)
        d.sh("cmd uimode night no")
        crashes = d.adb("logcat", "-b", "crash", "-d")[1]
        record("no app crashes", f"Process: {PKG}" not in crashes, "")
        if f"Process: {PKG}" in crashes:
            (OUT / "crash.log").write_text(crashes, encoding="utf-8")
        maps = d.adb("logcat", "-d")[1]
        record("Maps key accepted", "Authorization failure" not in maps)
    finally:
        d.close()


def selftest():
    xml = ('<?xml version="1.0"?><hierarchy><node resource-id="a:id/rent" text="Rent a bike" '
           'bounds="[0,100][200,300]"/></hierarchy>')
    assert find_node(xml, rid="rent") == (100, 200)
    assert find_node(xml, text="a bike") == (100, 200)
    assert find_node(xml, rid="ren") is None
    print("selftest ok")


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--only", default="unit,rules,server,device", help="comma separated stages")
    ap.add_argument("--avd", default="medium_phone", help="emulator to boot if none is running")
    ap.add_argument("--selftest", action="store_true")
    args = ap.parse_args()
    if args.selftest:
        return selftest()
    stages = set(args.only.split(","))
    unknown = stages - {"unit", "rules", "server", "device"}
    if unknown:
        ap.error(f"unknown stage: {', '.join(sorted(unknown))}")
    if "unit" in stages:
        stage("unit tests and lint", gradle(":app:testDebugUnitTest", ":app:lintDebug"))
        stage("release build", gradle(":app:assembleRelease"))
    if "rules" in stages:
        npm_stage("Firebase rules tests", "firebase")
    if "server" in stages:
        npm_stage("payment server tests", "server")
    if "device" in stages:
        device_stage(args.avd)
    failed = [r for r in results if not r[1]]
    print(f"\n{len(results) - len(failed)} passed, {len(failed)} failed")
    for name, _, detail in failed:
        print(f"  FAIL {name}: {detail}")
    sys.exit(1 if failed or not results else 0)


if __name__ == "__main__":
    main()
