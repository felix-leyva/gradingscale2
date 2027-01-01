# :feature:importer:impl — public grade scales, example rubrics and what teachers shared

## Purpose
Lists ready-made grade scales from the remote API, previews one and copies it into the local database; the same for the example rubrics (#350). Where the build offers sharing it also lists and previews shared scales and rubrics, and imports them as copies.

## Public surface
- `importerFeatureModule` (Koin): the only public symbol; binds `ImporterScreenEntry`. Everything else is `internal`.

## How it works
- `SharingAvailability` decides the screen (`ImporterFeatureModule.kt`): with the release switch off (#225) or without a server it is `PublicImportScreen`, with the old `ImportScreen` and the example rubrics as its two parts; else `SharedImportScreen`. Releases without accounts (2.0, desktop, iOS) have the switch off, so they show the old one.

### The old screen, and the "Official" rows of the new one
- Flow: `ImportScreen` → `ImportViewModelWithEvents` → `ImportUIModelWithEvents.sendCommand(ImportCommand)` → `ImportUIState`. UIModel in `src/commonMain/kotlin/de/felixlf/gradingscale2/entities/features/import/`.
- `PrivacyPolicyLink` (`:core:ui`) sits below the screen in every state: Google Play requires the policy to be reachable in the app (#262). The new screen (below) has it at the end of the shared list, beside "Sharing rules" and "Hidden and blocked" (`SharedLinks`).
- The list (`GetRemoteGradeScalesUseCase`) loads once when the state is first produced; `Refresh` retries. `OpenImportDialog` fetches one `GradeScaleDTO`, `ImportGradeScale` saves it and shows a snackbar.
- Saving is `ImportRemoteGradeScaleIntoDbUseCase` (`:core:usecases:impl`): new random ids, `totalPoints` 10, a taken name gets " - <country>" then " (n)"; empty or out-of-0..1 grades are refused.
- `isImporting` blocks a double submit, `isOpening` a second tap on a row while one scale is being fetched. The country filter is applied in the state (`shownCountryGradingScales`), not by a new request.
- A refused or failed save (`None`) sets `ImportUIState.saveFailed`: the dialog stays open with a message (a polite live region), and "Yes" retries. It is set only while the dialog still shows the scale that was saved.
- `CountryFilter` lists "All countries" first (sends `SelectCountry(null)`) and always passes `DropboxSelector` a selection, so restored text never outlives the UIModel's filter.
- Help marks (#352): `CountryFilter` and the list (`ImportGradeScalesList`) are marked and the "?" stands beside the filter, only while the list has scales: not while it loads, after an error or with an empty catalogue. `SharedImportScreen` has no marks.
- The preview formats thresholds with `fractionToPercentText()` (half up), as the Grade Scales list does.
- `ImportDialogContent` holds the dialog title and scrolls it with the grades, so buttons and the failure message stay on screen with large text on a phone held sideways.
- An entry may name its `source` and the day it was `checked`: `CatalogueSourceLine` shows them above the grades. It is remote text, so `catalogueSource()` accepts only a plain https address and the link text is its host. Nothing of it is stored by the import.
- Load errors go to `TrackErrorUseCase` and into `ImportUIState.error`. The old screen replaces itself with a retry view (also when only opening the dialog failed, `openFailed`); the new one keeps its list and shows a failed open as a dialog.


### Example rubrics (#350)
- Screen in `features/import/examples/`, state in `entities/features/examples/`. `PublicImportScreen` is stateless: it composes only the part of `ImportPlace` in view, so the examples are asked for when that part first shows. `SharedImportScreen` lists them too (below); both open `ExampleRubricModal`, which also passes the finished import on. Both screens use the part selector `ImportPartSelector`, which stacks the parts where a word would break in a segment (German, large text). The public screen also stacks where the check would lose its place beside the word; the shared one only where the word itself would break (#421).
- `ExampleRubricsUIModel` (plain flows) asks `ExampleRubricApi` in the language of `AppLanguage`. Nothing stored on the server is `Empty`, any error is `Failed`; both offer Retry.
- The preview names the scale of the copy: the last selected one, else the first. The import takes the one shown (`ImportExampleRubricUseCase` refuses it when it is gone). One import runs at a time.
- An import has no snackbar: `Imported` goes to `onOpenCopy`, and the editor with the new rubric is the confirmation. It is not sent when the preview was closed meanwhile; the copy is then in the list.
- "Not official" (`ExampleRubricNotice`, `:core:ui`) and `PrivacyPolicyLink` must stay. No help marks and no "?" in this part.
- On a phone on its side the part selector takes a row from the scale list, so it drops its margin there.

### Example rubrics beside shared ones (#395)
- `ExampleRubricsHost` gives `SharedImportScreen` the examples and their modal. It collects them only while the Rubrics part is in view, so the scales part asks for nothing.
- `exampleSection` stands above "Shared by teachers", as "Official" does in the other part. `Empty` (none on the server, or none for the search: `ExampleListState.matching`) shows no section. The country does not filter them.
- "Nothing found" shows only if `SharedScreenState.mayHaveOwnOffer` is false: no match in the official scales or the examples of this part, and none still loading or failed.
- They are not what teachers shared: no sharing rules, no report, hide or block, no "Open mine". The preview is the modal on a wide window too, not the side pane.

### Shared scales and rubrics (#128)
- Screen in `features/import/shared/`, state in `entities/features/shared/`: `SharedImportUIModel` (plain flows) reads the `SharedCatalog` port. The old UIModel still loads the public scales and runs their import dialog.
- A list is read once per (part, country) and kept while the ViewModel lives; Retry reads again. The text search filters what was read, in both sections.
- The server has no flag for official scales: "Official" is the public list of the old API (`OfficialScales.kt`), matched by country name. Scales filed under a name that is no country (for example "International") show for every country.
- `SharedPreviewBuilder` turns a `SharedItem` into rows, with the same level and descriptor rules as the rubric screens.
- The part and country come from `ImportPlace`, the preview is ViewModel state. Back closes the descriptors, then the preview.

### Report, hide and block (#298)
- "Report or block" in the preview header (a flag on a phone, with its words on a wide window) opens the menu `composeApp` passes to `ImporterScreenEntry` as `ModerationSlots`; without them there is no button and no "Hidden and blocked". `SharedModerationHost` shows the chosen window only while its preview does: the preview is not saved across process death. This module knows nothing of `:feature:sharing`.
- `SharedModeration` hides, blocks and takes back through the use cases, with "Undo" in the snackbar. Nothing is sent: `FakeSharedCatalog` fails on any report.
- `SharedStateBuilder` leaves out what is hidden or blocked (list, preview) after the text search, so `hiddenCount` counts only what this search would have found. The state waits for the stored lists: nothing blocked shows, not even for a moment. `SharedReader` keeps the full lists, so "Undo" asks nothing.
- "Hidden and blocked" covers the list inside the tab on a phone and is a dialog on a wide window. A failed "Show" or "Unblock" is said in it (`ModerationLists.hasFailed`), because a snackbar would be behind the dialog. It holds both parts and every country. The phone screen is no modal, so it is wrapped in `ScreenReaderStep` for TalkBack to start at its title (#406, `HiddenAndBlockedScreenTest`).
- "Official" rows cannot be reported, hidden or blocked.

### Sharing rules (#298)
- No shared item opens before the rules are accepted: `Open` reads the stored version (`GetAcceptedSharingRulesUseCase`) and, if it does not count, holds the id in `awaitingRules` without fetching; `SharingRulesStep` then shows the app's `rulesWindow`. `RulesAccepted` opens that item, `RulesDismissed` none, and another part or country forgets it. "Official" rows are not gated: they are not what teachers shared.
- The "Sharing rules" link opens the same window to read only.

### Importing a copy (#129)
- `SharedImportBar` sends `Import`; `SharedImporter` runs `ImportSharedItemUseCase` on the ViewModel scope, one import at a time, and the import buttons are off meanwhile. Leaving the tab clears the ViewModel and cancels it (the write is one transaction: all or nothing). The use case fetches again, so a removed share cannot be imported.
- Success closes the preview and sends `SharedImportEvent.Imported`, which the screen passes to the entry's `onImported`. It is not sent when the teacher has opened something else meanwhile.
- `SharedCopyStates` says what the teacher has already: the newest copy imported from this share (`GetImportedItemsUseCase` lists the newest first), else (grade scales only) an own scale with the same name and grades. Then the bar offers "Open mine" and "Import again"; "Open mine" goes out through `onOpenCopy`.
- For a rubric whose scale the teacher has already (`SharedScaleMatch`), the preview says that it is not added twice.

## Depends on / used by
- Depends on: `:feature:importer:api`, `:core:domain`, `:core:usecases:api`, `:core:presentation`, `:core:ui`.
- Used by: `:composeApp` only (`/composeApp/src/commonMain/kotlin/de/felixlf/gradingscale2/di/MainModule.kt` includes the Koin module). No other feature depends on it.

## Verify
Tests: `src/commonTest/kotlin/de/felixlf/gradingscale2/entities/features/` (`import/`, `examples/` with `FakeExampleRubricApi`, and `shared/` with `FakeSharedCatalog` and `FakeModerationStore`); Compose UI tests in `src/jvmTest/kotlin/de/felixlf/gradingscale2/features/import/`.
```bash
./gradlew :feature:importer:impl:jvmTest :feature:importer:impl:testAndroidHostTest
./gradlew :feature:importer:impl:ktlintCheck :composeApp:compileKotlinJvm  # ktlintCheck exits 0 with violations: read the output
```

## Gotchas and open work
- The old UIModel is still Molecule and its state holds a `StringResource`. `ImportUIEvent` has no members and the events channel is unused.
- The package is named `import` (`features.import`, `entities.features.import`).
