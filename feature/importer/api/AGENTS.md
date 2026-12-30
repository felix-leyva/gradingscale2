# :feature:importer:api — entry point of the Import tab

## Purpose
The contract through which the app shell shows the Import tab without seeing its implementation.

## Public surface
- `ImporterScreenEntry` (`fun interface`): `@Composable operator fun invoke(modifier, place, onPlaceChange, onImported, onOpenCopy, reportWindow, rulesWindow)`, the whole screen; `onImported` / `onOpenCopy` name the own grade scale or rubric (`ImportPart`, id) which the app has to show. `reportWindow` (part, share code, `onDismiss`) is the app's window to report a shared item; null offers no "Report". `rulesWindow` (`isReading`, `onAccepted`, `onDismiss`) is the app's window with the sharing rules (#298); null offers no link to them and, where sharing is available, opens no shared item. Declared in `src/commonMain/kotlin/de/felixlf/gradingscale2/feature/importer/api/ImporterFeatureApi.kt`.
- `ImportPlace` (`@Serializable`): which `ImportPart` is shown (grade scales or rubrics) and for which country (`null`: the device's).

## How it works
- `:feature:importer:impl` binds it as a Koin `single`; `composeApp` gets it with `koinInject` in `/composeApp/src/commonMain/kotlin/de/felixlf/gradingscale2/navigation/NavEntryProvider.kt`.
- The screen is a main tab: it has no route class, and the shell's scaffold passes the padding in `modifier`.
- The shell owns `ImportPlace` (saved with the navigation state), because the tab is disposed when the teacher leaves it. Without a sharing server the screen ignores it.

## Depends on / used by
- Depends on: no project modules. The `kmp-compose-feature-api` plugin adds Compose runtime/UI, Navigation 3 and kotlinx.serialization.
- Used by: `:feature:importer:impl` (implements it) and `:composeApp` (injects it through Koin and places it in navigation).

## Verify
No test source sets here. A signature change breaks `impl` and `composeApp`, so compile and test them too.
```bash
./gradlew :feature:importer:api:compileKotlinJvm :feature:importer:api:compileKotlinWasmJs :feature:importer:api:ktlintCheck  # exits 0 with violations: read the output
./gradlew :feature:importer:impl:jvmTest :composeApp:jvmTest
```

## Gotchas and open work
- UIState, commands and the UIModel are not here: they are `internal` in `impl`. This module holds only the entry, and it needs Compose for it.
