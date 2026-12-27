# :feature:export:impl — the export window

## Purpose
The three steps of "Export my data" (#134): choose the files, saved, not finished.

## Public surface
- `exportFeatureModule` (Koin): the only public symbol; binds `ExportWindowEntry`. Needs `ExportFileSaver` (`:composeApp`) and the export use cases. Everything else is `internal`.

## How it works
Code in `src/commonMain/kotlin/de/felixlf/gradingscale2/`: logic in `entities/features/dataexport/`, Compose and the ViewModel in `features/dataexport/`, DI in `feature/export/di/`.
- `ExportUIModelImpl` keeps the state; `ExportAttempt` does one press of "Export" or "Try again": `ExportFilesBuilder` reads, the saver saves, and the outcome becomes an `ExportStep`.
- Files are built before the first system dialog opens. If only one can be read, that one is saved.
- What a step says, in this order: a failed save, a failed read, a cancel. A cancel alone is no error (nothing saved = back to the form, some saved = `Saved` with the rest named). `Failed` names every file that was not saved, whatever its reason.
- "Try again" saves only the files that are still missing; the saved ones stay listed.
- The window never claims more than the saver knows (`SavedPlace`): a browser is "downloading", iOS "handed over". `isOlderFileIncomplete` adds the warning that a replaced file may be damaged.
- `ExportSummary` (the counts) is read once per window and may be missing: then the row has no counts and the export still works.
- The CSV dialect follows the decimal separator of the device (`csvDialectFor`), read at the press.
- Pupil data: never log a file name, path, exception or content, nor the UI state, which holds file names.
- The ViewModel is `dialogScopedViewModel`, so closing the window ends an export. State is not saved: after the process ended the form is fresh.

## Depends on / used by
- Depends on `:feature:export:api`, `:core:domain`, `:core:usecases:api`, `:core:presentation`, `:core:ui`. Used by `:composeApp`.

## Verify
`src/commonTest` (UI model with `FakeExportFileSaver`, dialect) and `src/jvmTest` (window, renders).
```bash
./gradlew :feature:export:impl:jvmTest :feature:export:impl:testAndroidHostTest
./gradlew :feature:export:impl:ktlintCheck :feature:export:impl:compileKotlinWasmJs  # ktlintCheck exits 0 with violations: read the output
PREVIEW_OUTPUT_DIR=/tmp/renders ./gradlew :feature:export:impl:jvmTest --tests '*PreviewRenderTest' --rerun
```

## Gotchas and open work
- The file name and columns belong to `:core:usecases:impl`; the column titles are strings here (`GradesCsvTexts.kt`), as they are translated.
- At 320 dp with 200 % text the title "Your files are downloading" breaks inside its last word.
