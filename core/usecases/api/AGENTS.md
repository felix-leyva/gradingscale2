# :core:usecases:api — Use-case and export contracts

## Purpose
The interfaces and result models through which features read and change app data, so they never see repositories or DAOs.

## Public surface
Sources are in `src/commonMain/kotlin/de/felixlf/gradingscale2/entities/`; the names below are its subpackages.
- `usecases`: grade scales and grades (`GetAllGradeScales`, `InsertGradeScale`, `UpdateGradeScale`, `DeleteGradeScale`, `InsertGrade`, `UpsertGrade`), remote import (`GetRemoteGradeScale(s)`, `ImportRemoteGradeScaleIntoDb`), weighted grades, preferences, seen help marks (`GetSeenCoachMarks`, `SetCoachMarksSeen`, #351), settings of the calculations (#397, #398: `GetCalculationSettings`, `SetChosenGradePercentage` and `SetShownDecimals` for the settings window, `GetChosenGradeStrategy` for the calculators, `GetResultRounding` for every screen with a number beside a grade), error tracking (type names add the `UseCase` suffix).
- `usecases.rubric`: rubric CRUD and `DuplicateRubric`, `SaveEditedRubric`, `CombineWithStoredRubric`, `UpsertEvaluation`, `SetCriterionGrade`, `ClearCriterionGrade`, `GetEvaluationResults`, `GetEvaluationProgress`, usage and grade counts, `GetRubricsUsingScale` (before a deletion), `CanRestoreDeletedScale` and `RestoreDeletedScale`. `ImportExampleRubric` (`ImportExampleError`, #350) copies an example into the rubrics. `HasOnlyUntouchedExample` (#395) tells a new install, which has the example rubric, from a used one.
- `usecases.sharing` (#129): `ImportSharedItem` (copy of a share; `ImportSharedError`) and `GetImportedItems` (where stored copies came from; empty while sharing is not shown). `HandOverShares` (#138, started by `AccountHost`) runs until cancelled and gives the anonymous shares to the account. `GetAcceptedSharingRules` and `AcceptSharingRules` (#298): the version of the sharing rules accepted on this device; accepting stores the version of this build. `HideShare`/`ShowShare`, `BlockSharer`/`UnblockSharer` with `ObserveHiddenShares` and `ObserveBlockedSharers` (#298): what this device leaves out of the shared items; nothing is sent.
- `usecases.classes`: class list/detail, create/rename/archive (delete only takes back a creation, #269), add/remove members, rename/delete students, and a `Restore*` or `Undo*` use case for the undoable ones.
- `usecases.account` (#123, called by `:feature:account:impl` and `AccountHost`): `DeleteAccount` (`DeleteAccountProblem`), `FinishLocalDeletion`, `ResumeDeletion`, `GetUnfinishedDeletion` (`UnfinishedDeletion`: what to offer; the caller says how long the server may take), `ConfirmAccountGone`, `CancelDeletion`, `GetDeletionOverview`, and `SignOut`, which replaces `AccountService.signOut` for screens.
- `usecases.account`, sign-out with a choice about the data (#116; the account panel, #121): `SignOutOfDevice` (`SignOutData`, `SignOutLoss`, `SignOutProblem`, `SignOutResult`) and `GetUnsentChanges`.
- `usecases.account`, account deleted on another device (#121): `WatchAccountDeletedElsewhere`, collected by `AccountHost` for as long as the app is on screen, and `AskWhetherAccountIsGone`, also asked by the panel's sign-out. The question they store is `UnfinishedDeletion.LocalData(isDeletedElsewhere = true)`, answered with `FinishLocalDeletion`. `DeletionOverview.hasOldAppData` is in no number: whoever offers a removal names it. `DeletionOverview.ownScales` (#379) is beside `counts`: whoever lists what a removal takes names both.
- Read models and errors next to them: `ClassSummary`, `ClassDetails`, `StudentDetails`, `EvaluationResults`, `EvaluationProgress`, `RubricUsage`, `DeleteClassError`, `DeleteStudentError`, `RemoveClassMemberError`.
- `usecases.sync` (#121): `GetSyncWord` (`SyncWord`: `Unsaid`, `Synced`, `OnlyHere(waitingChanges)`), what a screen which saves the teacher's work may add about sync. The rubric editor and grading use it.
- `features.export`: `ExamTableDataBuilder` (its rows hold the points as texts of the given `ResultRounding`, #398; a range ends with the text the next better grade starts with) and the HTML, TSV and Markdown `GradeScaleTable*Formatter`s.
- Export of grades (#134, #319): `GetEvaluationGrades` (in `usecases`) reads `EvaluationGrades` (with the `gradeScale` that `ResultRounding` needs, as `StudentEvaluationSummary` has it; null = gone); a feature makes a `SheetTable` of `TableCell`s from them. `WorkbookWriter` turns it into an `.xlsx` `ExportFile`, which `ExportFileSaver` of `:core:domain` saves; `SheetTableFormatter` writes it as HTML or TSV for the clipboard (all in `features.export`).
- The kind of a `TableCell` says whether a spreadsheet may calculate with it: `Text` never (names, titles, ranges), `Grade` (a grade or level name as typed) only if it is a plain number, `Number` (written by the app, decimal point, optional "≥ " and "%") always. `TableCell.text` is what the preview shows.

## How it works
- Use cases are `fun interface`s with `operator fun invoke`. The export contracts are plain interfaces (`buildRows`, `format`).
- Observing use cases return `Flow`; writes are `suspend` and return `Option` (no reason needed) or `Either` with a typed error (`DeleteClassError`, `DeleteStudentError`, `RemoveClassMemberError`, `InsertGradeUseCaseError`, `DeleteRubricError`, `RemoteError`; the last two are in `:core:domain`).
- `SaveEditedRubric` takes `base`, the rubric as the editor last agreed on it with storage (as opened, then its last written copy), so that changes stored by others survive. `CombineWithStoredRubric` (#122) shows an open editor what such a save would store, without writing: `stored` (the next `base`), `merged` and the `RubricMergeReport`. Its `beforeTyping` makes parts that are being typed win although they were saved already (#372); a part the report then calls overruled has to be saved again.
- Destructive class and student actions return what they removed (`DeletedStudent`, `RemovedClassMember`, `AddedClassMembers`); passing it back to the matching use case is Undo.
- `RemoveClassMemberError` separates "already gone" (`NotMember`, the UI stays silent) from `Failed` (the UI says so).
- `DeleteRubric` refuses a rubric that has evaluations (`UsedByEvaluations`, with their number at that moment), also if the screen believed there were none (#399). Right also if the rubric was gone before. There is no Undo.
- `DeleteStudentUseCase` takes the number of graded evaluations the user already confirmed: call with 0, then with the count from `NeedsConfirmation`.
- A null count or status in the read models means "unknown" (rubric or scale missing), never zero.
- The KDoc on these interfaces is the behaviour contract; change it together with the implementation.

- Deleting an account is `DeleteAccount` (online data, then login), then `FinishLocalDeletion` for the same tap. At a start or opening: `ResumeDeletion`, then `GetUnfinishedDeletion`. On web `DeleteAccount` must be called directly from the click: confirming with Google is its first call.
- Only `DeleteAccountProblem.NotStarted` allows a screen to say that nothing has changed.
- Shared items (#138): `SharesChoice.Stop` names the items the teacher saw; nothing else is removed, and another one ends in `SharesToConfirm`. Once the online part is done the choice is settled: `NeedsProof.settledShares`, `UnfinishedDeletion.Account.isSharesOpen == false`, `SharesSettled` for another choice. A screen then offers none.
- `SignOutOfDevice(Remove())`: call without a loss first. `MayLose(loss)` means still signed in: name every part of the loss (unsent changes, server not asked, data of the replaced app), and only after a yes to all of it call again with that `loss`. `AccountDeleted` and `NotOnServer` mean still signed in too, and nothing the teacher agrees to changes them. `DataKept` means signed out with the data still there, and a screen has to say so.

## Depends on / used by
- Depends on `:core:domain` only (pure Kotlin, no Koin, no Compose).
- Used by `:core:usecases:impl` (implements all of it), most `:feature:*:impl` modules and `:composeApp`.

## Verify
- No test source set here; behaviour is tested in `:core:usecases:impl`.
- `./gradlew :core:usecases:api:compileKotlinJvm :core:usecases:impl:jvmTest :composeApp:compileKotlinJvm`
- `./gradlew :core:usecases:api:ktlintCheck` (exits 0 even with violations: read the output).

## Gotchas and open work
- A new contract needs an implementation and a binding in `usecasesModule` in `:core:usecases:impl`.
- There are no repository interfaces here: they are `internal` in `:core:usecases:impl`, and the DAO ports are in `:core:domain`. The harness architecture-modules doc says otherwise.
- `TableClipboardExporter` is not here either; it lives in `:core:domain` and is implemented in `:composeApp`.
- `InsertGradeUseCaseError` shares the file of `InsertGradeUseCase`.
- The KDoc of `ImportRemoteGradeScaleIntoDbUseCase` mentions an error message; the return type is `Option<String>`.
