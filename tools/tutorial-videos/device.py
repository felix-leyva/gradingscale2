"""Prepares the video emulator. Everything here wipes app data, so it only accepts an AVD made for videos."""
import os
import pathlib
import subprocess
import time

import seed_demo
import ui

PACKAGE = os.environ.get("APP_PACKAGE", "de.felixlf.gradingscale")
REPOSITORY = pathlib.Path(__file__).resolve().parents[2]
APK = pathlib.Path(os.environ.get("APP_APK", REPOSITORY / "androidApp/build/outputs/apk/debug/androidApp-debug.apk"))


def require_video_emulator():
    if not ui.SERIAL.startswith("emulator-") or not ui.adb("emu", "avd", "name").startswith("video"):
        raise SystemExit("Set SERIAL to a running emulator whose AVD name starts with 'video' (its app data is wiped).")


def setup():
    """Offline (nothing reaches real services), light theme and a clean status bar."""
    ui.adb("shell", "cmd", "connectivity", "airplane-mode", "enable")
    ui.adb("shell", "settings", "put", "global", "hide_error_dialogs", "1")  # a slow first boot shows "not responding"
    ui.adb("shell", "cmd", "uimode", "night", "no")
    ui.adb("shell", "settings", "put", "global", "sysui_demo_allowed", "1")
    for command in (["enter"], ["clock", "-e", "hhmm", "1000"], ["notifications", "-e", "visible", "false"],
                    ["battery", "-e", "level", "100", "-e", "plugged", "false"],
                    ["network", "-e", "airplane", "hide"]):
        ui.adb("shell", "am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command", *command)
    ui.adb("reverse", "tcp:8099", "tcp:8099")  # catalogue.py, for the import video


def start_app():
    activity = ui.adb("shell", "cmd", "package", "resolve-activity", "--brief", PACKAGE).split()[-1]
    ui.adb("shell", "am", "start", "-W", "-n", activity)


def fresh_app(language, work, scales, rubrics=True, classes=False):
    """Clean install with demo data, started and settled. rubrics=False is the phone of a colleague without any."""
    ui.adb("install", "-r", str(APK))
    ui.adb("shell", "pm", "clear", PACKAGE)
    ui.adb("shell", "cmd", "locale", "set-app-locales", PACKAGE, "--locales", language)
    start_app()
    time.sleep(8)  # the first start creates the database
    ui.adb("shell", "am", "force-stop", PACKAGE)
    data = work / "data"
    data.mkdir(exist_ok=True)
    for name in ("gradingscale.db", "gradingscale.db-wal", "gradingscale.db-shm"):
        (data / name).unlink(missing_ok=True)
        try:
            ui.adb("shell", f"run-as {PACKAGE} ls databases/{name}")
        except subprocess.CalledProcessError:
            continue
        (data / name).write_bytes(ui.adb("exec-out", "run-as", PACKAGE, "cat", f"databases/{name}", binary=True))
    seed_demo.seed(data / "gradingscale.db", data / "preferences.json", language.split("-")[0], scales)
    if not rubrics:
        seed_demo.remove_rubrics(data / "gradingscale.db")
    if classes:
        seed_demo.add_class(data / "gradingscale.db", language.split("-")[0])
    ui.adb("push", str(data / "gradingscale.db"), "/data/local/tmp/gs.db")
    ui.adb("push", str(data / "preferences.json"), "/data/local/tmp/prefs.json")
    ui.adb("shell", f"run-as {PACKAGE} rm -f databases/gradingscale.db-wal databases/gradingscale.db-shm")
    ui.adb("shell", f"run-as {PACKAGE} cp /data/local/tmp/gs.db databases/gradingscale.db")
    ui.adb("shell", f"run-as {PACKAGE} mkdir -p files")
    ui.adb("shell", f"run-as {PACKAGE} cp /data/local/tmp/prefs.json files/preferences.json")
    start_app()
    time.sleep(6)
