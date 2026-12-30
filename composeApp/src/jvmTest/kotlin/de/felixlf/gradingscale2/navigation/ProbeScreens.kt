package de.felixlf.gradingscale2.navigation

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.feature.calculator.api.CalculatorScreenEntry
import de.felixlf.gradingscale2.feature.classes.api.AllStudentsScreenEntry
import de.felixlf.gradingscale2.feature.classes.api.ClassScreenEntry
import de.felixlf.gradingscale2.feature.classes.api.ClassesScreenEntry
import de.felixlf.gradingscale2.feature.classes.api.EditClassWindowEntry
import de.felixlf.gradingscale2.feature.classes.api.NewClassWindowEntry
import de.felixlf.gradingscale2.feature.export.api.ClassExportWindowEntry
import de.felixlf.gradingscale2.feature.export.api.EvaluationExportWindowEntry
import de.felixlf.gradingscale2.feature.gradescales.api.GradeScalesScreenEntry
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.feature.importer.api.ImporterScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationListScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.RubricListScreenEntry
import de.felixlf.gradingscale2.feature.sharing.api.BlockQuestionEntry
import de.felixlf.gradingscale2.feature.sharing.api.ModerationMenuEntry
import de.felixlf.gradingscale2.feature.sharing.api.PersonReportWindowEntry
import de.felixlf.gradingscale2.feature.sharing.api.ReportWindowEntry
import de.felixlf.gradingscale2.feature.sharing.api.ShareWindowEntry
import de.felixlf.gradingscale2.feature.sharing.api.SharingRulesWindowEntry
import de.felixlf.gradingscale2.feature.weightedcalculator.api.WeightedCalculatorScreenEntry
import org.koin.dsl.module

/** Every screen of the app as an empty one that reports its ViewModel and one saved value. */
internal class ProbeScreens(private val isSharingAvailable: Boolean = true) {
    /** The screen composed last: the one the user sees. */
    lateinit var shown: ProbeScreen
        private set

    /** Names of the screens whose ViewModel was cleared, in order. */
    val cleared = mutableListOf<String>()

    /** Scales which Grades List was asked to select. */
    val shownScales = mutableListOf<String>()

    /** Callbacks of the screen, by the name used in its :api entry. */
    private val callbacks = mutableMapOf<String, (String) -> Unit>()

