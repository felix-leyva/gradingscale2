package de.felixlf.gradingscale2.feature.rubric.di

import androidx.lifecycle.SavedStateHandle
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationFilterCodec
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListUIModel
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListUIModelImpl
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.NewEvaluationUIModel
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.NewEvaluationUIModelImpl
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.SavedEvaluationFilter
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIModel
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIModelImpl
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationUIModel
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationUIModelImpl
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetGradingAutoAdvanceUseCase
import de.felixlf.gradingscale2.entities.usecases.GetGradingAxesSwappedUseCase
import de.felixlf.gradingscale2.entities.usecases.GetResultRoundingUseCase
import de.felixlf.gradingscale2.entities.usecases.SetGradingAutoAdvanceUseCase
import de.felixlf.gradingscale2.entities.usecases.SetGradingAxesSwappedUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetClassesUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.ClearCriterionGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.DeleteEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationProgressUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationResultsUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricsUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.RenameEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.SetCriterionGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.UpsertEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.sync.GetSyncWordUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationListScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentScreenEntry
import de.felixlf.gradingscale2.features.rubric.evaluations.EvaluationListScreen
import de.felixlf.gradingscale2.features.rubric.evaluations.EvaluationListViewModel
import de.felixlf.gradingscale2.features.rubric.evaluations.NewEvaluationViewModel
import de.felixlf.gradingscale2.features.rubric.grading.GradeStudentScreen
import de.felixlf.gradingscale2.features.rubric.grading.GradeStudentViewModel
import de.felixlf.gradingscale2.features.rubric.students.EvaluationScreen
import de.felixlf.gradingscale2.features.rubric.students.EvaluationViewModel
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.viewModel

/** Evaluations (#21): list, evaluation with its students, grading (#22). Own file: RubricFeatureModule is full. */
internal val evaluationFeatureModule = module {
    factory { create(::provideEvaluationListUIModel) } bind EvaluationListUIModel::class
    factory { create(::provideNewEvaluationUIModel) } bind NewEvaluationUIModel::class
    factory { create(::provideEvaluationUIModel) } bind EvaluationUIModel::class
    factory { create(::provideGradeStudentUIModel) } bind GradeStudentUIModel::class
    viewModel<EvaluationListViewModel>()
    viewModel<NewEvaluationViewModel>()
    viewModel<EvaluationViewModel>()
    viewModel<GradeStudentViewModel>()
    single<EvaluationListScreenEntry> {
        EvaluationListScreenEntry { modifier, onOpenEvaluation, onStartGrading, isRubricOpen, onNewRubric, newClassWindow ->
            EvaluationListScreen(
                onOpenEvaluation = onOpenEvaluation,
                onStartGrading = onStartGrading,
                isRubricOpen = isRubricOpen,
                onNewRubric = onNewRubric,
                newClassWindow = newClassWindow,
                modifier = modifier,
            )
        }
    }
    single<EvaluationScreenEntry> {
        EvaluationScreenEntry { evaluationId, modifier, onBack, onStartGrading, editClassWindow, exportWindow ->
            EvaluationScreen(
                evaluationId = evaluationId,
                onBack = onBack,
                onStartGrading = onStartGrading,
                editClassWindow = editClassWindow,
                exportWindow = exportWindow,
                modifier = modifier,
            )
        }
    }
    single<GradeStudentScreenEntry> {
        GradeStudentScreenEntry { evaluationId, studentId, modifier, onBack, exportWindow ->
            GradeStudentScreen(
                evaluationId = evaluationId,
                studentId = studentId,
                onBack = onBack,
                exportWindow = exportWindow,
                modifier = modifier,
            )
        }
    }
}

private const val EVALUATION_FILTER_KEY = "evaluationFilter"
private const val KNOWN_EVALUATIONS_KEY = "knownEvaluations"

/** Saved with the tap, as the student below. */
private fun provideEvaluationListUIModel(
    savedStateHandle: SavedStateHandle,
    dispatcherProvider: DispatcherProvider,
    getEvaluationProgress: GetEvaluationProgressUseCase,
    getRubrics: GetRubricsUseCase,
    getAllGradeScales: GetAllGradeScalesUseCase,
): EvaluationListUIModelImpl = EvaluationListUIModelImpl(
    scope = uiModelScope(dispatcherProvider),
    backgroundDispatcher = dispatcherProvider.io,
    getEvaluationProgress = getEvaluationProgress,
    getRubrics = getRubrics,
    getAllGradeScales = getAllGradeScales,
    restored = SavedEvaluationFilter(
        filter = EvaluationFilterCodec.decode(savedStateHandle[EVALUATION_FILTER_KEY]),
        knownIds = savedStateHandle.get<ArrayList<String>>(KNOWN_EVALUATIONS_KEY)?.toSet(),
    ),
    save = {
        savedStateHandle[EVALUATION_FILTER_KEY] = EvaluationFilterCodec.encode(it.filter)
        // An ArrayList, because Android saves no Set.
        savedStateHandle[KNOWN_EVALUATIONS_KEY] = it.knownIds?.let(::ArrayList)
    },
)

