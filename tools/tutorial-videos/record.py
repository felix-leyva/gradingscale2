"""Rehearses the flow to locate every element, then records it in time with the voice lines."""
import json
import subprocess
import time
import wave

import device
import ui

GAP = 0.35  # silence between lines


def duration(path):
    with wave.open(str(path)) as audio:
        return audio.getnframes() / audio.getframerate()


def tap(x, y):
    """Taps and returns the device uptime read right before the tap."""
    return float(ui.adb("shell", f"cat /proc/uptime; input tap {x} {y}").split()[0])


def locate(step):
    x, y = ui.find(step["tap"])
    return x, y + step["dy"]


def perform(step, point):
    if "tap" in step:
        return tap(*point)
    if "type" in step:
        for character in step["type"]:  # one by one: fast input can arrive reordered
            ui.adb("shell", "input", "text", character)
    else:
        ui.adb("shell", "input", "keyevent", *step["keys"])
    return None


def rehearse(video, work):
    """Walks the whole flow once, so that the recording rarely waits for a UI dump."""
    device.fresh_app(video["language"], work)
    points = {tab: ui.find(tab) for tab in (video["start"], video["other"])}
    for number, line in enumerate(video["lines"]):
        for index, step in enumerate(line["steps"]):
            if "tap" in step:
                points[number, index] = locate(step)
            perform(step, points.get((number, index)))
            time.sleep(1.5 if "tap" in step else 0.5)
    return points


def play_line(line, number, points, audio, to_device):
    length = duration(audio / f"{line['id']}.wav")
    start = time.monotonic()
    taps = []
    for index, step in enumerate(line["steps"]):
        # "live": the layout can differ from the rehearsal (keyboard, loading), so look again
        point = locate(step) if step.get("live") else points.get((number, index))
        due = start + step["cue"] * length
        time.sleep(max(0.0, due - time.monotonic()))  # a step that is already late runs at once
        at = perform(step, point)
        if "tap" in step:
            taps.append({"element": step["tap"], "planned": due + to_device, "point": point, "at": at})
    time.sleep(max(0.0, start + length + GAP - time.monotonic()))
    return {"id": line["id"], "start": start + to_device, "length": length, "taps": taps}


def record(video, points, audio, work):
    device.fresh_app(video["language"], work)
    for label in video["warm"]:  # the first opening of a popup in a fresh debug build takes about a second
        tap(*ui.find(label))
        time.sleep(2)
        ui.adb("shell", "input", "keyevent", "BACK")
        time.sleep(1.5)
    tap(*points[video["other"]])
    time.sleep(3)
    before = time.monotonic()
    uptime = float(ui.adb("shell", "cat", "/proc/uptime").split()[0])
    to_device = uptime - (before + time.monotonic()) / 2
    ui.adb("shell", "rm", "-f", "/sdcard/tutorial.mp4")  # never pick up the previous video
    recorder = subprocess.Popen(["adb", "-s", ui.SERIAL, "shell", "screenrecord", "--bit-rate", "8000000",
                                 "/sdcard/tutorial.mp4"])
    try:
        time.sleep(2)
        marker = tap(*points[video["start"]])  # first change in the video; trimmed off later
        time.sleep(1.5)
        steps = [play_line(line, number, points, audio, to_device) for number, line in enumerate(video["lines"])]
        time.sleep(2)
    finally:
        ui.adb("shell", "pkill -INT screenrecord || true")  # it may have hit its 3 minute limit
        recorder.wait(timeout=20)
    time.sleep(1)
    ui.adb("pull", "/sdcard/tutorial.mp4", str(work / "screen.mp4"))
    timeline = {"marker": marker, "steps": steps}
    (work / "timeline.json").write_text(json.dumps(timeline, indent=1))
    return timeline
