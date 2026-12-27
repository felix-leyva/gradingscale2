package de.felixlf.gradingscale2.navigation

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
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
import kotlin.test.assertTrue

private const val STATUS_BAR = 24
private const val LIST_TITLE = "Grade Scales"

/** On a tablet the list of scales stands beside the screen, and needs the same insets as the screen (#282). */
@OptIn(ExperimentalTestApi::class)
class ScaleListPaneInsetsTest {
    private val app = NavTestApp(
        modules = listOf(
            presentationModule,
            calculatorFeatureModule,
            gradeScalesFeatureModule,
            module {
                val scales = persistentListOf(TestGradeScales.first)
                single { SharingAvailability(isAvailable = false) }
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
        systemBars = TestSystemBars(top = STATUS_BAR),
    )

    @Test
    fun `The list of scales beside Grades List starts below the status bar`() = assertBelowStatusBar(Destinations.GradeScaleList)

    @Test
    fun `The list of scales beside the calculator starts below the status bar`() =
        assertBelowStatusBar(Destinations.GradeScaleCalculator)

    private fun assertBelowStatusBar(tab: Destinations) = app.run(widthDp = 1280, heightDp = 720) {
        with(app) { navigate { selectTab(tab) } }

        val top = onNodeWithText(LIST_TITLE).getUnclippedBoundsInRoot().top
        assertTrue(top >= STATUS_BAR.dp, "$LIST_TITLE starts at $top, under the status bar")
    }
}
