# :feature:weightedcalculator:api — entry point of the weighted grade calculator

## Purpose
The contract through which the app shell shows the weighted grade calculator screen without seeing its implementation.

## Public surface
- `WeightedCalculatorScreenEntry` (`fun interface`): `@Composable operator fun invoke(modifier, onOpenSettings)`, the whole screen. `onOpenSettings` opens the settings of the app (#396); the app passes null where the navigation rail has the button already. Declared in `src/commonMain/kotlin/de/felixlf/gradingscale2/feature/weightedcalculator/api/WeightedCalculatorFeatureApi.kt`.

## How it works
- `:feature:weightedcalculator:impl` binds it as a Koin `single`; `composeApp` gets it with `koinInject` in `/composeApp/src/commonMain/kotlin/de/felixlf/gradingscale2/navigation/NavEntryProvider.kt`.
- The screen is a main tab: it has no route class, and the shell's scaffold passes the padding in `modifier`.

## Depends on / used by
- Depends on: no project modules. The `kmp-compose-feature-api` plugin adds Compose runtime/UI, Navigation 3 and kotlinx.serialization.
- Used by: `:feature:weightedcalculator:impl` (implements it) and `:composeApp` (injects it through Koin and places it in navigation).

## Verify
No test source sets here. A signature change breaks `impl` and `composeApp`, so compile and test them too.
```bash
./gradlew :feature:weightedcalculator:api:compileKotlinJvm :feature:weightedcalculator:api:compileKotlinWasmJs :feature:weightedcalculator:api:ktlintCheck  # exits 0 with violations: read the output
./gradlew :feature:weightedcalculator:impl:jvmTest :composeApp:jvmTest
```

## Gotchas and open work
- UIState, commands and the UIModel are not here: they are `internal` in `impl`. This module holds only the entry, and it needs Compose for it.