private fun provideNewEvaluationUIModel(
    dispatcherProvider: DispatcherProvider,
    getRubric: GetRubricUseCase,
    getRubrics: GetRubricsUseCase,
    getAllGradeScales: GetAllGradeScalesUseCase,
    getClasses: GetClassesUseCase,
    upsertEvaluation: UpsertEvaluationUseCase,
    getEvaluation: GetEvaluationUseCase,
    showSnackbar: ShowSnackbarUseCase,
): NewEvaluationUIModelImpl = NewEvaluationUIModelImpl(
    scope = uiModelScope(dispatcherProvider),
    getRubric = getRubric,
    getRubrics = getRubrics,
    getAllGradeScales = getAllGradeScales,
    getClasses = getClasses,
    upsertEvaluation = upsertEvaluation,
    getEvaluation = getEvaluation,
    showSnackbar = showSnackbar,
)

private fun provideEvaluationUIModel(
    dispatcherProvider: DispatcherProvider,
    getEvaluation: GetEvaluationUseCase,
    getEvaluationResults: GetEvaluationResultsUseCase,
    getRubric: GetRubricUseCase,
    renameEvaluation: RenameEvaluationUseCase,
    deleteEvaluation: DeleteEvaluationUseCase,
    getResultRounding: GetResultRoundingUseCase,
    showSnackbar: ShowSnackbarUseCase,
): EvaluationUIModelImpl = EvaluationUIModelImpl(
    scope = uiModelScope(dispatcherProvider),
    getEvaluation = getEvaluation,
    getEvaluationResults = getEvaluationResults,
    getRubric = getRubric,
    renameEvaluation = renameEvaluation,
    deleteEvaluation = deleteEvaluation,
    getResultRounding = getResultRounding,
    showSnackbar = showSnackbar,
)

private const val GRADED_STUDENT_KEY = "gradedStudentId"

/**
 * Koin passes on the ViewModel's own [SavedStateHandle]. The student is saved when they change, not when Android asks: by
 * then the screen may be hidden behind another tab, and a hidden screen is no longer asked.
 */
private fun provideGradeStudentUIModel(
    savedStateHandle: SavedStateHandle,
    dispatcherProvider: DispatcherProvider,
    getEvaluation: GetEvaluationUseCase,
    getEvaluationResults: GetEvaluationResultsUseCase,
    setCriterionGrade: SetCriterionGradeUseCase,
    clearCriterionGrade: ClearCriterionGradeUseCase,
    getGradingAutoAdvance: GetGradingAutoAdvanceUseCase,
    setGradingAutoAdvance: SetGradingAutoAdvanceUseCase,
    getGradingAxesSwapped: GetGradingAxesSwappedUseCase,
    setGradingAxesSwapped: SetGradingAxesSwappedUseCase,
    getResultRounding: GetResultRoundingUseCase,
    showSnackbar: ShowSnackbarUseCase,
    accountFeatures: AccountFeatures,
    getAllGradeScales: GetAllGradeScalesUseCase,
    getSyncWord: GetSyncWordUseCase,
): GradeStudentUIModelImpl = GradeStudentUIModelImpl(
    scope = uiModelScope(dispatcherProvider),
    getEvaluation = getEvaluation,
    getEvaluationResults = getEvaluationResults,
    setCriterionGrade = setCriterionGrade,
    clearCriterionGrade = clearCriterionGrade,
    getGradingAutoAdvance = getGradingAutoAdvance,
    setGradingAutoAdvance = setGradingAutoAdvance,
    getGradingAxesSwapped = getGradingAxesSwapped,
    setGradingAxesSwapped = setGradingAxesSwapped,
    getResultRounding = getResultRounding,
    showSnackbar = showSnackbar,
    accountFeatures = accountFeatures,
    getAllGradeScales = getAllGradeScales,
    getSyncWord = getSyncWord,
    restoredStudentId = savedStateHandle[GRADED_STUDENT_KEY],
    saveStudentId = { savedStateHandle[GRADED_STUDENT_KEY] = it },
)
