"""Records the flow in time with the voice lines."""
import atexit
import json
import subprocess
import time
import wave

import device
import montage
import ui
import web

GAP = 0.35  # silence between lines


def duration(path):
    with wave.open(str(path)) as audio:
        return audio.getnframes() / audio.getframerate()


def tap(x, y):
    """Taps and returns the device uptime read right before the tap."""
    return float(ui.adb("shell", f"cat /proc/uptime; input tap {x} {y}").split()[0])


def wake():
    ui.adb("shell", "input", "keyevent", "KEYCODE_MOVE_END")  # a new field may swallow the first key it gets


def perform(step, point, selected):
    if "tap" in step:
        at = tap(*point)
        time.sleep(1.3)  # sheets, menus and keyboards need a moment before the next action
        return at
    if "select" in step:
        wake()
        ui.adb("shell", "input", "keycombination", "113", "29")  # Ctrl+A: what is typed next replaces the field
    elif "type" in step:
        time.sleep(1)
        if not selected:
            wake()
        for character in step["type"]:  # one by one: fast input can arrive reordered
            ui.adb("shell", "input", "text", "%s" if character == " " else character)
            time.sleep(0.15)
    elif "paste" in step:  # all at once, for a long address nobody wants to watch being typed
        time.sleep(1)
        wake()
        ui.adb("shell", "input", "text", step["paste"])
        time.sleep(1)
    elif "sleep" in step:  # milliseconds: something goes on which shows no element to wait for
        time.sleep(step["sleep"] / 1000)
    elif "wait" in step:
        ui.find(step["wait"], tries=30)  # something that loads: the next line must not start before it shows
        time.sleep(1.5)
    elif "swipe" in step:
        ui.adb("shell", "input", "swipe", *map(str, step["swipe"]), "600")  # slow enough to follow
    else:
        ui.adb("shell", "input", "keyevent", *step["keys"])
    return None


def uptime():
    return float(ui.adb("shell", "cat", "/proc/uptime").split()[0])


def locate(step, seen):
    if not (step.get("again") and step["tap"] in seen):  # "again": same screen state as last time
        seen[step["tap"]] = ui.find(step["tap"])
    x, y = seen[step["tap"]]
    return x, y + step.get("dy", 0)


def prepare(steps):
    """Steps that run before the recording starts, such as signing in."""
    selected = False
    for step in steps:
        perform(step, locate(step, {}) if "tap" in step else None, selected)
        selected = "select" in step


def play_line(line, audio, to_device, seen, browser=None):
    length = duration(audio / f"{line['id']}.wav")

    first = line["steps"][0] if line["steps"] else {}
    ahead = locate(first, seen) if "tap" in first else None  # before the voice starts, so the first tap is on time
    start = time.monotonic()
    taps = []
    selected = False
    for step in line["steps"]:
        point = None
        if "tap" in step:  # looked up now: keyboards, sheets and loading move things around
            point = ahead if step is first else locate(step, seen)
        due = start + step["cue"] * length
        time.sleep(max(0.0, due - time.monotonic()))  # a step that is already late runs at once
        if step.get("on") == "computer":
            if "click" in step:
                point = web.picture_point(*step["click"])
                taps.append({"element": f"computer {step['click']}", "planned": due + to_device, "point": point,
                             "at": time.monotonic() + to_device})
            browser.send(**{key: value for key, value in step.items() if key not in ("cue", "on")})
            continue
        at = perform(step, point, selected)
        selected = "select" in step
        if point:
            taps.append({"element": step["tap"], "planned": due + to_device, "point": point, "at": at})
    time.sleep(max(0.0, start + length + GAP - time.monotonic()))
    return {"id": line["id"], "start": start + to_device, "length": length, "taps": taps}


def record(video, audio, work):
    device.fresh_app(video["language"], work, video["scales"], classes=video.get("classes", False))
    prepare(video.get("setup", []))
    browser = None
    if "computer" in video:  # the web app, opened and prepared before the recording
        browser = web.Web(video["language"], work)
        browser.send(goto=web.URL)
        for step in video["computer"]:
            browser.send(**step)
    points = {tab: ui.find(tab) for tab in (video["start"], video["other"])}
    if browser:
        atexit.register(browser.close)  # also when a step fails: a left-over browser would serve the next video
    tap(*points[video["other"]])
    time.sleep(3)
    before = time.monotonic()
    device_time = uptime()
    to_device = device_time - (before + time.monotonic()) / 2
    ui.adb("shell", "rm", "-f", "/sdcard/tutorial.mp4")  # never pick up the previous video
    recorder = subprocess.Popen(["adb", "-s", ui.SERIAL, "shell", "screenrecord", "--bit-rate", "8000000",
                                 "--time-limit", "0", "/sdcard/tutorial.mp4"])
    try:
        time.sleep(2)
        marker = tap(*points[video["start"]])  # first change in the video; trimmed off later
        time.sleep(1.5)
        seen = {}
        steps, cuts, computer = [], [], []
        for line in video["lines"]:
            if line.get("device") == "colleague":  # the switch itself is cut out of the video
                start = uptime()
                device.fresh_app(video["language"], work, video["scales"], rubrics=False)
                cuts.append((start, uptime()))
                seen = {}
            on_computer = any(step.get("on") == "computer" for step in line["steps"]) or line.get("computer")
            if on_computer and not computer:
                computer = [time.monotonic(), time.time(), 0]
                browser.send(frames=str(browser.frames))
            steps.append(play_line(line, audio, to_device, seen, browser))
            if on_computer:
                computer[2] = time.monotonic()
        for label in video.get("expect", []):  # fails the run if the app did not end up as scripted
            ui.find(label)
        time.sleep(2)
    finally:
        ui.adb("shell", "pkill -INT screenrecord || true")
        recorder.wait(timeout=30)
    time.sleep(1)
    ui.adb("pull", "/sdcard/tutorial.mp4", str(work / "screen.mp4"))
    if browser:
        atexit.unregister(browser.close)
        browser.close()
        begin, epoch, end = computer
        first = montage.screen_changes(work / "screen.mp4")[0]  # where the marker tap shows
        start = first + (begin + to_device - marker)
        web.compose(work / "screen.mp4", browser.frames, start, start + end - begin, epoch, work)
    timeline = {"marker": marker, "steps": steps, "cuts": cuts}
    (work / "timeline.json").write_text(json.dumps(timeline, indent=1))
    return timeline
