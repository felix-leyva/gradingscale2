# :core:presentation — UIModel contracts and state production

## Purpose
The base types every screen's presentation logic implements, plus the legacy Molecule state producer.

## Public surface
Types are in `src/commonMain/kotlin/de/felixlf/gradingscale2/entities/uimodel/`.
- `UIModel<State, Command>`: `scope`, `uiState: StateFlow`, `sendCommand`.
- `UIModelWithEvents` / `UIEventDispatcher`: one-off events as `events: Channel` and `eventFlow()`.
- `UiText`: framework-free user text; only `UiText.Dynamic` is here, resource-backed ones are in `:core:ui`.
- `MoleculeUIModel` / `MoleculeUIModelWithEvents`, `StateProducer`: legacy Molecule variants.
- `DefaultStateProducerImpl` (and `AndroidStateProducerImpl` in `src/androidMain`).
- `asState()` extensions on `Flow`/`StateFlow`, used inside Molecule producers.
- `presentationModule` in `src/commonMain/kotlin/de/felixlf/gradingscale2/core/presentation/di/PresentationModule.kt`.

## How it works
Two styles coexist:
- **Plain flows** (use for new code; rubric, classes and account features): the model takes a `CoroutineScope` in its constructor and builds `uiState` with `stateIn(scope, WhileSubscribed(...), initial)`. The feature's DI file creates one main-immediate `SupervisorJob` scope per instance.
- **Molecule** (calculator, gradescales, importer, weightedcalculator features): the model implements `MoleculeUIModel` and assigns `uiState` from `stateProducer { ... }`, a `@Composable` run lazily with `launchMolecule`. `scope` is the producer's.
- `presentationModule` binds `StateProducer` as `factory`, so each model gets its own scope. Android uses `AndroidUiDispatcher` with `RecompositionMode.ContextClock` (recompose once per frame); iOS, desktop and web use `RecompositionMode.Immediate`.
- A platform `ViewModel` passes `uiModel.scope` to the `ViewModel` constructor and delegates to the model, so clearing it cancels the scope.

## Depends on / used by
- Depends on `:core:domain` (`DispatcherProvider`), Compose runtime, Molecule, lifecycle ViewModel, Koin.
- Used by `:core:ui`, the `:feature:*:impl` modules and `:composeApp`.

## Verify
- No test source set; covered by the feature modules' UIModel tests.
- `./gradlew :core:presentation:compileKotlinJvm :core:presentation:compileKotlinWasmJs :composeApp:compileKotlinJvm`
- After changing `StateProducer` or `UIModel`: CI command `./gradlew clean jvmTest testAndroidHostTest assembleDebug`.
- `./gradlew :core:presentation:ktlintCheck` (exits 0 even with violations: read the output).

## Gotchas and open work
- The Molecule-to-flows migration is unfinished (see the split above).
- The harness presentation-uimodel doc is behind the code: it says `UiText` is not merged and `StateProducer` is the only path. Its target `events: Flow` is not implemented; `events` is a public `Channel`.
- No shared test producer: each Molecule feature keeps its own `TestStateProducer` in its `commonTest`.
- Changing `StateProducer` breaks those copies and every Molecule model.
