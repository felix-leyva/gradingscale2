#!/usr/bin/env python3
"""python3 make.py videos/NAME.json [--voices BC]  →  $TUTORIAL_OUT/final/NAME.VOICES.mp4 and .srt"""
import argparse
import json
import os
import pathlib

import device
import montage
import record
import tts

OUT = pathlib.Path(os.environ.get("TUTORIAL_OUT", pathlib.Path.home() / "gradingscale-tutorials"))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("video", type=pathlib.Path)
    parser.add_argument("--voices", default="BC", help="voice pair from tts.PAIRS")
    arguments = parser.parse_args()
    video = json.loads(arguments.video.read_text(encoding="utf-8"))
    name = arguments.video.stem
    audio = OUT / "audio" / f"{name}.{arguments.voices}"
    work = OUT / "work" / name
    work.mkdir(parents=True, exist_ok=True)
    language = video["language"].split("-")[0]
    if arguments.voices not in tts.PAIRS.get(language, {}):
        parser.error(f"no voice pair {arguments.voices!r} for language {language!r}: see tts.PAIRS")
    if "FISH_API_KEY" not in os.environ:
        parser.error("set FISH_API_KEY")
    device.require_video_emulator()
    tts.speak(video, audio, arguments.voices)
    device.setup()
    points = record.rehearse(video, work)
    timeline = record.record(video, points, audio, work)
    montage.build(video, timeline, audio, work, OUT / "final" / f"{name}.{arguments.voices}")


if __name__ == "__main__":
    main()
