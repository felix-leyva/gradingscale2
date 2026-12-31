package de.felixlf.gradingscale2.core.usecases.di

import de.felixlf.gradingscale2.entities.features.export.ExamTableDataBuilder
import de.felixlf.gradingscale2.entities.features.export.ExamTableDataBuilderImpl
import de.felixlf.gradingscale2.entities.features.export.GradeScaleTableHtmlFormatter
import de.felixlf.gradingscale2.entities.features.export.GradeScaleTableHtmlFormatterImpl
import de.felixlf.gradingscale2.entities.features.export.GradeScaleTableMarkdownFormatter
import de.felixlf.gradingscale2.entities.features.export.GradeScaleTableMarkdownFormatterImpl
import de.felixlf.gradingscale2.entities.features.export.GradeScaleTableTsvFormatter
import de.felixlf.gradingscale2.entities.features.export.GradeScaleTableTsvFormatterImpl
import de.felixlf.gradingscale2.entities.features.export.SheetTableFormatter
import de.felixlf.gradingscale2.entities.features.export.SheetTableFormatterImpl
import de.felixlf.gradingscale2.entities.features.export.WorkbookWriter
import de.felixlf.gradingscale2.entities.features.export.xlsx.XlsxWorkbookWriter
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepository
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.DefaultRepositoryScopeFactory
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepository
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.GradesRepository
import de.felixlf.gradingscale2.entities.repositories.GradesRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.ModerationRepository
import de.felixlf.gradingscale2.entities.repositories.ModerationRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.PreferencesRepository
import de.felixlf.gradingscale2.entities.repositories.PreferencesRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.RemoteSyncRepository
import de.felixlf.gradingscale2.entities.repositories.RemoteSyncRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.RepositoryScopeFactory
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import de.felixlf.gradingscale2.entities.repositories.RubricRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepository
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.SharedCopyRepository
import de.felixlf.gradingscale2.entities.repositories.SharedCopyRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.StudentRepository
import de.felixlf.gradingscale2.entities.repositories.StudentRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.WeightedGradesRepository
import de.felixlf.gradingscale2.entities.repositories.WeightedGradesRepositoryImpl
import de.felixlf.gradingscale2.entities.usecases.BuiltInGradeScaleSeeder
import de.felixlf.gradingscale2.entities.usecases.BuiltInGradeScaleSeederImpl
import de.felixlf.gradingscale2.entities.usecases.DeleteGradeScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.DeleteGradeScaleUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.DeleteWeightedGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.DeleteWeightedGradeUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.ExampleRubricSeeder
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.GetAllWeightedGradesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetAllWeightedGradesUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.GetCalculationSettingsUseCase
import de.felixlf.gradingscale2.entities.usecases.GetCalculationSettingsUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.GetChosenGradeStrategyUseCase
import de.felixlf.gradingscale2.entities.usecases.GetChosenGradeStrategyUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.GetEvaluationGradesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetEvaluationGradesUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.GetGradeByUUIDUseCase
import de.felixlf.gradingscale2.entities.usecases.GetGradeByUUIDUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.GetGradeScaleByIdUseCase
import de.felixlf.gradingscale2.entities.usecases.GetGradeScaleByIdUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.GetGradingAutoAdvanceUseCase
import de.felixlf.gradingscale2.entities.usecases.GetGradingAutoAdvanceUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.GetGradingAxesSwappedUseCase
import de.felixlf.gradingscale2.entities.usecases.GetGradingAxesSwappedUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.GetLastSelectedGradeScaleIdUseCase
import de.felixlf.gradingscale2.entities.usecases.GetLastSelectedGradeScaleIdUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.GetRemoteGradeScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.GetRemoteGradeScaleUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.GetRemoteGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetRemoteGradeScalesUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.GetResultRoundingUseCase
import de.felixlf.gradingscale2.entities.usecases.GetResultRoundingUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.GetSeenCoachMarksUseCase
import de.felixlf.gradingscale2.entities.usecases.GetSeenCoachMarksUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.ImportRemoteGradeScaleIntoDbUseCase
import de.felixlf.gradingscale2.entities.usecases.ImportRemoteGradeScaleIntoDbUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.InsertGradeScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.InsertGradeScaleUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.InsertGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.InsertGradeUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.SetChosenGradePercentageUseCase
import de.felixlf.gradingscale2.entities.usecases.SetChosenGradePercentageUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.SetCoachMarksSeenUseCase
import de.felixlf.gradingscale2.entities.usecases.SetCoachMarksSeenUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.SetGradingAutoAdvanceUseCase
import de.felixlf.gradingscale2.entities.usecases.SetGradingAutoAdvanceUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.SetGradingAxesSwappedUseCase
import de.felixlf.gradingscale2.entities.usecases.SetGradingAxesSwappedUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.SetLastSelectedGradeScaleIdUseCase
import de.felixlf.gradingscale2.entities.usecases.SetLastSelectedGradeScaleIdUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.SetShownDecimalsUseCase
import de.felixlf.gradingscale2.entities.usecases.SetShownDecimalsUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.TrackErrorUseCase
import de.felixlf.gradingscale2.entities.usecases.TrackErrorUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.UpdateGradeScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.UpdateGradeScaleUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.UpsertGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.UpsertGradeUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.UpsertWeightedGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.UpsertWeightedGradeUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.account.AccountDeletionSteps
import de.felixlf.gradingscale2.entities.usecases.account.AskWhetherAccountIsGoneUseCase
import de.felixlf.gradingscale2.entities.usecases.account.AskWhetherAccountIsGoneUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.account.CancelDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.CancelDeletionUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.account.ConfirmAccountGoneUseCase
import de.felixlf.gradingscale2.entities.usecases.account.ConfirmAccountGoneUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.account.DeleteAccountUseCase
import de.felixlf.gradingscale2.entities.usecases.account.DeleteAccountUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.account.DeletedElsewhereQuestion
import de.felixlf.gradingscale2.entities.usecases.account.DeletionRecord
import de.felixlf.gradingscale2.entities.usecases.account.FinishLocalDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.FinishLocalDeletionUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.account.GetDeletionOverviewUseCase
import de.felixlf.gradingscale2.entities.usecases.account.GetDeletionOverviewUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.account.GetUnfinishedDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.GetUnfinishedDeletionUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.account.GetUnsentChangesUseCase
import de.felixlf.gradingscale2.entities.usecases.account.GetUnsentChangesUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.account.LocalDeletionSteps
import de.felixlf.gradingscale2.entities.usecases.account.OwnScalesCounter
import de.felixlf.gradingscale2.entities.usecases.account.RemovalClearUp
import de.felixlf.gradingscale2.entities.usecases.account.ResumeDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.ResumeDeletionUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.account.SignOutOfDeviceUseCase
import de.felixlf.gradingscale2.entities.usecases.account.SignOutOfDeviceUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.account.SignOutRemoval
import de.felixlf.gradingscale2.entities.usecases.account.SignOutUseCase
import de.felixlf.gradingscale2.entities.usecases.account.SignOutUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.account.StopSharingStep
import de.felixlf.gradingscale2.entities.usecases.account.WatchAccountDeletedElsewhereUseCase
import de.felixlf.gradingscale2.entities.usecases.account.WatchAccountDeletedElsewhereUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.classes.AddClassMembersUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.AddClassMembersUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.classes.CreateClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.CreateClassUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.classes.DeleteClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.DeleteClassUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.classes.DeleteStudentUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.DeleteStudentUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.classes.GetClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetClassUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.classes.GetClassesUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetClassesUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.classes.GetStudentDetailsUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetStudentDetailsUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.classes.GetStudentsUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetStudentsUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.classes.RemoveClassMemberUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RemoveClassMemberUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.classes.RenameClassUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RenameClassUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.classes.RenameStudentUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RenameStudentUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.classes.RestoreClassMemberUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RestoreClassMemberUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.classes.RestoreStudentUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.RestoreStudentUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.classes.SetClassArchivedUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.SetClassArchivedUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.classes.UndoAddClassMembersUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.UndoAddClassMembersUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.CanRestoreDeletedScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.CanRestoreDeletedScaleUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.ClearCriterionGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.ClearCriterionGradeUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.CombineWithStoredRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.CombineWithStoredRubricUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.DeleteEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.DeleteEvaluationUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.DeleteRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.DeleteRubricUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.DeletedScaleSourcesReader
import de.felixlf.gradingscale2.entities.usecases.rubric.DuplicateRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.DuplicateRubricUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.GetCriteriaGradeCountUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetCriteriaGradeCountUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.GetCriterionGradeCountUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetCriterionGradeCountUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationProgressUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationProgressUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationResultsUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationResultsUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUsageUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUsageUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricsUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricsUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricsUsingScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricsUsingScaleUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.HasOnlyUntouchedExampleUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.HasOnlyUntouchedExampleUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.ImportExampleRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.ImportExampleRubricUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.RenameEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.RenameEvaluationUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.RestoreDeletedScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.RestoreDeletedScaleUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricIdGenerator
import de.felixlf.gradingscale2.entities.usecases.rubric.SaveEditedRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.SaveEditedRubricUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.SetCriterionGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.SetCriterionGradeUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.UpsertEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.UpsertEvaluationUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.UpsertRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.UpsertRubricUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.UuidRubricIdGenerator
import de.felixlf.gradingscale2.entities.usecases.sharing.AcceptSharingRulesUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.AcceptSharingRulesUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.sharing.BlockSharerUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.BlockSharerUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.sharing.DeviceClock
import de.felixlf.gradingscale2.entities.usecases.sharing.GetAcceptedSharingRulesUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetAcceptedSharingRulesUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.sharing.GetImportedItemsUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetImportedItemsUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.sharing.HandOverSharesUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.HandOverSharesUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.sharing.HandOverStep
import de.felixlf.gradingscale2.entities.usecases.sharing.HideShareUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.HideShareUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.sharing.ImportSharedItemUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.ImportSharedItemUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.sharing.ObserveBlockedSharersUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.ObserveBlockedSharersUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.sharing.ObserveHiddenSharesUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.ObserveHiddenSharesUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.sharing.ShowShareUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.ShowShareUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.sharing.SystemDeviceClock
import de.felixlf.gradingscale2.entities.usecases.sharing.UnblockSharerUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.UnblockSharerUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.sync.GetSyncWordUseCase
import de.felixlf.gradingscale2.entities.usecases.sync.GetSyncWordUseCaseImpl
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

