# :feature:settings:impl — the settings window

## Purpose
"Settings": which percentage the calculators fill in for a chosen grade (#397), the privacy policy and the version of the app, a sheet on phones and a dialog in wide windows (#396).

## Public surface
- `settingsFeatureModule` (Koin): the only public symbol; binds `SettingsWindowEntry`. Everything else is `internal`.

## How it works
Code in `src/commonMain/kotlin/de/felixlf/gradingscale2/`: `SettingsUIModel` (plain flows) in `entities/features/settings/`, Compose in `features/settings/`, DI in `feature/settings/di/`.
- `SettingsContent` scrolls as a whole. A new section stands in its `Column`, between the title and the privacy row.
- One `SettingsUIModel` for the whole window. What is selected comes from the storage only: nothing before it is read, and the old option after a failed write. A choice is stored even if the window closes at once.
- `ChosenGradeSection`: the percentages beside the options come from `CalculationStrategies` on `ChosenGradeExample`, so the window cannot promise what the calculators do not do. Never write such a number into a text. They follow the chosen decimals (#398), "Highest percentage" itself too; `startText` and `nextText` are thresholds and do not.
- The version is `BuildConfigs.VERSION_NAME`, the one people see in the store, on every platform.
- "Close" is a button in the dialog only.

## Depends on / used by
- Depends on `:feature:settings:api`, `:core:domain`, `:core:usecases:api`, `:core:presentation`, `:core:ui`. Used by `:composeApp`. Never on anything of accounts or sync (`ReleaseSwitchTest` opens the window in a default build, with fakes for the two settings use cases, because sync shares their store).

## Verify
`src/jvmTest`; `SettingsPreviewRenderTest` renders only when `PREVIEW_OUTPUT_DIR` is set.
```bash
./gradlew :feature:settings:impl:jvmTest :composeApp:jvmTest  # SettingsEntryPointsTest looks at every tab, ChosenGradeInAppTest at both calculators
./gradlew :feature:settings:impl:ktlintCheck :feature:settings:impl:compileKotlinWasmJs  # ktlintCheck exits 0 with violations: read the output
```
