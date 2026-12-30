# :core:ui — Theme, shared composables, strings and UI services

## Purpose
The design system and everything Compose that two or more features share, including all string resources and `drawable/google_g.png`, Google's official logo (taken from its branding assets; do not tint or redraw it).

## Public surface
Sources are in `src/commonMain/kotlin/de/felixlf/gradingscale2/`; the names below are its subpackages.
- `theme`: `AppTheme`, `MaterialTheme.rubricColors` / `gradeColors`, `LocalHazeState`, `isDarkTitleShown()`.
- `uicomponents.adaptive`: `AdaptiveLayout`, `AdaptiveModal`, `AppModalBottomSheet`, `ModalMotion`, `ConfirmContent`, `AppSnackbarHost` (draws an icon for `IconSnackbarVisuals`), `EditingTopBar`, `ListTopBar`, `ListTopBarExtras`, `ListNotice`, `TitleWithContext`, `LabeledTextField`, `AppSegmentedButtonRow`, `KeyboardRoom`, `keepAboveKeyboard()`, `LocalContentWidth`, `SidePanel` (#122: a modal panel beside the navigation rail, bottom-aligned, no scrim or animation; `SidePanelSurface` is its drawing for previews and renders).
- `uicomponents.country`: `CountrySelector` (field plus searchable list in a sheet or dialog), `Countries` / `CountryOption` (ISO 3166-1, English names), `deviceCountryCode()` (null when unknown). The Import tab (#128) and the share form (#130) use them when a sharing server is configured.
- `uicomponents.sharing`: `SharingContactLine` with `AppContact.EMAIL` (`uicomponents`; the address of the app, not a personal one), for every place where public content is shared or reported (#131).
- `uicomponents.account`: `AccountAvatarButton`, `AccountRailItem`, `AccountIndicator`, `AccountNotice`, `SignInExpiredNotice`, `EmailField`, `PasswordField` (the caller owns a non-saveable state). `:feature:account` uses them; they show only with the release switch on.
- `uicomponents.export`: `ExportSaveErrorText` and `ExportErrorText`, why a table did not get out of the app; beside the buttons, which try again.
- `uicomponents` (`RadioCard`, `CheckboxRow` (box, title and hint as one tap target), `importedFromText`, `EmptyStateContent`, grade scale selectors, `CalculatorTextField`, `DropboxSelector`, `FormFactorPreviews`, `AppContact`, `classText` ("Class 9b"; a name that holds the word stands alone), `uicomponents.rubric` (`LevelBadge`), `uicomponents.uitext` (`uiTextOf`, `asString()`, `resolveString()`, `nameOrMissing`).
- `uicomponents.screenreader`: `screenReaderTitle()` for the title of a modal or of a step in it; `LocalIsScreenReaderOn` for tests.
- `uicomponents.coachmark` (#351): help marks. `Modifier.coachMarkAnchor(CoachMarkTarget)` marks an element, `CoachMarkHelpButton` is the "?" of a screen, `coachMarksOf(CoachMarkScreen)` holds all marks with their texts; `CoachMarkLayer` draws them over the app (used by `CoachMarkHost` of `:composeApp`, which provides `LocalCoachMarks`).
- `utils`: `ObserveAsEvents`, `rememberSyncedTextFieldState`, `textFieldManager`, `gradedPointsText`, `dialogScopedViewModel`, `onPreviewTab`, `deviceDecimalSeparator()`, `rememberDeviceDecimalSeparator()`, `LocalDecimalSeparator` with `localizedDecimals()` / `withDecimalSeparator()`.
- `entities.usecases`: `ShowSnackbarUseCase` (`StringResource`, awaits result), `ShowTextSnackbarUseCase` (`UiText`, fire and forget with Undo).
- `coreUiModule` (`src/commonMain/kotlin/de/felixlf/gradingscale2/core/ui/di/CoreUiModule.kt`): `SnackbarHostState`, both snackbar use cases, `ResourceGradeScaleGenerator`.

## How it works
- `AdaptiveLayout` is Desktop only if content width ≥ 840 dp and window height ≥ 480 dp, so a phone on its side stays Phone. `AdaptiveModal` picks dialog or sheet from it.
- `ListTopBar` also shows what the app hands it through `LocalListTopBarExtras` (account button, notice), so the screens need no parameter for it. The title does not scroll: the notice is hidden in windows lower than 480 dp, and `AccountNotice` turns into a compact one where window height / font scale is below 480 dp.
- `LocalListNotice` (#120): a list which may be empty on a new device wraps its body with it, if not null. So far the evaluations list.
- A floating label stands half above its `CalculatorTextField`, so a clipping parent needs that room. A wrapped one stands twice as high: pass `labelMaxLines = 1` where the room is for one line (`GradeScaleSelectorDropdown` does).
- Use `AppModalBottomSheet`, not the Material sheet: it handles insets, keyboard room and status bar icons.
- A sheet calls `onDismissRequest` (Back, scrim, swipe) only after it has slid out; a dialog at once. Before anything that cannot be undone, pass a `ModalMotion` and go on only if `awaitRest()` returns true (false after 5 s: nobody can tell, so do nothing and ask again). It compares the sheet with its open place, because Material's `targetValue` still says "open" during a short drag or flick; `recordOpenOffset` repeats Material's anchor (`ModalBottomSheet`, 1.9.0 / 1.4.0), so check it after an update. Material also leaves a sheet "hidden" beside its place when it changes in the last frame of its opening; `AppModalBottomSheet` puts it right unless it was dismissed (`ModalMotionOpeningTest`).
- TalkBack in a modal (#294): `screenReaderTitle()` gives the title the input focus, which TalkBack follows, once the window and the keyboard have been still for 1 s (it drops earlier requests) and only if nothing else in the modal has the focus. It works only inside `AdaptiveModal` / `AppModalBottomSheet`, and only while touch exploration is on; otherwise the title cannot be focused, so Tab and the keyboard are as before. Do not change the sheet's `paneTitle` for this: TalkBack takes it for a new window, drops the focus request and goes to the drag handle.
- An error of `EmailField` / `PasswordField` is announced by `FieldErrorBox`, a live region beside the field. Inside the field it would be silent, because a text field merges its children. A new field with an error under it needs the same.
- Help marks (#351): a mark darkens the window except one frame around all elements of its target, and puts a bubble beside it. While it shows, only the bubble answers taps, keyboard and screen reader. It is a layer in the app's own window and no popup, whose place, keyboard and Back differ between the platforms.
  - An element is marked in the feature that draws it, in every layout it has; two elements may share a target (points, percentage and grade of the calculator). Without `LocalCoachMarks` (previews, tests of one screen) nothing happens. `isReady = false` while it has nothing to explain yet: marks start only when every target of the screen is there.
  - The anchor is a modifier node, not a composable effect: `ListDetailPaneScaffold` keeps a hidden pane composed, and only a node hears that it lost its place.
  - Marks for another screen: a `CoachMarkScreen`, its `CoachMarkTarget`s, the texts in the three `strings.xml`, `coachMarksOf`, the anchors and the "?" in the feature, `coachMarkScreenOf` in `:composeApp`, and `CoachMarkTargetsTest`, which does not compile without the new targets.
- Status bar icons are light in dark theme or while an editing title fills the bar.
- Text fields: `rememberSyncedTextFieldState` ignores late echoes of the user's typing; `textFieldManager` (debounce, commit on blur) serves the calculator, grade scale and weighted calculator screens; in fields that pass `isFocused` it treats a two-decimal rounding or cut of the typed value as an echo and leaves the typing alone, and `settleOnBlur` shows the rendered value once the field is left.
- A percentage shown beside a grade uses `gradedPercentText()` (epsilon, truncated; it and `fractionToPercentText` are in `:core:domain`, same `utils` package); points beside a grade use `GradeScale.gradedPointsText()` (half up, unless that would show another grade); weights and shares round half up.
- `ShowTextSnackbarUseCase` replaces the current snackbar, runs on an app scope so Undo survives a closed screen; call it on the main thread.
- Country codes are what public shares store; the names are a table, not locale data, so all platforms agree. Search also knows common other names (`countryAliases`). The older public grade scales are filed by free names ("USA", "International"), which need a mapping of their own.
- Shipped grade scales come from `src/commonMain/composeResources/files/grade_in_scale.json`, with the id of each scale (`builtin-<n>`) and grade (`builtin-<n>-<slot>`) in the file. They are stored on every device and will be server keys: **never change or reuse a released id**, a new scale or grade gets a new one (`ShippedScaleIdsTest`).
- Strings are in `src/commonMain/composeResources/values/strings.xml` (English, the unqualified folder; Spanish and German in `values-es` and `values-de`. Account, sync, sharing, report and country texts are not translated yet and fall back to English, so are the colour preview titles. A new or changed text updates all three files); `Res` is public, package `de.felixlf.gradingscale2.core.ui.resources`. No screen writes a text as a literal (`HardCodedTextTest` in `:composeApp`). A count is a `<plurals>`; a percent sign is written once (`%`, not `%%`); a count after a preposition has its own `*_after_preposition` plural, as languages with cases need other words there.
- A new language needs `values-xx/strings.xml` here and its entry in `/androidApp/src/main/res/xml/locales_config.xml` and in `CFBundleLocalizations` of `/iosApp/iosApp/Info.plist` (`DeclaredLocalesTest` in `:composeApp`).
- Decimals: UIStates and `:core:domain` keep '.', because their texts are parsed again. A composable localizes the number text (never a name) with `localizedDecimals()`, which reads `LocalDecimalSeparator` ('.' unless the app root provides the device's). `textFieldManager(isNumeric = true)` shows it that way and `NumericInputFilter` takes both signs.

## Depends on / used by
- Depends on `:core:domain`, `:core:presentation`, Material 3 (+ adaptive), Haze. No feature modules, keep it so.
- Used by the nine `:feature:*:impl` modules and `:composeApp`.

## Verify
- `./gradlew :core:ui:jvmTest :core:ui:testAndroidHostTest` (`src/commonTest`; Compose UI and resource tests in `src/jvmTest`).
- Some `jvmTest` tests render PNGs only when `PREVIEW_OUTPUT_DIR` is set.
- `./gradlew :core:ui:ktlintCheck` (exits 0 even with violations: read the output).

## Gotchas and open work
- Compose publishes a secure field's real text as `editableText` (by design, #196). `PasswordField` overrides it with a mask; a new password field must use `PasswordField`, not `OutlinedSecureTextField` directly.
- Compose resources cannot load in `commonTest`; hence the `UiTextResolver` seam and tests in `jvmTest`.
- A new `UiText` type must be handled in both `asString()` and `resolveString()`, else they throw.
- `deviceDecimalSeparator()` on desktop Linux/Unix reads `LC_ALL`, `LC_NUMERIC`, `LANG` itself (Java ignores `LC_NUMERIC`); `-Duser.language` does not override them there.
- `actual`s differ: iOS icons need `/iosApp/iosApp/Info.plist` setting.
- `onPreviewTab` takes Tab over from Compose, so it does itself what Compose does for its own Tab (#277): it switches to `InputMode.Keyboard`, else the next button or row shows no focus highlight after a click. The web has its own version (`src/wasmJsMain`), as Compose passes on no key up of a text field there: it moves the focus once, on key down, and gives the browser's focus to the canvas, else the next button or row hears no keys. JVM tests cannot reach the web part: check a change in a browser. Do not add a DOM key listener for Tab: Compose has queued the same key already, and the focus moves twice.
- `dialogScopedViewModel` uses its own store, cleared on dispose; the harness compose-ui-previews doc describes a random-key version and forbids it.
