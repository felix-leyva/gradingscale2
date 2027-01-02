# tools/tutorial-videos — scripted tutorial videos

## Purpose
Regenerates the two-voice tutorial videos from a JSON script. Not a Gradle module; nothing here ships. Issues #354, #355.

## Public surface
- `make.py videos/NAME.json [--voices BC]` — the only entry point; how to run it is in `README.md`.
- `videos/*.json` — `language` (app locale), `scales` (demo scales of `seed_demo.py`, the first one selected), `start`
  and `other` (tab names; the video opens on `start`), `expect` (optional texts that must be on screen at the end),
  `lines`: `id`, `who` (`maestra`, `amigo`), `style` (spoken direction, not
  subtitled), `text`, `subtitle` (optional, where the written form differs from the spoken one), `steps`.
- A step has `cue` (fraction of the line at which it runs) and one of `tap` (exact visible text or content description,
  `dy` pixels below it, `again` to reuse where the same label was last found), `select` (select all the text of the
  field, so the next `type` replaces it), `type`, `paste`, `sleep`, `swipe` (x1, y1, x2, y2, to scroll), `wait` (a text that has to show before going on), or `keys` (adb key names). A step `on: computer` drives the web app (`click`, `text`).
- The account videos also use the script keys `computer` and `classes`: see `README.md`.

## How it works
`tts.py` speaks the lines (cached by text and voice) → `record.py` records while running each step at its cue, looking
each element up on the screen as it goes (a step can run late) → `montage.py` finds in the picture when each tap showed, places the voices
there, draws the touch ring and writes the `.srt`. `device.py` gives every run the same start: offline emulator, demo
status bar, data from `seed_demo.py`.

## Depends on / used by
Depends on the app's visible texts (`core/ui` string resources), its database tables `grade_scale`, `grade` and
`weighted_grade`, and `preferences.json`. Used by nobody.

## Verify
No tests. Run the video that a change affects and watch it: `python3 -m py_compile *.py` only checks syntax.

## Gotchas
- Looking an element up takes seconds. The montage cuts the stretches with no voice, no tap and no movement, and the
  middle of a long spinner. What stays silent is the app being operated after its line has ended. The printed drift is
  about the recording, not the finished video.
- A field that has just appeared can swallow the first key: `record.py` sends a harmless one before typing.
- A new language needs its voices in `tts.PAIRS`, its scale names in `seed_demo.SCALE_NAMES` and its own video files.
- Every video needs at least one `tap` step.
- A renamed button or label fails the recording with `element not found`: update the video's JSON.
- Only `compartir` and `sincronizar` show accounts, sync or sharing; the other videos are made without them.
- A script may have `setup` (steps run before the recording) and a line `"device": "colleague"` (clean phone without
  rubrics, cut out of the video). Account videos run against local emulators only: `accounts/seed.py`, see README.md.
