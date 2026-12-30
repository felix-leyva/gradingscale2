# tools/tutorial-videos — scripted tutorial videos

## Purpose
Regenerates the two-voice tutorial videos from a JSON script. Not a Gradle module; nothing here ships. Issues #354, #355.

## Public surface
- `make.py videos/NAME.json [--voices BC]` — the only entry point; how to run it is in `README.md`.
- `videos/*.json` — `language` (app locale), `start` and `other` (tab names; the video opens on `start`), `warm`
  (popups opened once before recording), `lines`: `id`, `who` (`maestra`, `amigo`), `style` (spoken direction, not
  subtitled), `text`, `subtitle` (optional, where the written form differs from the spoken one), `steps`.
- A step has `cue` (fraction of the line at which it runs) and one of `tap` (exact visible text or content description,
  `dy` pixels below it, `live` to locate it again while recording), `type`, or `keys` (adb key names).

## How it works
`tts.py` speaks the lines (cached by text and voice) → `record.py` rehearses once to locate the elements, then records
while running each step at its cue (a `live` step, or one after it, can run late) → `montage.py` finds in the picture when each tap showed, places the voices
there, draws the touch ring and writes the `.srt`. `device.py` gives every run the same start: offline emulator, demo
status bar, data from `seed_demo.py`.

## Depends on / used by
Depends on the app's visible texts (`core/ui` string resources), its database tables `grade_scale`, `grade` and
`weighted_grade`, and `preferences.json`. Used by nobody.

## Verify
No tests. Run the video that a change affects and watch it: `python3 -m py_compile *.py` only checks syntax.

## Gotchas
- A `live` step looks the screen up while recording, which takes seconds. The montage cuts the stretches with no voice,
  no tap and no movement, and the middle of a long spinner. What stays silent in `ponderada` and `importar` is the app
  being operated after its line has ended. The printed drift is about the recording, not the finished video.
- A new language needs its voices in `tts.PAIRS`, its scale names in `seed_demo.SCALE_NAMES` and its own video files.
- Every video needs at least one `tap` step.
- A renamed button or label fails the rehearsal with `element not found`: update the video's JSON.
- Keep accounts, sync, sharing and report screens out until that version is finished.
- A field that refuses to be empty is replaced by typing first and then deleting the old digit (`ponderada`).
- `screenrecord` stops after 3 minutes.
