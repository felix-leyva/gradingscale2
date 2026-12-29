package de.felixlf.gradingscale2.navigation

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.requestFocus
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
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.flowOf
import org.koin.dsl.module
import kotlin.test.Test

/** A device which writes numbers with a comma, seen on the calculator (scale of 10 points, 100 % at the start). */
@OptIn(ExperimentalTestApi::class)
class CommaDecimalsTest {
    private val app = NavTestApp(
        modules = listOf(
            presentationModule,
            calculatorFeatureModule,
            gradeScalesFeatureModule,
            module {
                single { SharingAvailability(isAvailable = false) }
                val scales = persistentListOf(TestGradeScales.first)
                single { SnackbarHostState() }
                single<DispatcherProvider> { MainDispatchers }
                single { GetAllGradeScalesUseCase { flowOf(scales) } }
                single { GetGradeScaleByIdUseCase { id -> flowOf(scales.firstOrNull { it.id == id }) } }
                single { GetLastSelectedGradeScaleIdUseCase { TestGradeScales.first.id } }
                single { SetLastSelectedGradeScaleIdUseCase { Some(Unit) } }
                single { DeleteGradeScaleUseCase { Some(Unit) } }
                single { GetImportedItemsUseCase { flowOf(persistentListOf()) } }
                single { ShowSnackbarUseCase { _, _, _ -> ShowSnackbarUseCase.SnackbarResult.Dismissed } }
                single { EvaluationListScreenEntry { _, _, _, _, _, _ -> } }
                single { NewClassWindowEntry { _, _ -> } }
            },
        ),
        decimalSeparator = ',',
    )

    @Test
    fun `typed points keep their comma and the results use it too`() = app.run {
        openCalculator()

        points().requestFocus()
        points().performTextReplacement("7.5")
        letPass()

        points().assertTextContains("7,5")
        onNodeWithText("7,5 / 10 Points").assertExists()
    }

    @Test
    fun `a cleared field shows the old number with its comma once it is left`() = app.run {
        openCalculator()
        points().requestFocus()
        points().performTextReplacement("7,25")
        letPass()
        points().performTextClearance()
        letPass()

        totalPoints().requestFocus()
        letPass()

        points().assertTextContains("7,25")
        onNodeWithText("7,25 / 10 Points").assertExists()
    }

    private fun ComposeUiTest.openCalculator() = with(app) { navigate { selectTab(Destinations.GradeScaleCalculator) } }

    /** Past the pause after typing. */
    private fun ComposeUiTest.letPass() {
        mainClock.advanceTimeBy(DEBOUNCE_MILLIS)
        with(app) { letPass(DEBOUNCE_MILLIS) }
    }

    private fun ComposeUiTest.points() = onNode(hasSetTextAction() and hasText("Points"))

    private fun ComposeUiTest.totalPoints() = onNode(hasSetTextAction() and hasText("Total points"))

    private companion object {
        const val DEBOUNCE_MILLIS = 500L
    }
}
