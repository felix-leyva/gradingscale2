"""Joins the screen recording with the voice lines and writes the subtitles."""
import subprocess

FPS, WIDTH, HEIGHT = 30, 270, 600
STILL = 0.5  # the longest stretch with no voice and nothing moving that stays in the video


def screen_changes(path):
    """Times at which the picture visibly changes."""
    decoder = subprocess.Popen(["ffmpeg", "-v", "error", "-i", str(path), "-vf",
                                f"fps={FPS},scale={WIDTH}:{HEIGHT},format=gray", "-f", "rawvideo", "-"],
                               stdout=subprocess.PIPE)
    changes, previous, number = [], None, 0
    while len(frame := decoder.stdout.read(WIDTH * HEIGHT)) == WIDTH * HEIGHT:
        if previous is not None and sum(1 for p, q in zip(frame, previous) if abs(p - q) > 8) >= 12:
            changes.append(number / FPS)
        previous, number = frame, number + 1
    return changes


def align(timeline, changes):
    """Where each line starts in the recording, where the taps show, and how far off the plan they are."""
    def in_video(device_time):
        return changes[0] + (device_time - timeline["marker"])

    starts, rings, drifts = [], [], []
    for index, step in enumerate(timeline["steps"]):
        shift = 0.0
        for number, tap in enumerate(step["taps"]):
            expected = in_video(tap["at"])
            shown = next((c for c in changes if expected - 0.12 <= c <= expected + 1.5), None)
            if shown is None:
                print(f"warning: no visible change after tapping {tap['element']}")
                shown = expected
            drift = shown - in_video(tap["planned"])
            drifts.append(abs(drift))
            rings.append((shown, *tap["point"]))
            if number == 0:
                shift = drift
        # never let two voices talk over each other
        earliest = starts[-1] + timeline["steps"][index - 1]["length"] + 0.05 if starts else 0
        starts.append(max(in_video(step["start"]) + shift, earliest))
    return starts, rings, drifts


def movements(changes):
    """The stretches worth watching. A lone frame is a blinking cursor; of a long spinner only the ends matter."""
    groups = []
    for change in changes:
        if groups and change - groups[-1][-1] < 0.3:
            groups[-1].append(change)
        else:
            groups.append([change])
    for first, last in ((group[0], group[-1]) for group in groups if len(group) > 1):
        if last - first > 1.5:
            yield first - 0.15, first + 0.35
            yield last - 0.35, last + 0.2
        else:
            yield first - 0.15, last + 0.2


def frame(time):
    """The nearest frame: the picture can only be cut between frames, and the voices must move by as much."""
    return round(time * FPS) / FPS


def still_parts(voices, rings, changes, begin, end):
    """Stretches to cut out: nobody speaks, nothing is tapped and nothing worth watching moves."""
    taps = [(shown - 0.35, shown + 0.15) for shown, *_ in rings]
    busy = sorted([*voices, *taps, *movements(changes)])
    cuts, free_from = [], begin
    for start, stop in [*busy, (end, end)]:
        if min(start, end) - free_from > STILL:
            cuts.append((frame(free_from + STILL / 2), frame(min(start, end) - STILL / 2)))
        free_from = max(free_from, stop)
    return cuts


def merged(cuts):
    """Overlapping cuts become one: every removed moment must be counted once."""
    result = []
    for start, stop in sorted(cuts):
        if result and start <= result[-1][1]:
            result[-1] = (result[-1][0], max(result[-1][1], stop))
        else:
            result.append((start, stop))
    return result


def after_cuts(time, cuts):
    """Where a moment of the recording lands once the cuts are gone."""
    return time - sum(min(stop, time) - start for start, stop in cuts if start < time)


def stamp(seconds):
    ms = round(seconds * 1000)
    return f"{ms // 3600000:02}:{ms // 60000 % 60:02}:{ms // 1000 % 60:02},{ms % 1000:03}"


