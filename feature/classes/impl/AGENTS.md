# :feature:classes:impl — classes and students

## Purpose
The part Classes (#46): list of classes, one class with its members, all students, and the New class / Edit class / Add students (#47) windows.

## Public surface
- `classesFeatureModule` (Koin): the only public symbol; binds the five entries of `:feature:classes:api`. Everything else is `internal`.

## How it works
Code in `src/commonMain/kotlin/de/felixlf/gradingscale2/`: logic in `entities/features/classes/`, Compose and ViewModels in `features/classes/`, DI in `feature/classes/di/`.
- Three UIModels, pure Kotlin (`combine` + `stateIn`, no Molecule): `ClassesUIModel` (list, desktop selection, create), `ClassUIModel` (one class, including Add students), `AllStudentsUIModel` (table, open student, delete). ViewModels delegate to them.
- Each owns a main-immediate scope made by a `provide*UIModel` function in `ClassesFeatureModule.kt`.
- Command handlers read `stored` and `local` flows, never `uiState` (it lags). Writes live in scope-free collaborators (`ClassMemberActions`, `ClassLifecycleActions`, `StudentActions`, `ClassCreator`) with their Undo snackbars.
- Names save on every keystroke: `NameWriters` / `SerializedLatestWriter` write in order, keep the last value on cancel, and `NameDraft` stops late database echoes undoing typing.
- `ClassUIModel` is reused across classes: `Load(id)` resets local state and bumps `visit`; async results check it. `ClassPane` shows Loading until the state's id matches.
- Matching and parsing of names are domain code (`StudentNameMatcher`, `StudentNameParser` in `/core/domain`), so preview, hint and write agree.
- A student's evaluation row shows "1 grade can't be read" in the error colour for `StudentGradingStatus.Unreadable`.
- The percentage beside a grade (`StudentEvaluationItem.percentText`) comes from `ResultRounding` with the scale of its evaluation (#398). `AllStudentsUIStateBuilder` writes it; the setting changes an open student at once.
- A failed removal from a class (`RemoveClassMemberError.Failed`) shows `saveFailed`; `NotMember` stays silent.
- "Export grades" (sheet row, desktop button) is disabled with a reason while no evaluation uses the class.
- Classes are archived, never deleted (#269): no screen offers it, only the Undo of "New class" takes one back. Delete student first asks with 0; grades turn it into a confirmation with their count.
- Texts: UIModels emit `UiText` through `ClassesTexts`; `ComposeClassesTexts` maps them to resources (some are `rubric_*` strings).
- Layout: `currentAdaptiveLayout()` picks Phone or Desktop. Window choice (`ClassesOverlay`, `ClassOverlay`) is view state, not UIState.
- A member of a class opens the student (#403): `MemberRow` / `MemberTableRow` report `onOpenStudent`, and `ClassScreen`, `ClassesScreen` (desktop, for its `ClassPane`) or `EditClassWindow` shows `ClassStudentWindows`, a sheet or a dialog. Which student is open is `AllStudentsUIModel.selectedId` of a second, **keyed** `AllStudentsViewModel`: `AllStudentsPane` has the unkeyed one in the same store, and with that a tap in a class would open the student there too. Do not add a second "open student" state to the screens. `EditClassWindow` shows one window at a time: the student replaces it, as Add students does, and it clears the selection when it goes away.
- Help marks (#352): marked are "New class" (the pill of the footer, or the button in the desktop header) and "All students" (`AllStudentsCard`, or its item in `ClassesDesktopNav`), once the list is loaded; the "?" stands in the `ListTopBar`, on desktop before "New class". The phone list is a scrolling `Column` and must not become lazy: "All students" is below all classes, and the marks would not start while it is scrolled away.
- Snackbars: screens and Edit class host `AppSnackbarHost` themselves, panes never, so `composeApp` passes none for these routes. On the phone, the open student sheet hides the screen's host: `AllStudentsScreen` then omits it and `StudentWindows` draws one over the student in the sheet (none over the delete confirmation, whose buttons it would cover). A student opened from a class does the same on both layouts: `ClassScreen` and `ClassesScreen` omit their host while `selected != null`.

## Depends on / used by
- Depends on: `:feature:classes:api`, `:core:domain`, `:core:usecases:api`, `:core:presentation`, `:core:ui`, Material3 adaptive, navigationevent-compose.
- Used by: `:composeApp` only. The rubric feature reaches its windows through lambdas that `composeApp` passes in.

## Verify
`src/commonTest` (UIModels, builders, fakes in `ClassesTestFixtures`, Koin graph in `ClassesFeatureModuleTest`) and `src/jvmTest` (Compose UI tests: keyboard, insets, semantics, windows; `ClassesTestWorld` is the real module on in-memory tables).
```bash
./gradlew :feature:classes:impl:jvmTest :feature:classes:impl:testAndroidHostTest
./gradlew :feature:classes:impl:ktlintCheck :composeApp:jvmTest  # ktlintCheck exits 0 with violations: read the output
# Renders are opt-in (*PreviewRenderTest); without the variable they render nothing
PREVIEW_OUTPUT_DIR=/tmp/renders ./gradlew :feature:classes:impl:jvmTest --tests '*PreviewRenderTest' --rerun
```

## Gotchas and open work
- Package roots differ by one letter: `feature/classes/di` (singular) vs `features/classes` (UI) vs `entities/features/classes` (logic).
- A new UIModel constructor parameter must be added to its `provide*` function too.
- Text fields own their text while typing (`rememberSyncedTextFieldState`; `PasteNamesField` is never written back). Do not push state back into them naively.
- A clear can fall between two compositions and leave the query unchanged for the screen, so `QuickAddField` also follows `QuickAddState.clearCount`.
- Quick add clears the query before its write (about 0.4 s on web): `ClassQuickAdd` queues the writes, puts the text of a failed one back into a blank field, names all failed ones of a class in one snackbar once its last write ends, and holds pending and failed names outside `ClassLocalState`, so a `Load` does not forget them.
- Desktop and web give a `clickable` the focus on press. A quick-add row leaves with its own add, so it uses `leaveFocusOnPress`; after a keyboard add `QuickAddSuggestions` moves the focus to the field (#217).
- `NewClassWindow` calls exactly one of `onCreated` / `onDismiss`, waiting for a running create; keep that when changing events.
- KDoc tags such as "OQ-6 A" mark design decisions of the ticket; do not reverse them silently.
