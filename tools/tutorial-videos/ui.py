"""adb access to the video emulator, and finding elements by their visible text or content description."""
import os
import re
import subprocess
import time
import xml.etree.ElementTree as ET

SERIAL = os.environ.get("SERIAL", "")


def adb(*args, binary=False):
    return subprocess.check_output(["adb", "-s", SERIAL, *args], text=not binary, stderr=subprocess.DEVNULL)


def nodes():
    # a failed dump must not leave the previous screen behind
    adb("shell", "rm", "-f", "/sdcard/ui.xml")
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    for node in ET.fromstring(adb("exec-out", "cat", "/sdcard/ui.xml")).iter("node"):
        left, top, right, bottom = map(int, re.findall(r"\d+", node.get("bounds")))
        yield node.get("text"), node.get("content-desc"), ((left + right) // 2, (top + bottom) // 2)


def find(label, tries=10):
    """Centre of the first element whose text or description is exactly `label`."""
    for _ in range(tries):
        try:
            found = list(nodes())
        except (subprocess.CalledProcessError, ET.ParseError):
            found = []  # the screen was still animating
        for text, description, centre in found:
            if label in (text, description):
                return centre
        time.sleep(0.5)
    raise SystemExit(f"element not found: {label}")
