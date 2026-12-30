# :feature:gradescales:api — entry point of the grade scale list

## Purpose
The contract through which the app shell shows the grade scale list and editor screen without seeing its implementation.

## Public surface
- `GradeScalesScreenEntry` (`fun interface`): `@Composable operator fun invoke(modifier, shareWindow, scaleToShow, onScaleShown, onOpenSettings)`, the whole screen; `shareWindow` (the app passes the sharing feature's window for a scale id) is null where nothing can be shared. `scaleToShow` (an imported copy) asks the list to select that scale; it calls `onScaleShown` once it has. `onOpenSettings` opens the settings of the app (#396); the app passes null where the navigation rail has the button already. Declared in `src/commonMain/kotlin/de/felixlf/gradingscale2/feature/gradescales/api/GradeScalesFeatureApi.kt`.

## How it works
- `:feature:gradescales:impl` binds it as a Koin `single`; `composeApp` gets it with `koinInject` in `/composeApp/src/commonMain/kotlin/de/felixlf/gradingscale2/navigation/NavEntryProvider.kt`.
- The screen is a main tab: it has no route class, and the shell's scaffold passes the padding in `modifier`.

## Depends on / used by
- Depends on: no project modules. The `kmp-compose-feature-api` plugin adds Compose runtime/UI, Navigation 3 and kotlinx.serialization.
- Used by: `:feature:gradescales:impl` (implements it) and `:composeApp` (injects it through Koin and places it in navigation).

## Verify
No test source sets here. A signature change breaks `impl` and `composeApp`, so compile and test them too.
```bash
./gradlew :feature:gradescales:api:compileKotlinJvm :feature:gradescales:api:compileKotlinWasmJs :feature:gradescales:api:ktlintCheck  # exits 0 with violations: read the output
./gradlew :feature:gradescales:impl:jvmTest :composeApp:jvmTest
```

## Gotchas and open work
- UIState, commands and the UIModel are not here: they are `internal` in `impl`. This module holds only the entry, and it needs Compose for it.