val usecasesModule = module {
    // Repositories
    single<GradeScaleRepositoryImpl>() bind GradeScaleRepository::class
    single<GradesRepositoryImpl>() bind GradesRepository::class
    single<RemoteSyncRepositoryImpl>() bind RemoteSyncRepository::class
    single<WeightedGradesRepositoryImpl>() bind WeightedGradesRepository::class
    single<PreferencesRepositoryImpl>() bind PreferencesRepository::class
    single<DefaultRepositoryScopeFactory>() bind RepositoryScopeFactory::class
    single<RubricRepositoryImpl>() bind RubricRepository::class
    single<EvaluationRepositoryImpl>() bind EvaluationRepository::class
    single<CriterionGradeRepositoryImpl>() bind CriterionGradeRepository::class
    single<StudentRepositoryImpl>() bind StudentRepository::class
    single<SchoolClassRepositoryImpl>() bind SchoolClassRepository::class
    single<SharedCopyRepositoryImpl>() bind SharedCopyRepository::class
    single<ModerationRepositoryImpl>() bind ModerationRepository::class

    // Use cases
    single<ExampleRubricSeeder>()
    single<BuiltInGradeScaleSeederImpl>() bind BuiltInGradeScaleSeeder::class
    single<GetAllGradeScalesUseCaseImpl>() bind GetAllGradeScalesUseCase::class
    single<GetGradeScaleByIdUseCaseImpl>() bind GetGradeScaleByIdUseCase::class
    single<InsertGradeScaleUseCaseImpl>() bind InsertGradeScaleUseCase::class
    single<UpdateGradeScaleUseCaseImpl>() bind UpdateGradeScaleUseCase::class
    single<DeleteGradeScaleUseCaseImpl>() bind DeleteGradeScaleUseCase::class
    single<UpsertGradeUseCaseImpl>() bind UpsertGradeUseCase::class
    single<GetGradeByUUIDUseCaseImpl>() bind GetGradeByUUIDUseCase::class
    single<InsertGradeUseCaseImpl>() bind InsertGradeUseCase::class
    single<GetRemoteGradeScaleUseCaseImpl>() bind GetRemoteGradeScaleUseCase::class
    single<GetRemoteGradeScalesUseCaseImpl>() bind GetRemoteGradeScalesUseCase::class
    single<ImportRemoteGradeScaleIntoDbUseCaseImpl>() bind ImportRemoteGradeScaleIntoDbUseCase::class
    single<GetAllWeightedGradesUseCaseImpl>() bind GetAllWeightedGradesUseCase::class
    single<DeleteWeightedGradeUseCaseImpl>() bind DeleteWeightedGradeUseCase::class
    single<UpsertWeightedGradeUseCaseImpl>() bind UpsertWeightedGradeUseCase::class
    single<GetLastSelectedGradeScaleIdUseCaseImpl>() bind GetLastSelectedGradeScaleIdUseCase::class
    single<SetLastSelectedGradeScaleIdUseCaseImpl>() bind SetLastSelectedGradeScaleIdUseCase::class
    single<GetGradingAutoAdvanceUseCaseImpl>() bind GetGradingAutoAdvanceUseCase::class
    single<SetGradingAutoAdvanceUseCaseImpl>() bind SetGradingAutoAdvanceUseCase::class
    single<GetGradingAxesSwappedUseCaseImpl>() bind GetGradingAxesSwappedUseCase::class
    single<SetGradingAxesSwappedUseCaseImpl>() bind SetGradingAxesSwappedUseCase::class
    single<GetCalculationSettingsUseCaseImpl>() bind GetCalculationSettingsUseCase::class
    single<SetChosenGradePercentageUseCaseImpl>() bind SetChosenGradePercentageUseCase::class
    single<GetChosenGradeStrategyUseCaseImpl>() bind GetChosenGradeStrategyUseCase::class
    single<SetShownDecimalsUseCaseImpl>() bind SetShownDecimalsUseCase::class
    single<GetResultRoundingUseCaseImpl>() bind GetResultRoundingUseCase::class
    single<GetSeenCoachMarksUseCaseImpl>() bind GetSeenCoachMarksUseCase::class
    single<SetCoachMarksSeenUseCaseImpl>() bind SetCoachMarksSeenUseCase::class
    single<TrackErrorUseCaseImpl>() bind TrackErrorUseCase::class

    // Rubric use cases
    single<UuidRubricIdGenerator>() bind RubricIdGenerator::class
    single<GetRubricsUseCaseImpl>() bind GetRubricsUseCase::class
    single<GetRubricUseCaseImpl>() bind GetRubricUseCase::class
    single<UpsertRubricUseCaseImpl>() bind UpsertRubricUseCase::class
    single<SaveEditedRubricUseCaseImpl>() bind SaveEditedRubricUseCase::class
    single<CombineWithStoredRubricUseCaseImpl>() bind CombineWithStoredRubricUseCase::class
    single<DeleteRubricUseCaseImpl>() bind DeleteRubricUseCase::class
    single<DuplicateRubricUseCaseImpl>() bind DuplicateRubricUseCase::class
    single<ImportExampleRubricUseCaseImpl>() bind ImportExampleRubricUseCase::class
    single<HasOnlyUntouchedExampleUseCaseImpl>() bind HasOnlyUntouchedExampleUseCase::class
    single<GetRubricUsageUseCaseImpl>() bind GetRubricUsageUseCase::class
    single<GetCriteriaGradeCountUseCaseImpl>() bind GetCriteriaGradeCountUseCase::class
    single<GetCriterionGradeCountUseCaseImpl>() bind GetCriterionGradeCountUseCase::class
    single<SetCriterionGradeUseCaseImpl>() bind SetCriterionGradeUseCase::class
    single<ClearCriterionGradeUseCaseImpl>() bind ClearCriterionGradeUseCase::class
    single<GetEvaluationUseCaseImpl>() bind GetEvaluationUseCase::class
    single<UpsertEvaluationUseCaseImpl>() bind UpsertEvaluationUseCase::class
    single<DeleteEvaluationUseCaseImpl>() bind DeleteEvaluationUseCase::class
    single<RenameEvaluationUseCaseImpl>() bind RenameEvaluationUseCase::class
    single<GetEvaluationResultsUseCaseImpl>() bind GetEvaluationResultsUseCase::class
    single<GetEvaluationProgressUseCaseImpl>() bind GetEvaluationProgressUseCase::class
    single<GetRubricsUsingScaleUseCaseImpl>() bind GetRubricsUsingScaleUseCase::class
    single<DeletedScaleSourcesReader>()
    single<CanRestoreDeletedScaleUseCaseImpl>() bind CanRestoreDeletedScaleUseCase::class
    single<RestoreDeletedScaleUseCaseImpl>() bind RestoreDeletedScaleUseCase::class

    // Sharing use cases
    single<SystemDeviceClock>() bind DeviceClock::class
    single<ImportSharedItemUseCaseImpl>() bind ImportSharedItemUseCase::class
    single<GetImportedItemsUseCaseImpl>() bind GetImportedItemsUseCase::class
    single<GetAcceptedSharingRulesUseCaseImpl>() bind GetAcceptedSharingRulesUseCase::class
    single<AcceptSharingRulesUseCaseImpl>() bind AcceptSharingRulesUseCase::class
    single<ObserveHiddenSharesUseCaseImpl>() bind ObserveHiddenSharesUseCase::class
    single<ObserveBlockedSharersUseCaseImpl>() bind ObserveBlockedSharersUseCase::class
    single<HideShareUseCaseImpl>() bind HideShareUseCase::class
    single<ShowShareUseCaseImpl>() bind ShowShareUseCase::class
    single<BlockSharerUseCaseImpl>() bind BlockSharerUseCase::class
    single<UnblockSharerUseCaseImpl>() bind UnblockSharerUseCase::class
    single<HandOverStep>()
    single<HandOverSharesUseCaseImpl>() bind HandOverSharesUseCase::class

    // Class and student use cases
    single<GetClassesUseCaseImpl>() bind GetClassesUseCase::class
    single<GetClassUseCaseImpl>() bind GetClassUseCase::class
    single<GetStudentsUseCaseImpl>() bind GetStudentsUseCase::class
    single<GetStudentDetailsUseCaseImpl>() bind GetStudentDetailsUseCase::class
    single<CreateClassUseCaseImpl>() bind CreateClassUseCase::class
    single<RenameClassUseCaseImpl>() bind RenameClassUseCase::class
    single<SetClassArchivedUseCaseImpl>() bind SetClassArchivedUseCase::class
    single<DeleteClassUseCaseImpl>() bind DeleteClassUseCase::class
    single<AddClassMembersUseCaseImpl>() bind AddClassMembersUseCase::class
    single<UndoAddClassMembersUseCaseImpl>() bind UndoAddClassMembersUseCase::class
    single<RemoveClassMemberUseCaseImpl>() bind RemoveClassMemberUseCase::class
    single<RestoreClassMemberUseCaseImpl>() bind RestoreClassMemberUseCase::class
    single<RenameStudentUseCaseImpl>() bind RenameStudentUseCase::class
    single<DeleteStudentUseCaseImpl>() bind DeleteStudentUseCase::class
    single<RestoreStudentUseCaseImpl>() bind RestoreStudentUseCase::class

    // Deleting the account. One DeletionRecord: its lock is shared.
    single<DeletionRecord>()
    single<StopSharingStep>()
    single<AccountDeletionSteps>()
    single<LocalDeletionSteps>()
    single<RemovalClearUp>()
    single<CancelDeletionUseCaseImpl>() bind CancelDeletionUseCase::class
    single<ConfirmAccountGoneUseCaseImpl>() bind ConfirmAccountGoneUseCase::class
    single<DeleteAccountUseCaseImpl>() bind DeleteAccountUseCase::class
    single<FinishLocalDeletionUseCaseImpl>() bind FinishLocalDeletionUseCase::class
    single<OwnScalesCounter>()
    single<GetDeletionOverviewUseCaseImpl>() bind GetDeletionOverviewUseCase::class
    single<GetUnfinishedDeletionUseCaseImpl>() bind GetUnfinishedDeletionUseCase::class
    single<ResumeDeletionUseCaseImpl>() bind ResumeDeletionUseCase::class
    single<SignOutUseCaseImpl>() bind SignOutUseCase::class

    // An account that was deleted on another device (#121).
    single<DeletedElsewhereQuestion>()
    single<AskWhetherAccountIsGoneUseCaseImpl>() bind AskWhetherAccountIsGoneUseCase::class
    single<WatchAccountDeletedElsewhereUseCaseImpl>() bind WatchAccountDeletedElsewhereUseCase::class

    // Sign-out with a choice about the data (#116).
    single<SignOutRemoval>()
    single<SignOutOfDeviceUseCaseImpl>() bind SignOutOfDeviceUseCase::class
    single<GetUnsentChangesUseCaseImpl>() bind GetUnsentChangesUseCase::class

    // What a screen may say about sync (#121).
    single<GetSyncWordUseCaseImpl>() bind GetSyncWordUseCase::class

    // Export services
    single<ExamTableDataBuilderImpl>() bind ExamTableDataBuilder::class
    single<GradeScaleTableHtmlFormatterImpl>() bind GradeScaleTableHtmlFormatter::class
    single<GradeScaleTableTsvFormatterImpl>() bind GradeScaleTableTsvFormatter::class
    single<GradeScaleTableMarkdownFormatterImpl>() bind GradeScaleTableMarkdownFormatter::class
    single<SheetTableFormatterImpl>() bind SheetTableFormatter::class
    single<XlsxWorkbookWriter>() bind WorkbookWriter::class
    single<GetEvaluationGradesUseCaseImpl>() bind GetEvaluationGradesUseCase::class
}