    val module = module {
        single { SnackbarHostState() }
        single {
            GradeScalesScreenEntry { _, _, scaleToShow, onScaleShown, _ ->
                Probe(GRADES_LIST)
                LaunchedEffect(scaleToShow) {
                    scaleToShow?.let {
                        shownScales += it
                        onScaleShown()
                    }
                }
            }
        }
        single { CalculatorScreenEntry { _, _ -> Probe(CALCULATOR) } }
        single { WeightedCalculatorScreenEntry { _, _ -> Probe(WEIGHTED_CALCULATOR) } }
        single { SharingAvailability(isAvailable = isSharingAvailable) }
        single { ShareWindowEntry { _, _, _ -> } }
        single { ReportWindowEntry { _, _, _ -> } }
        single { ModerationMenuEntry { _, _, _, _, _, _, _ -> } }
        single { PersonReportWindowEntry { _, _ -> } }
        single { BlockQuestionEntry { _, _, _ -> } }
        single { SharingRulesWindowEntry { _, _, _ -> } }
        single {
            ImporterScreenEntry { _, _, _, onImported, onOpenCopy, _, _ ->
                Probe(
                    IMPORTER,
                    mapOf(
                        "onImportedRubric" to { id: String -> onImported(ImportPart.Rubrics, id) },
                        "onImportedScale" to { id: String -> onImported(ImportPart.GradeScales, id) },
                        "onOpenMyRubric" to { id: String -> onOpenCopy(ImportPart.Rubrics, id) },
                        "onOpenMyScale" to { id: String -> onOpenCopy(ImportPart.GradeScales, id) },
                    ),
                )
            }
        }
        single {
            RubricListScreenEntry { _, onCreateRubric, onOpenRubric, onFindShared ->
                val findShared = onFindShared?.let { find -> mapOf("onFindShared" to { _: String -> find() }) }.orEmpty()
                Probe(
                    RUBRICS,
                    mapOf("onNewRubric" to { _: String -> onCreateRubric() }, "onOpenRubric" to onOpenRubric) + findShared,
                )
            }
        }
        single {
            CreateRubricScreenEntry { _, onClose, onRubricSaved ->
                Probe(WIZARD, mapOf("onClose" to { _: String -> onClose() }, "onRubricSaved" to onRubricSaved))
            }
        }
        single {
            EditRubricScreenEntry { id, _, onBack, onOpenRubric, onStartGrading, _, _ ->
                Probe(
                    "$EDITOR $id",
                    mapOf(
                        "onBack" to { _: String -> onBack() },
                        "onOpenRubric" to onOpenRubric,
                        "onStartGrading" to { studentId: String -> onStartGrading("e1", studentId) },
                        "onStartGradingWithoutStudents" to { evaluationId: String -> onStartGrading(evaluationId, null) },
                    ),
                )
            }
        }
        single {
            EvaluationListScreenEntry { _, onOpenEvaluation, onStartGrading, isRubricOpen, onNewRubric, _ ->
                Probe(
                    if (isRubricOpen) EVALUATIONS_WITH_OPEN_RUBRIC else EVALUATIONS,
                    mapOf(
                        "onNewRubric" to { _: String -> onNewRubric() },
                        "onOpenEvaluation" to onOpenEvaluation,
                        "onStartGrading" to { studentId: String -> onStartGrading("e1", studentId) },
                    ),
                )
            }
        }
        single {
            EvaluationScreenEntry { id, _, onBack, onStartGrading, _, _ ->
                Probe(
                    "Evaluation $id",
                    mapOf(
                        "onBack" to { _: String -> onBack() },
                        "onStartGrading" to { studentId: String -> onStartGrading(id, studentId) },
                    ),
                )
            }
        }
        single {
            GradeStudentScreenEntry { _, studentId, _, onBack, _ ->
                Probe("Student $studentId", mapOf("onBack" to { _: String -> onBack() }))
            }
        }
        single {
            ClassesScreenEntry { _, onOpenClass, onOpenAllStudents, onOpenEvaluation, _ ->
                Probe(
                    CLASSES,
                    mapOf(
                        "onOpenClass" to onOpenClass,
                        "onOpenAllStudents" to { _: String -> onOpenAllStudents() },
                        "onOpenEvaluation" to onOpenEvaluation,
                    ),
                )
            }
        }
        single {
            ClassScreenEntry { id, _, onBack, onOpenClass, onOpenEvaluation, _ ->
                Probe(
                    "Class $id",
                    mapOf(
                        "onBack" to { _: String -> onBack() },
                        "onOpenClass" to onOpenClass,
                        "onOpenEvaluation" to onOpenEvaluation,
                    ),
                )
            }
        }
        single { AllStudentsScreenEntry { _, onBack -> Probe("All students", mapOf("onBack" to { _: String -> onBack() })) } }
        single { NewClassWindowEntry { _, _ -> } }
        single { EditClassWindowEntry { _, _ -> } }
        single { EvaluationExportWindowEntry { _, _ -> } }
        single { ClassExportWindowEntry { _, _ -> } }
    }

    /** Calls [name] of the shown screen; [argument] is ignored by callbacks without one. */
    fun call(name: String, argument: String = "") = callbacks.getValue(name)(argument)

    fun offers(name: String): Boolean = name in callbacks

    /** A late answer of the shown screen: keeps its callback after another screen took over. */
    fun callback(name: String): (String) -> Unit = callbacks.getValue(name)

    @Composable
    private fun Probe(name: String, screenCallbacks: Map<String, (String) -> Unit> = emptyMap()) {
        val viewModel = viewModel { ProbeViewModel(name, createSavedStateHandle(), onClear = { cleared += it }) }
        var savedText by rememberSaveable { mutableStateOf("") }
        SideEffect {
            shown = ProbeScreen(name, viewModel, savedText) { savedText = it }
            callbacks.clear()
            callbacks += screenCallbacks
        }
    }

    companion object {
        const val GRADES_LIST = "Grades List"
        const val CALCULATOR = "Calculator"
        const val WEIGHTED_CALCULATOR = "Weighted Calculator"
        const val IMPORTER = "Importer"
        const val EVALUATIONS = "Evaluations"
        const val EVALUATIONS_WITH_OPEN_RUBRIC = "Evaluations, continue in Rubrics"
        const val RUBRICS = "Rubrics"
        const val WIZARD = "Wizard"
        const val EDITOR = "Editor"
        const val CLASSES = "Classes"
    }
}
