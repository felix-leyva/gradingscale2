"""The computer in a video: the web app in a headless Chrome, shown in a window in place of the phone for some lines."""
import json
import pathlib
import shutil
import subprocess
import time

import seed_demo

URL = "http://127.0.0.1:8088/"  # the web build of README.md, served on this computer
TOP, SCALE = 600, 1.5  # where the page sits in the 1080x2400 picture, and picture pixels per page pixel
WIDTH, HEIGHT, FPS = 1080, 2400, 30
PROFILE = pathlib.Path.home() / "gradingscale-tutorials/chrome-profile"


class Web:
    def __init__(self, language, work):
        shutil.rmtree(PROFILE, ignore_errors=True)  # a browser which has never seen the app
        self.chrome = subprocess.Popen(
            ["google-chrome-stable", "--headless=new", "--use-angle=swiftshader", "--enable-unsafe-swiftshader",
             "--remote-debugging-port=9333", f"--user-data-dir={PROFILE}", f"--lang={language}",
             f"--accept-lang={language}", "--no-first-run", "--window-size=720,800",
             # nothing but this computer and the host of the Firebase SDK
             "--host-resolver-rules=MAP * ~NOTFOUND, EXCLUDE localhost, EXCLUDE 127.0.0.1, EXCLUDE www.gstatic.com",
             "about:blank"],
            stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, env={**__import__("os").environ, "LANGUAGE": language})
        time.sleep(3)
        if self.chrome.poll() is not None:
            raise SystemExit("Chrome did not start: is another one still using port 9333?")
        self.driver = subprocess.Popen(["node", str(pathlib.Path(__file__).with_name("web.js"))],
                                       stdin=subprocess.PIPE, stdout=subprocess.PIPE, text=True)
        self.frames = work / "web"
        shutil.rmtree(self.frames, ignore_errors=True)
        self.frames.mkdir()
        # as on the phone: the first-run help counts as seen, or it would cover the app
        # every field: the app throws preferences away which are not complete
        empty = ["lastSelectedGradeScaleId", "signedInAccount", "pendingAccountDeletion", "acceptedSharingRules",
                 "chosenGradePercentage", "shownDecimals"]
        self.send(preferences=json.dumps({**dict.fromkeys(empty), "gradingAutoAdvance": True,
                                          "gradingAxesSwapped": False, "seenCoachMarks": seed_demo.COACH_MARKS}))

    def send(self, **command):
        self.driver.stdin.write(json.dumps(command) + "\n")
        self.driver.stdin.flush()
        if self.driver.stdout.readline().strip() != "ok":
            raise SystemExit("the browser stopped answering")

    def close(self):
        self.driver.stdin.close()
        self.driver.wait(timeout=10)
        self.chrome.terminate()
        self.chrome.wait(timeout=10)


def picture_point(x, y):
    return round(x * SCALE), round(y * SCALE) + TOP


def compose(screen, frames, start, stop, epoch_of_start, work):
    """Shows the browser's frames instead of the phone from `start` to `stop` (seconds in `screen`)."""
    entries = [line.split(" ", 1) for line in (frames / "frames.txt").read_text().splitlines()]
    times = [max(0.0, float(stamp) - epoch_of_start) for stamp, _ in entries]
    listing = "ffconcat version 1.0\n"
    for index, (_, name) in enumerate(entries):
        next_time = times[index + 1] if index + 1 < len(entries) else stop - start + 1
        begin = 0.0 if index == 0 else times[index]
        listing += f"file '{name.strip()}'\nduration {max(next_time - begin, 0.001):.3f}\n"
    listing += f"file '{entries[-1][1].strip()}'\n"
    (frames / "frames.ffconcat").write_text(listing)
    window = ("drawbox=x=0:y=510:w=1080:h=90:color=0xd9e2df:t=fill,"
              "drawbox=x=36:y=543:w=24:h=24:color=0xe5675f:t=fill,drawbox=x=80:y=543:w=24:h=24:color=0xe5b23c:t=fill,"
              "drawbox=x=124:y=543:w=24:h=24:color=0x55b76a:t=fill")
    graph = (f"color=0x06302b:s={WIDTH}x{HEIGHT}:r={FPS},{window}[back];"
             f"[1:v]fps={FPS},scale=1080:1200[page];[back][page]overlay=0:{TOP}:shortest=1,"
             f"setpts=PTS+{start:.3f}/TB[computer];"
             f"[0:v]fps={FPS}[phone];[phone][computer]overlay=0:0:eof_action=pass:"
             f"enable='between(t,{start:.3f},{stop:.3f})'[v]")
    composed = work / "composed.mp4"
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", str(screen), "-f", "concat", "-safe", "0", "-i",
                    str(frames / "frames.ffconcat"), "-filter_complex", graph, "-map", "[v]", "-c:v", "libx264",
                    "-crf", "16", "-pix_fmt", "yuv420p", str(composed)], check=True)
    shutil.move(str(screen), str(work / "phone.mp4"))
    shutil.move(str(composed), str(screen))
