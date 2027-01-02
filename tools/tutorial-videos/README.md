# Tutorial videos

Short vertical videos in which a teacher asks how to do something and a friend shows it in the app. A script speaks
each line (Fish Audio), drives the app on an Android emulator in time with it, records the screen and joins the two,
with subtitles. When the app or a text changes, run it again.

## Needs
- Android SDK with `adb`, Python 3.11 or newer, `ffmpeg`.
- A Fish Audio API key with credit, in the environment variable `FISH_API_KEY`. Never put it in a file of this repository.
- What the app's debug build needs: a value in the environment variable `SENTRY_DSN` (a dummy works) and `androidApp/google-services.json` (a dummy project works, the emulator is offline).
- An emulator of its own, whose AVD name starts with `video`: the scripts wipe the app's data. A Pixel 7 profile
  (1080×2400) with an Android 16 Google APIs image was used.

## Make a video
1. Build the debug app from the commit to show, without account features, as the app that teachers have (a development
   build has another name and the word "Development" on every screen):
   `./gradlew :androidApp:assembleDebug -Pgradingscale.env=production`
2. Start the video emulator and note its serial (`adb devices`).
3. From this folder:
   `SERIAL=emulator-5590 python3 make.py videos/calculadora.es.json`

The result is in `~/gradingscale-tutorials/final/`, named after the video and the voice pair (change the folder with
`TUTORIAL_OUT`). The videos are not committed.
`--voices` picks the voice pair from `tts.PAIRS`; `BC` is the default in every language (for Spanish: Latin American,
chosen by the owner; `D` is from Spain). German has no licensed female voice, so the teacher is a licensed English
voice speaking German.

Each video comes in `es`, `en` and `de` (`videos/NAME.LANGUAGE.json`): `calculadora` (the calculator), `escala`
(creating and editing a school's scale), `exportar-tabla` (the points table for an exam), `ponderada` (the weighted
calculator), `configuracion` (the calculator settings) and `rubrica` (rubrics, classes, grading and export).
`compartir` needs accounts (see below); `sincronizar` has no screen steps yet. The German ones grade from 1 (best) to 6, as
German schools do, with their own demo scales (`seed_demo.GERMAN_SCALES`).

## The rubric video
It shows the example rubrics under Import, which the app reads from the database. The emulator is offline, so follow
the steps of the import video below (the same local server serves `firebase/catalogue/exampleRubrics.v1.json`) and make
`videos/rubrica.LANGUAGE.json` instead. Being a development build, it says "Development" on every screen: for a video to
publish, make `DevelopmentMark` return early while recording and never commit that.

## The import video
The emulator is offline, so this video reads an invented catalogue from your computer. Do this in a checkout used only
for videos:
1. In the terminal that builds: `export GRADINGSCALE_BASE_URL=http://127.0.0.1:8099/`.
2. From the repository root: `mkdir -p androidApp/src/debug && cp tools/tutorial-videos/import-demo/AndroidManifest.xml androidApp/src/debug/`
3. Build without `-Pgradingscale.env=production`, which refuses that address; so this video shows the word "Development".
   Then `export APP_PACKAGE=de.felixlf.gradingscale.dev`, run `python3 catalogue.py` in a second terminal, then make `videos/importar.es.json`.
4. Delete the copied manifest and unset the variables.

## Status
The scripts are approved in Spanish; English and German are translations of them. Nothing is published yet.
`APP_APK` names another APK than the one in `androidApp/build`, to record with a build made earlier. The import
video (`importar.es.json`) is the earlier short draft and exists only in Spanish.

## Videos with accounts (`compartir`, `sincronizar`)

Nothing real is touched: accounts and shared rubrics live in local Firebase emulators, with an invented account.

1. Temporary, never commit: let the app use the Auth emulator (`accountAuthEmulator` in `AccountAuth.kt` and
   `Firebase.auth.apply { useEmulator("127.0.0.1", 9199) }` in `authDi.android.kt`), allow clear text traffic with the
   manifest of `import-demo`, and hide the "Development" mark (`DevelopmentMark.kt`).
2. Build with `-Pgradingscale.accountFeatures=true` and `GRADINGSCALE_BASE_URL` and `GRADINGSCALE_SHARED_URL` set to
   `http://127.0.0.1:9010/?ns=demo-gs`, `GRADINGSCALE_TEST_ACCOUNTS=demo.teacher@example.com`, and
   `GRADINGSCALE_CONFIG_DIR` set to an empty folder, so that no real address ends up in the app.
3. `(cd accounts && firebase emulators:start --project demo-gs)`
4. Before every video: `python3 accounts/seed.py`, then `adb -s $SERIAL reverse tcp:9010 tcp:9010` and the same for 9199.
5. `APP_PACKAGE=de.felixlf.gradingscale.dev APP_APK=... python3 make.py videos/compartir.es.json`

Two things in a script serve these videos: `setup` is a list of steps run before the recording (signing in), and a line
with `"device": "colleague"` starts on a clean phone without rubrics; the switch is cut out of the video.

### The computer of `sincronizar`

`computer` in a script holds commands which prepare the web app, and a step with `"on": "computer"` goes to it: a click
at a point of the page (720 x 800 CSS pixels), `text` or `sleep`. `web.py` shows the page in a window in place of the
phone. `paste` types a whole string at once, and `"classes": true` gives the phone one class with invented students.

- The phone build also needs a made-up web client in `GRADINGSCALE_CONFIG_DIR` (`development/google-services.json`, an
  `oauth_client` of type 3) and `GRADINGSCALE_WEB_APP_URL=http://127.0.0.1:8088`, or the Google button is missing.
  The button is shown, never tapped.
- Web app: `GRADINGSCALE_CONFIG_DIR=... ./gradlew :composeApp:wasmJsBrowserDevelopmentExecutableDistribution
  -Pgradingscale.accountFeatures=true` with the same addresses as above. Its `development/firebase-config.js` points to
  the emulators (`app.auth().useEmulator('http://127.0.0.1:9199')` after `initializeApp`) and has a made-up
  `googleClientId`; copy it into the distribution folder too.
- Serve it on this computer: `python3 -m http.server 8088 --bind 127.0.0.1` in
  `composeApp/build/dist/wasmJs/developmentExecutable`. `google-chrome-stable` and `node` are needed, port 9333 free.
- The web app sometimes fails after signing in (`cannot start a transaction within a transaction` in its console) and
  its lists keep loading for ever. Watch the frames of the computer and record that video again; it happened in about
  half of the tries with a browser without data, and far more often when the browser had a class of its own, which is
  why the scripts do not show "Combine both".
