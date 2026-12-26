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
- Load errors go to `TrackErrorUseCase` and into `ImportUIState.error`, which replaces the whole screen with a retry view (also when only opening the dialog failed).

## Depends on / used by
- Depends on: `:feature:importer:api`, `:core:domain`, `:core:usecases:api`, `:core:presentation`, `:core:ui`.
- Used by: `:composeApp` only (`/composeApp/src/commonMain/kotlin/de/felixlf/gradingscale2/di/MainModule.kt` includes the Koin module). No other feature depends on it.

## Verify
Tests: `src/commonTest/kotlin/de/felixlf/gradingscale2/entities/features/import/ImportUIModelTest.kt` with `FakeTrackerUseCase`. No UI tests.
```bash
./gradlew :feature:importer:impl:jvmTest :feature:importer:impl:testAndroidHostTest
./gradlew :feature:importer:impl:ktlintCheck :composeApp:compileKotlinJvm  # ktlintCheck exits 0 with violations: read the output
```

## Gotchas and open work
- Still Molecule; state holds a `StringResource`. `ImportUIEvent` has no members and the events channel is unused.
- A refused or failed save (`None`) shows nothing: the dialog just stays open.
- `ImportDialog` prints `(percentage * 100).toInt()`, so 0.57 reads "56%".
- Once a country is chosen the UI offers no way back to all countries (`SelectCountry(null)` is never sent).
- The package is named `import` (`features.import`, `entities.features.import`).
