package de.felixlf.gradingscale2.settings

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import arrow.core.Some
import de.felixlf.gradingscale2.coachmark.CoachMarkTestWorld
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.entities.usecases.GetAllWeightedGradesUseCase
import de.felixlf.gradingscale2.entities.usecases.UpsertWeightedGradeUseCase
import de.felixlf.gradingscale2.feature.settings.di.settingsFeatureModule
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.NavTestApp
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals

/** What a teacher sets for a chosen grade (#397), from the settings window to both calculators. "2" goes from 50 to 80 %. */
@OptIn(ExperimentalTestApi::class)
class ChosenGradeInAppTest {
    /** By their id, in the order in which they were added. */
    private val partialGrades = MutableStateFlow(mapOf(STORED to WeightedGrade(percentage = 0.61, weight = 1.0, uuid = STORED)))

    private val app = NavTestApp(
        CoachMarkTestWorld(seenAtStart = CoachMarkScreen.entries.toSet()).modules + settingsFeatureModule + module {
            single { GetAllWeightedGradesUseCase { partialGrades.map { it.values.toImmutableList() } } }
            single {
                UpsertWeightedGradeUseCase { grade ->
                    partialGrades.update { it + (grade.uuid to grade) }
                    Some(1)
                }
            }
        },
    )

    private fun ComposeUiTest.open(tab: Destinations) = with(app) { navigate { selectTab(tab) } }

    /** Past the pause after which a field shows a number that it was given. */
    private fun ComposeUiTest.letFieldsSettle() {
        mainClock.advanceTimeBy(DEBOUNCE_MILLIS)
        with(app) { letPass(DEBOUNCE_MILLIS) }
    }

    private fun ComposeUiTest.chooseTwo(dropdown: String) {
        onNodeWithText(dropdown).performClick()
        waitForIdle()
        onNode(hasText("2") and hasClickAction() and hasAnyAncestor(isPopup())).performClick()
        letFieldsSettle()
    }

    private fun ComposeUiTest.assertPercentage(expected: String) {
        onNode(hasSetTextAction() and hasText("Percentage")).assertTextContains(expected)
    }

    private fun ComposeUiTest.openSettings() {
        onNode(hasClickAction() and hasContentDescription("Settings")).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.set(option: String) {
        openSettings()
        onNodeWithText(option).performClick()
        waitForIdle()
        onNodeWithText(option).assertIsSelected()
        with(app.systemKeys) { pressBack() }
        letFieldsSettle()
    }

    private fun ComposeUiTest.save() {
        onNodeWithText("SAVE").performClick()
        waitForIdle()
    }

    @Test
    fun `The calculator keeps its number and takes the option with the next choice`() = app.run {
        open(Destinations.GradeScaleCalculator)
        chooseTwo(CALCULATOR_DROPDOWN)
        assertPercentage("50")

        set(HIGHEST)
        assertPercentage("50")
        chooseTwo(CALCULATOR_DROPDOWN)
        assertPercentage("79.99")

        set(MIDDLE)
        assertPercentage("79.99")
        chooseTwo(CALCULATOR_DROPDOWN)
        assertPercentage("64.5")
    }

    @Test
    fun `The weighted calculator keeps its partial grades and takes the option with the next choice`() = app.run {
        open(Destinations.WeightedGradeCalculator)
        onNodeWithContentDescription("Add Grade").performClick()
        letFieldsSettle()
        chooseTwo(DIALOG_DROPDOWN)
        assertPercentage("50")
        save()
        assertEquals(listOf(0.61, 0.5), storedPercentages())

        set(HIGHEST)
        assertEquals(listOf(0.61, 0.5), storedPercentages())
        onNodeWithText("50\u00A0%\u00A0• 0.5\u00A0pts", substring = true).performClick()
        letFieldsSettle()
        assertPercentage("50")
        chooseTwo(DIALOG_DROPDOWN)
        assertPercentage("79.99")
        save()
        assertEquals(listOf(0.61, 0.7999), storedPercentages())
    }

    private fun storedPercentages(): List<Double> = partialGrades.value.values.map { it.percentage }

    @Test
    fun `The option is still chosen after the process ended`() = app.run {
        open(Destinations.GradeScaleCalculator)
        set(HIGHEST)
        openSettings()

        with(app) { endProcessAndReopen() }

        onNodeWithText(HIGHEST).assertIsSelected()
        with(app.systemKeys) { pressBack() }
        letFieldsSettle()
        chooseTwo(CALCULATOR_DROPDOWN)
        assertPercentage("79.99")
    }

    private companion object {
        const val STORED = "stored"
        const val CALCULATOR_DROPDOWN = "Grade Name"
        const val DIALOG_DROPDOWN = "Name of grade"
        const val HIGHEST = "Highest percentage"
        const val MIDDLE = "Middle"
        const val DEBOUNCE_MILLIS = 500L
    }
}
