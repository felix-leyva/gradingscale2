package de.felixlf.gradingscale2.features.weightedgradecalculator.dialogs

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import de.felixlf.gradingscale2.entities.TestStateProducer
import de.felixlf.gradingscale2.entities.features.weightedgradecalculator.dialog.WeightedGradeDialogUIModelWithEvents
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.compose.KoinIsolatedContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.BeforeTest

/** The dialog with its real UIModel over a scale with the thresholds 85, 70 and 0. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
abstract class GradeEditDialogFixture {
    private val scale = GradeScale(
        id = "s",
        gradeScaleName = "Scale",
        totalPoints = 10.0,
        grades = persistentListOf(
            Grade(namedGrade = "A", percentage = 0.85, idOfGradeScale = "s", nameOfScale = "Scale", uuid = "a"),
            Grade(namedGrade = "B", percentage = 0.7, idOfGradeScale = "s", nameOfScale = "Scale", uuid = "b"),
            Grade(namedGrade = "C", percentage = 0.0, idOfGradeScale = "s", nameOfScale = "Scale", uuid = "c"),
        ),
    )
    protected val saved = mutableListOf<WeightedGrade>()
    protected var decimals by mutableStateOf(ShownDecimals.Two)
    private val koin = koinApplication {
        modules(
            module {
                viewModel {
                    val producer = TestStateProducer(CoroutineScope(SupervisorJob() + Dispatchers.Main))
                    WeightedGradeDialogViewModelWithEvents(
                        WeightedGradeDialogUIModelWithEvents(
                            stateProducer = producer,
                            getChosenGradeStrategyUseCase = { flowOf(CalculationStrategies.default) },
                            getResultRoundingUseCase = {
                                snapshotFlow { CalculationStrategies.resultRounding(CalculationSettings(decimals = decimals)) }
                            },
                        ),
                    )
                }
            },
        )
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() {
        koin.close()
        Dispatchers.resetMain()
    }

    protected fun runDialog(
        percentage: Double,
        weight: Double = 2.0,
        block: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(width = 400, height = 900) {
        setContent {
            KoinIsolatedContext(koin) {
                AppTheme {
                    GradeEditDialog(
                        grade = WeightedGrade(percentage = percentage, weight = weight, uuid = "w1"),
                        gradeScale = scale,
                        onSave = { saved += it },
                        onDelete = {},
                        onDismiss = {},
                    )
                }
            }
        }
        letPass()
        block()
    }

    /** Past the short pause after which a field that was left shows the number as the app writes it. */
    protected fun ComposeUiTest.letPass() {
        waitForIdle()
        mainClock.advanceTimeBy(500)
        waitForIdle()
    }

    protected fun ComposeUiTest.field(label: String) = onNode(hasSetTextAction() and hasText(label))

    protected fun ComposeUiTest.quickButton(percentText: String) = onNodeWithContentDescription("Set to $percentText")

    protected fun ComposeUiTest.click(percentText: String) {
        quickButton(percentText).performClick()
        letPass()
    }

    protected fun ComposeUiTest.save() {
        onNodeWithText("SAVE").performClick()
        waitForIdle()
    }
}
