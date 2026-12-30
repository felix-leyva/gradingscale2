# :feature:settings:impl — the settings window

## Purpose
"Settings": the privacy policy and the version of the app, a sheet on phones and a dialog in wide windows (#396).

## Public surface
- `settingsFeatureModule` (Koin): the only public symbol; binds `SettingsWindowEntry`. Everything else is `internal`.

## How it works
Code in `src/commonMain/kotlin/de/felixlf/gradingscale2/`: Compose in `features/settings/`, DI in `feature/settings/di/`.
- `SettingsContent` scrolls as a whole. A new section stands in its `Column`, between the title and the privacy row.
- Nothing is stored yet, so there is no UIModel and no ViewModel. A section that stores something brings its own.
- The version is `BuildConfigs.VERSION_NAME`, the one people see in the store, on every platform.
- "Close" is a button in the dialog only.

## Depends on / used by
- Depends on `:feature:settings:api`, `:core:domain`, `:core:ui`. Used by `:composeApp`. Never on anything of accounts or sync (`ReleaseSwitchTest` opens the window in a default build).

## Verify
`src/jvmTest`; `SettingsPreviewRenderTest` renders only when `PREVIEW_OUTPUT_DIR` is set.
```bash
./gradlew :feature:settings:impl:jvmTest :composeApp:jvmTest  # SettingsEntryPointsTest looks at every tab
./gradlew :feature:settings:impl:ktlintCheck :feature:settings:impl:compileKotlinWasmJs  # ktlintCheck exits 0 with violations: read the output
```