def subtitles(video, steps, offsets):
    texts = {line["id"]: line.get("subtitle", line["text"]) for line in video["lines"]}
    return "".join(f"{i}\n{stamp(o)} --> {stamp(o + s['length'])}\n{texts[s['id']]}\n\n"
                   for i, (o, s) in enumerate(zip(offsets, steps), 1))


def touch_ring(path):
    """Taps injected with adb show no "show touches" dot, so the highlight is drawn here."""
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "lavfi", "-i", "color=black:s=140x140,format=rgba", "-vf",
                    "geq=r=255:g=140:b=0:a='if(lte(hypot(X-70,Y-70),68),if(gte(hypot(X-70,Y-70),56),230,90),0)'",
                    "-frames:v", "1", str(path)], check=True)


def filter_graph(offsets, rings, cuts, begin, end):
    count = len(offsets)
    audio = "".join(f"[{i}:a]adelay={round(o * 1000)}:all=1[a{i}];" for i, o in enumerate(offsets, 1))
    audio += "".join(f"[a{i}]" for i in range(1, count + 1)) + f"amix=inputs={count}:normalize=0[a];"
    video = f"[0:v]fps={FPS},tpad=stop_mode=clone:stop_duration=15[v0];[{count + 1}:v]split={len(rings)}"
    video += "".join(f"[r{k}]" for k in range(len(rings)))
    for k, (shown, x, y) in enumerate(rings):
        video += (f";[v{k}][r{k}]overlay={x - 70}:{y - 70}:"
                  f"enable='between(t,{shown - 0.3:.3f},{shown + 0.12:.3f})'[v{k + 1}]")
    half = 0.5 / FPS  # keeps the rounding of a frame's time from adding or dropping a frame
    dropped = "+".join(f"gte(t,{start - half:.4f})*lt(t,{stop - half:.4f})" for start, stop in cuts) or "0"
    return (audio + video +
            f";[v{len(rings)}]trim=start={begin - half:.4f}:end={end},select='not({dropped})',setpts=N/{FPS}/TB[v]")


def build(video, timeline, audio, work, target):
    """Writes target.mp4 and target.srt. The name keeps its language part ("x.es"), so no with_suffix()."""
    movie, subtitle_file = (target.parent / f"{target.name}{suffix}" for suffix in (".mp4", ".srt"))
    changes = screen_changes(work / "screen.mp4")
    starts, rings, drifts = align(timeline, changes)
    begin = frame(starts[0] - 0.5)
    end = starts[-1] + timeline["steps"][-1]["length"] + 1.5
    voices = [(start, start + step["length"]) for start, step in zip(starts, timeline["steps"])]
    cuts = still_parts(voices, rings, changes, begin, end - 1.5)  # the last picture stays
    switches = [(frame(changes[0] + start - timeline["marker"]), frame(changes[0] + stop - timeline["marker"]))
                for start, stop in timeline.get("cuts", [])]
    cuts = merged(cuts + switches)
    offsets = [after_cuts(start, cuts) - begin for start in starts]
    length = after_cuts(end, cuts) - begin
    target.parent.mkdir(parents=True, exist_ok=True)
    subtitle_file.write_text(subtitles(video, timeline["steps"], offsets), encoding="utf-8")
    touch_ring(work / "ring.png")
    lines = [argument for step in timeline["steps"] for argument in ("-i", str(audio / f"{step['id']}.wav"))]
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", str(work / "screen.mp4"), *lines, "-i", str(work / "ring.png"),
                    "-filter_complex", filter_graph(offsets, rings, cuts, begin, end), "-map", "[v]", "-map", "[a]",
                    "-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "20", "-c:a", "aac", "-b:a", "128k",
                    str(movie)], check=True)
    print(f"{target.name}: {length:.1f} s ({end - begin - length:.1f} s of waiting cut), drift mean {sum(drifts) / len(drifts) * 1000:.0f} ms, "
          f"max {max(drifts) * 1000:.0f} ms")
