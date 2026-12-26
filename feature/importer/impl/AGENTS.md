# :feature:importer:impl — import of remote grade scales

## Purpose
Lists ready-made grade scales by country from the remote API, previews one and copies it into the local database.

## Public surface
- `importerFeatureModule` (Koin): the only public symbol; binds `ImporterScreenEntry`. Everything else is `internal`.

## How it works
- Flow: `ImportScreen` → `ImportViewModelWithEvents` → `ImportUIModelWithEvents.sendCommand(ImportCommand)` → `ImportUIState`. UIModel in `src/commonMain/kotlin/de/felixlf/gradingscale2/entities/features/import/`.
- The list (`GetRemoteGradeScalesUseCase`) loads once when the state is first produced; `Refresh` retries. `OpenImportDialog` fetches one `GradeScaleDTO`, `ImportGradeScale` saves it and shows a snackbar.
- Saving is `ImportRemoteGradeScaleIntoDbUseCase` (`:core:usecases:impl`): new random ids, `totalPoints` 10, a taken name gets " - <country>" then " (n)"; empty or out-of-0..1 grades are refused.
- `isImporting` blocks a double submit. The country filter is applied in the state (`shownCountryGradingScales`), not by a new request.
- A refused or failed save (`None`) sets `ImportUIState.saveFailed`: the dialog stays open with a message (a polite live region), and "Yes" retries. It is set only while the dialog still shows the scale that was saved.
- `CountryFilter` lists "All countries" first (sends `SelectCountry(null)`) and always passes `DropboxSelector` a selection, so restored text never outlives the UIModel's filter.
- The preview formats thresholds with `fractionToPercentText()` (half up), as the Grade Scales list does.
- `ImportDialogContent` holds the dialog title and scrolls it with the grades, so buttons and the failure message stay on screen with large text on a phone held sideways.
- Load errors go to `TrackErrorUseCase` and into `ImportUIState.error`, which replaces the whole screen with a retry view (also when only opening the dialog failed).

## Depends on / used by
- Depends on: `:feature:importer:api`, `:core:domain`, `:core:usecases:api`, `:core:presentation`, `:core:ui`.
- Used by: `:composeApp` only (`/composeApp/src/commonMain/kotlin/de/felixlf/gradingscale2/di/MainModule.kt` includes the Koin module). No other feature depends on it.

## Verify
Tests: `src/commonTest/kotlin/de/felixlf/gradingscale2/entities/features/import/ImportUIModelTest.kt` with `FakeTrackerUseCase`; Compose UI tests in `src/jvmTest/kotlin/de/felixlf/gradingscale2/features/import/`.
```bash
./gradlew :feature:importer:impl:jvmTest :feature:importer:impl:testAndroidHostTest
./gradlew :feature:importer:impl:ktlintCheck :composeApp:compileKotlinJvm  # ktlintCheck exits 0 with violations: read the output
```

## Gotchas and open work
- Still Molecule; state holds a `StringResource`. `ImportUIEvent` has no members and the events channel is unused.
- The package is named `import` (`features.import`, `entities.features.import`).
