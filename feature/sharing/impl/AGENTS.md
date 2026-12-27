# :feature:sharing:impl — "Share a copy" (#130)

## Purpose
The form that publishes a copy of one grade scale or rubric to `SharedCatalog`, and what follows: online, waiting for review, or why not.

## Public surface
- `sharingFeatureModule` (`src/commonMain/kotlin/de/felixlf/gradingscale2/feature/sharing/di/`): the only public symbol. Needs a `SharedCatalog` and an `AccountService` from the app, and the use cases for one rubric and one scale.

## How it works
Logic in `entities/features/sharing/`, UI in `features/sharing/` (both under `src/commonMain/kotlin/de/felixlf/gradingscale2/`).
- `ShareContentRule` decides what goes public: the form's name and subject replace the local ones, descriptor texts only of leaf criteria on current levels (the others are invisible in the editor), no `deletedScaleLevels`. The rubric's grade scale goes along under its own name: the form says so. It refuses drafts, rubrics without their scale and what `SharedContentValidator` refuses (`ShareBlocker`).
- `ShareUIModelImpl` (plain flows): the item is read at opening, to pre-fill and to block, and again at "Share", so the latest stored state is sent. The author is never pre-filled.
- `SharePublisher` (`single`, app-lived scope) runs the second read and the publish. It outlives the window: a closed window (`ShareCommand.Leave` on dispose) gets a snackbar, an identical share in flight is joined, and the last failed attempt per item keeps its `ShareId`, so trying again cannot make a second copy. A changed candidate gets a new id, and so does the try after `Rejected` (a kept id can belong to an earlier sign-in once accounts are linked, #100; that earlier copy then stays).
- Field limits and the word list are not repeated here: `publish` answers `Invalid(problem)` or `BlockedWord` before sending; the field, or a line above the button naming the word and where it is, shows it.
- Form and done screen end with `SharingContactLine` (stores ask for a contact).
- Offline is only known from a failed call (`Unreachable`); the button stays enabled to try again.

## Depends on / used by
- `:feature:sharing:api`, `:core:domain`, `:core:usecases:api`, `:core:presentation`, `:core:ui` (strings `share_*`, `CountrySelector`).
- Used only by `:composeApp`.

## Verify
- `./gradlew :feature:sharing:impl:jvmTest` (`commonTest` + window tests in `src/jvmTest`). `SentDataTest` checks the request as it would leave the device: extend it when the payload or the form gains a field.
- Renders: `SharePreviewRenderTest`, only with `PREVIEW_OUTPUT_DIR` (`/tools/preview-renderer`).

## Gotchas and open work
- `scaleShareId` is always null. Imported scales keep their origin since #129; filling the field from it is not done and has no ticket.
- No "See my shared items" link until #131 builds that screen; `composeApp` passes no sign-in window yet.
