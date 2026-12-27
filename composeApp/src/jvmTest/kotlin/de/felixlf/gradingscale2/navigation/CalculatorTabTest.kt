package de.felixlf.gradingscale2.navigation

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import arrow.core.Some
import de.felixlf.gradingscale2.core.presentation.di.presentationModule
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.entities.usecases.DeleteGradeScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetGradeScaleByIdUseCase
import de.felixlf.gradingscale2.entities.usecases.GetLastSelectedGradeScaleIdUseCase
import de.felixlf.gradingscale2.entities.usecases.SetLastSelectedGradeScaleIdUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetImportedItemsUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.calculator.di.calculatorFeatureModule
import de.felixlf.gradingscale2.feature.classes.api.NewClassWindowEntry
import de.felixlf.gradingscale2.feature.gradescales.di.gradeScalesFeatureModule
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationListScreenEntry
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.flowOf
import org.koin.dsl.module

/** The calculator reads the chosen scale only when it is created, so it must be dropped when its tab is left. */
@OptIn(ExperimentalTestApi::class)
class CalculatorTabTest {
    private var lastSelectedId: String? = TestGradeScales.first.id
    private val app = NavTestApp(
        listOf(
            presentationModule,
            calculatorFeatureModule,
            gradeScalesFeatureModule,
            module {
                single { SharingAvailability(isAvailable = false) }
                val scales = persistentListOf(TestGradeScales.first, TestGradeScales.second)
                single { SnackbarHostState() }
                single<DispatcherProvider> { MainDispatchers }
                single { GetAllGradeScalesUseCase { flowOf(scales) } }
                single { GetGradeScaleByIdUseCase { id -> flowOf(scales.firstOrNull { it.id == id }) } }
                single { GetLastSelectedGradeScaleIdUseCase { lastSelectedId } }
                single { SetLastSelectedGradeScaleIdUseCase { id -> Some(Unit).also { lastSelectedId = id } } }
                single { DeleteGradeScaleUseCase { Some(Unit) } }
                single { GetImportedItemsUseCase { flowOf(persistentListOf()) } }
                single { ShowSnackbarUseCase { _, _, _ -> ShowSnackbarUseCase.SnackbarResult.Dismissed } }
                single { EvaluationListScreenEntry { _, _, _, _, _, _ -> } }
                single { NewClassWindowEntry { _, _ -> } }
            },
        ),
    )

    @Test
    fun `A scale chosen in Grades List reaches a calculator that was opened before`() = app.run {
        select(Destinations.GradeScaleCalculator)
        assertShown(FIRST)

        select(Destinations.GradeScaleList)
        chooseScale(from = FIRST, to = SECOND)
        select(Destinations.RubricsAndClasses)
        select(Destinations.GradeScaleCalculator)

        assertShown(SECOND)
        select(Destinations.GradeScaleList)
        assertShown(SECOND)
    }

    @Test
    fun `A scale chosen in Grades List reaches a calculator that is opened for the first time`() = app.run {
        chooseScale(from = FIRST, to = SECOND)
        select(Destinations.GradeScaleCalculator)
        assertShown(SECOND)
    }

    private fun ComposeUiTest.select(tab: Destinations) = with(app) { navigate { selectTab(tab) } }

    private fun ComposeUiTest.assertShown(scaleName: String) {
        val other = if (scaleName == FIRST) SECOND else FIRST
        onAllNodesWithText(scaleName).onFirst().assertIsDisplayed()
        onAllNodesWithText(other).fetchSemanticsNodes().let { check(it.isEmpty()) { "$other is shown too" } }
    }

    private fun ComposeUiTest.chooseScale(from: String, to: String) {
        onAllNodesWithText(from).onFirst().performClick()
        waitForIdle()
        onAllNodesWithText(to).onLast().performClick()
        waitForIdle()
    }

    private companion object {
        const val FIRST = "Scale first"
        const val SECOND = "Scale second"
    }
}
