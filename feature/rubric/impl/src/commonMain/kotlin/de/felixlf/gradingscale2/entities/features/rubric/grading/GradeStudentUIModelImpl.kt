package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_save_failed
import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationSnackbars
import de.felixlf.gradingscale2.entities.features.rubric.students.StudentStatusItems
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import de.felixlf.gradingscale2.entities.settings.ResultRounding
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetGradingAutoAdvanceUseCase
import de.felixlf.gradingscale2.entities.usecases.GetGradingAxesSwappedUseCase
import de.felixlf.gradingscale2.entities.usecases.GetResultRoundingUseCase
import de.felixlf.gradingscale2.entities.usecases.SetGradingAutoAdvanceUseCase
import de.felixlf.gradingscale2.entities.usecases.SetGradingAxesSwappedUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.ClearCriterionGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationResultsUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.SetCriterionGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.sync.GetSyncWordUseCase
import de.felixlf.gradingscale2.entities.usecases.sync.SyncWord
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/**
 * Thin flow + command router of the grading screen: the store is the only source of truth for grades (every choice is
 * written at once through [GradeWriter]); rules live in GradingSheetTransitions, PendingGrades, StudentCycle and
 * GradeStudentUIStateBuilder. Stored evaluation and results are stateIn flows shared with uiState, so sendCommand reads
 * them synchronously (#21 pattern). Switching students happens in place (OQ-7): the route's student is only the start.
 * Auto-advance and "Swap axes" are RememberedToggles. The size (~190 lines) is accepted as in #22: what remains is
 * command routing over the three MutableStateFlows that the write and student commands share.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class GradeStudentUIModelImpl(
    override val scope: CoroutineScope,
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
    /** The student on screen when Android ended the app; null = start with the route's student. */
    private val restoredStudentId: String?,
    /** Called for every student that is shown, while the screen is still visible. */
    private val saveStudentId: (String) -> Unit,
) : GradeStudentUIModel {
    private val request = MutableStateFlow<GradeStudentCommand.Load?>(null)
    private val selectedStudentId = MutableStateFlow<String?>(null)
    private val sheet = MutableStateFlow<GradingSheet?>(null)
    private val autoAdvance = RememberedToggle(scope, getGradingAutoAdvance(), default = true, remember = setGradingAutoAdvance::invoke)
    private val axes = RememberedToggle(scope, getGradingAxesSwapped(), default = false, remember = setGradingAxesSwapped::invoke)
    private val snackbars = EvaluationSnackbars(scope, showSnackbar)
    private val writer = GradeWriter(setCriterionGrade, clearCriterionGrade, ::loadedResults) {
        snackbars.show(Res.string.rubric_grading_save_failed)
    }
    private val writeCommands = GradingWriteCommands(scope, writer, sheet, autoAdvance::current)
    private val evaluationId: Flow<String> = request.filterNotNull().map { it.evaluationId }.distinctUntilChanged()

    private val stored: StateFlow<StoredEvaluation> = evaluationId
        .flatMapLatest { id -> getEvaluation(id) }
        .map { evaluation -> evaluation?.let(StoredEvaluation::Found) ?: StoredEvaluation.Missing }
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), StoredEvaluation.Loading)

    private val results: StateFlow<GradingResults> = evaluationId
        .flatMapLatest { id -> getEvaluationResults(id) }
        .map { results -> results?.let(GradingResults::Loaded) ?: GradingResults.Unavailable }
        // Before stateIn publishes the value, so a completion reading results.value never misses a prune.
        .onEach { (it as? GradingResults.Loaded)?.let { loaded -> writer.prune(loaded.results) } }
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), GradingResults.Loading)

    /** Only sync takes a level away from a used rubric, so without the release switch no scale is even read. */
    private val goneLevelScales: Flow<ImmutableList<GradeScale>?> =
        if (accountFeatures.isEnabled) getAllGradeScales() else flowOf(null)

    private val inputs: Flow<GradingStateInput> = combine(
        stored,
        results,
        combine(selectedStudentId, sheet, ::Selection),
        combine(autoAdvance.value, axes.value, getResultRounding(), ::GradingPreferences),
        writer.pending,
    ) { stored, results, selection, preferences, pending ->
        GradingStateInput(
            stored = stored,
            results = results,
            studentId = selection.studentId,
            sheet = selection.sheet,
            autoAdvance = preferences.autoAdvance,
            pending = pending.values,
            rounding = preferences.rounding,
            axesSwapped = preferences.axesSwapped,
        )
    }.combine(goneLevelScales) { input, scales -> input.copy(goneLevelScales = scales) }

    override val uiState: StateFlow<GradeStudentUIState> = inputs
        .map(GradeStudentUIStateBuilder::build)
        // The screen does not wait for the word.
        .combine(getSyncWord().onStart { emit(SyncWord.Unsaid) }) { state, syncWord -> state.copy(syncWord = syncWord) }
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), GradeStudentUIState.Loading)

    override fun sendCommand(command: GradeStudentCommand) {
        when (command) {
            is GradeStudentCommand.Load -> load(command)
            is GradeStudentCommand.SelectStudent -> selectStudent(command.studentId)
            GradeStudentCommand.PreviousStudent -> stepStudent(step = -1)
            GradeStudentCommand.NextStudent -> stepStudent(step = 1)
            is GradeStudentCommand.OpenLevelSheet -> openLevelSheet(command.criterionId)
            GradeStudentCommand.OpenStudentSheet -> openSheet(GradingSheet.Students)
            GradeStudentCommand.OpenCalculationSheet -> openSheet(GradingSheet.Calculation)
            GradeStudentCommand.CloseSheet -> sheet.value = null
            is GradeStudentCommand.ChooseLevel -> chooseLevel(command)
            is GradeStudentCommand.SetExactPercentText -> setExactPercentText(command.text)
            GradeStudentCommand.ApplyExactPercent -> applyExactPercent()
            is GradeStudentCommand.SetQuickPercent -> setQuickPercent(command)
            is GradeStudentCommand.ClearGrade -> currentTarget(command.criterionId)?.let(writeCommands::clear)
            is GradeStudentCommand.SetAutoAdvance -> autoAdvance.set(command.enabled)
            is GradeStudentCommand.SetAxesSwapped -> axes.set(command.swapped)
        }
    }

    /**
     * Seeds the student only when the request changes: a recreated screen re-sends the route's Load. After Android ended
     * the app the first Load continues with the restored student. If they left the evaluation meanwhile, the screen says
     * so, as it does for an open one: opening somebody else would invite grades for the wrong student.
     */
    private fun load(command: GradeStudentCommand.Load) {
        val previous = request.value
        if (previous == command) return
        if (previous != null && previous.evaluationId != command.evaluationId) writer.reset()
        showStudent(restoredStudentId?.takeIf { previous == null } ?: command.studentId)
        request.value = command
    }

    private fun showStudent(studentId: String) {
        selectedStudentId.value = studentId
        sheet.value = null
        saveStudentId(studentId)
    }

    private fun selectStudent(studentId: String) {
        val results = loadedResults() ?: return
        if (results.evaluation.students.none { it.student.id == studentId }) return
        showStudent(studentId)
    }

    /** Through the list the pickers show, the open student included, so the step starts where they stand in it. */
    private fun stepStudent(step: Int) {
        val results = loadedResults() ?: return
        val current = selectedStudentId.value
        val studentIds = StudentStatusItems.idsOf(results.evaluation, results, keepStudentId = current)
        if (studentIds.size < 2) return
        StudentCycle.neighbour(studentIds, current.orEmpty(), step)?.let(::showStudent)
    }

    private fun openSheet(target: GradingSheet) {
        if (loadedResults() != null) sheet.value = target
    }

    private fun openLevelSheet(criterionId: String) {
        val target = currentTarget(criterionId) ?: return
        sheet.value = GradingSheet.Level(criterionId, GradingSheetTransitions.prefill(target.storedGrade))
    }

    private fun chooseLevel(command: GradeStudentCommand.ChooseLevel) {
        currentTarget(command.criterionId)?.let { writeCommands.chooseLevel(it, command.levelKey) }
    }

    private fun setExactPercentText(text: String) {
        sheet.update { (it as? GradingSheet.Level)?.copy(percentText = text) ?: it }
    }

    private fun applyExactPercent() {
        val open = sheet.value as? GradingSheet.Level ?: return
        currentTarget(open.criterionId)?.let { writeCommands.applyExactPercent(it, open.percentText) }
    }

    private fun setQuickPercent(command: GradeStudentCommand.SetQuickPercent) {
        currentTarget(command.criterionId)?.let { writeCommands.setQuickPercent(it, command.percent) }
    }

    /** Loaded results of the requested evaluation, else null (loading, unavailable, or the previous evaluation's). */
    private fun loadedResults(): EvaluationResults? = (results.value as? GradingResults.Loaded)?.results
        ?.takeIf { it.evaluation.id == request.value?.evaluationId }

    private fun currentTarget(criterionId: String): GradingCommandTarget? =
        loadedResults()?.let { GradingCommandTarget.of(it, selectedStudentId.value, criterionId) }

    private data class Selection(val studentId: String?, val sheet: GradingSheet?)

    private data class GradingPreferences(val autoAdvance: Boolean, val axesSwapped: Boolean, val rounding: ResultRounding)

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
