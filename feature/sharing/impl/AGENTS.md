# :feature:sharing:impl — "Share a copy", "My shared items", "Report or block", sharing rules (#130, #131, #298)

## Purpose
The form that publishes a copy of one grade scale or rubric to `SharedCatalog`, the list of what was shared with "Stop sharing", the menu and windows to report an item or a person or to block, and the sharing rules.

## Public surface
- `sharingFeatureModule` (`src/commonMain/kotlin/de/felixlf/gradingscale2/feature/sharing/di/`): the only public symbol. Needs a `SharedCatalog` and an `AccountService` from the app, the use cases for one rubric and one scale, and those for the accepted sharing rules.

## How it works
Logic in `entities/features/sharing/`, UI in `features/sharing/` (both under `src/commonMain/kotlin/de/felixlf/gradingscale2/`).
- Sharing rules (#298, `sync/sharing-moderation.md`): `ShareRulesGate` puts the step before the form (`ShareUIState.Rules` holds the form, so nothing can be sent from it) until the rules of this build are accepted; something which cannot be shared says so without asking. The form says "By sharing you accept the sharing rules"; its link, like the one on the Import tab, shows the same `SharingRulesContent` with "Close" only. `SharingRule` lists the points in the order of the published text. One says that sharing is for adults (18); nothing asks for an age or a birth date. The titles of the rules and of the share form have `screenReaderTitle()`, so TalkBack reads them when they appear, also the form after "Accept and continue" (#294, `SharingWindowsScreenReaderTest`); so have the report of a person and the question before a block; the other `ShareColumn` titles are headings only.
- Report or block (#298): `ReportForm` is the same for an item and a person; `ReportSubject` says which, and `SharingCalls` sends it. `ModerationMenu` and `BlockQuestionWindow` only tell the choice: `:feature:importer:impl` hides and blocks. No text here says more than "the same account or installation" about a person (`sync/sharing-moderation.md` §2). A menu is a window: renders and previews use `ModerationMenuItems`.
- `SharingTermsLink` (#467) leads to the web page with the sharing terms (`/composeApp/src/accountWebResources/sharing-terms.html`), at the part (`SharingTermsPart`) in the app's language. It stands in two places that cover every window: `SharingRulesContent` and `ReportForm`. **The web app has to be published with that page before a release with sharing**, or the address shows the app itself.
- `WindowButtons` places the buttons of every window here: stacked on a phone, at the end of a row in a dialog.
- A failed store of the accepted rules is said in the step (`rules_not_saved`), and a second tap while it runs does nothing.
- `ShareContentRule` decides what goes public: the form's name and subject replace the local ones, descriptor texts only of leaf criteria on current levels (the others are invisible in the editor), no `deletedScaleLevels`. The rubric's grade scale goes along under its own name: the form says so. It refuses drafts, rubrics without their scale and what `SharedContentValidator` refuses (`ShareBlocker`).
- `ShareUIModelImpl` (plain flows): the item is read at opening, to pre-fill and to block, and again at "Share", so the latest stored state is sent. The author is never pre-filled.
- `SharePublisher` (`single`, app-lived scope) runs the second read and the publish. It outlives the window: a closed window (`ShareCommand.Leave` on dispose) gets a snackbar, an identical share in flight is joined, and the last failed attempt per item keeps its `ShareId`, so trying again cannot make a second copy. A changed candidate gets a new id, and so does the try after `Rejected` (a kept id can belong to an earlier sign-in once accounts are linked, #100; that earlier copy then stays).
- Field limits and the word list are not repeated here: `publish` answers `Invalid(problem)` or `BlockedWord` before sending; the field, or a line above the button naming the word and where it is, shows it.
- Form and done screen end with `SharingContactLine` (stores ask for a contact).
- Offline is only known from a failed call (`Unreachable`); the button stays enabled to try again.
- `SharingCalls` (`single`, app-lived scope) runs stop and report, which therefore end even when their window is gone (a snackbar then tells). It joins a second stop of the same item and remembers the stopped versions (id and `createdAt`: an id can be published again), which `MySharedUIModelImpl` hides in open windows too. An account change hands a running stop to a snackbar.
- `MySharedUIModelImpl` reloads when the signed-in account changes: the list belongs to whoever shares now. Anonymous shares are in an account's list only after the hand-over (#138, `HandOverSharesUseCase`), and an open list is not reloaded for it: they show at its next opening.
- Closing "My shared items" while a stop runs closes the share window under it too (`onDismissWhileStopping`): a modal would hide the snackbar.
- "My shared items" opens from the share form, done and blocked screens, and through `MySharedItemsWindowEntry` from the account panel and the sign-in window (#121).

## Depends on / used by
- `:feature:sharing:api`, `:core:domain`, `:core:usecases:api`, `:core:presentation`, `:core:ui` (strings `share_*`, `mine_*`, `report_*`, `moderation_*`, `rules_*`, `sharing_terms_link` and a few `shared_*`, `CountrySelector`, `SharingContactLine`).
- Used only by `:composeApp`.

## Verify
- `./gradlew :feature:sharing:impl:jvmTest` (`commonTest` + window tests in `src/jvmTest`). A test which opens the share window accepts the rules in `FakeAcceptedRules`, or gets the step. `SentDataTest` checks the request as it would leave the device: extend it when the payload or the form gains a field.
- Renders: `SharePreviewRenderTest`, only with `PREVIEW_OUTPUT_DIR` (`/tools/preview-renderer`).

## Gotchas and open work
- `scaleShareId` is always null. Imported scales keep their origin since #129; filling the field from it is not done and has no ticket.
- No sign-in window yet: `composeApp` passes none, also with accounts switched on.
