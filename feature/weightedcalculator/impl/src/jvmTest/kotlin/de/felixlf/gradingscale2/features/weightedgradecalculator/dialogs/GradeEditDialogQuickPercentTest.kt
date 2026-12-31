package de.felixlf.gradingscale2.features.weightedgradecalculator.dialogs

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import de.felixlf.gradingscale2.entities.TestStateProducer
import de.felixlf.gradingscale2.entities.features.weightedgradecalculator.dialog.WeightedGradeDialogUIModelWithEvents
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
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
import kotlin.test.Test
import kotlin.test.assertEquals

/** The buttons write the text of the field too, because a state that does not change would leave it as it is. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class GradeEditDialogQuickPercentTest {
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
    private val saved = mutableListOf<WeightedGrade>()
    private val koin = koinApplication {
        modules(
            module {
                viewModel {
                    val producer = TestStateProducer(CoroutineScope(SupervisorJob() + Dispatchers.Main))
                    WeightedGradeDialogViewModelWithEvents(
                        WeightedGradeDialogUIModelWithEvents(producer) { flowOf(CalculationStrategies.default) },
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

    private fun runDialog(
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
    private fun ComposeUiTest.letPass() {
        waitForIdle()
        mainClock.advanceTimeBy(500)
        waitForIdle()
    }

    private fun ComposeUiTest.field(label: String) = onNode(hasSetTextAction() and hasText(label))

    private fun ComposeUiTest.quickButton(percentText: String) = onNodeWithContentDescription("Set to $percentText")

    private fun ComposeUiTest.click(percentText: String) {
        quickButton(percentText).performClick()
        letPass()
    }

    private fun ComposeUiTest.save() {
        onNodeWithText("SAVE").performClick()
        waitForIdle()
    }

    @Test
    fun `a click fills the field, selects the button and is saved`() {
        mapOf("100%" to 1.0, "0%" to 0.0).forEach { (percentText, percentage) ->
            saved.clear()
            runDialog(percentage = 0.75) {
                quickButton(percentText).assertIsNotSelected()
                onNodeWithText("B: 70–84.99%").assertExists()

                click(percentText)

                field("Percentage").assertTextContains(percentText.removeSuffix("%"))
                quickButton(percentText).assertIsSelected()
                save()
                assertEquals(listOf(percentage), saved.map { it.percentage })
            }
        }
    }

    @Test
    fun `a cleared field gets its text back although the percentage was 100 already`() = runDialog(percentage = 1.0) {
        field("Percentage").requestFocus()
        field("Percentage").performTextClearance()
        letPass()

        click("100%")

        field("Percentage").assertTextContains("100")
        save()
        assertEquals(1.0, saved.single().percentage)
    }

    @Test
    fun `a typed number that nearly is 100 gives way to the button for good`() = runDialog(percentage = 0.75) {
        field("Percentage").requestFocus()
        field("Percentage").performTextReplacement("99.995")
        letPass()
        field("Percentage").assertTextContains("99.995")

        click("100%")
        field("Weight").requestFocus()
        letPass()

        field("Percentage").assertTextContains("100")
        save()
        assertEquals(1.0, saved.single().percentage)
    }

    @Test
    fun `typed points that nearly are the total give way to the button for good`() = runDialog(percentage = 1.0, weight = 1.0) {
        field("Score").requestFocus()
        field("Score").performTextReplacement("0.999")
        letPass()
        field("Score").assertTextContains("0.999")

        click("100%")
        field("Score").assertTextContains("1")
        field("Weight").requestFocus()
        letPass()

        field("Percentage").assertTextContains("100")
        field("Score").assertTextContains("1")
        save()
        assertEquals(1.0, saved.single().percentage)
    }

    @Test
    fun `typed points give way to the zero button`() = runDialog(percentage = 0.75) {
        field("Score").requestFocus()
        field("Score").performTextReplacement("1.5")
        letPass()

        click("0%")
        field("Weight").requestFocus()
        letPass()

        save()
        assertEquals(0.0, saved.single().percentage)
    }

    @Test
    fun `a second click keeps the value`() = runDialog(percentage = 0.75) {
        click("100%")
        click("100%")

        quickButton("100%").assertIsSelected()
        field("Percentage").assertTextContains("100")
        save()
        assertEquals(1.0, saved.single().percentage)
    }
}
