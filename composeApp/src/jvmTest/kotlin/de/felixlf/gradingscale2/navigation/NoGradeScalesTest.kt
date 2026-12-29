package de.felixlf.gradingscale2.navigation

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.core.presentation.di.presentationModule
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.entities.usecases.DeleteGradeScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.DeleteWeightedGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetAllWeightedGradesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetGradeScaleByIdUseCase
import de.felixlf.gradingscale2.entities.usecases.GetLastSelectedGradeScaleIdUseCase
import de.felixlf.gradingscale2.entities.usecases.InsertGradeScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.SetLastSelectedGradeScaleIdUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.UpdateGradeScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.UpsertWeightedGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetImportedItemsUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.calculator.di.calculatorFeatureModule
import de.felixlf.gradingscale2.feature.classes.api.NewClassWindowEntry
import de.felixlf.gradingscale2.feature.gradescales.di.gradeScalesFeatureModule
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationListScreenEntry
import de.felixlf.gradingscale2.feature.weightedcalculator.di.weightedCalculatorFeatureModule
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.koin.dsl.module

/** Deleted built-in scales do not come back (#97), so every tab must work without any scale and lead to a new one. */
@OptIn(ExperimentalTestApi::class)
class NoGradeScalesTest {
    private val scales = MutableStateFlow(persistentListOf<GradeScale>())
    private val partialGrade = WeightedGrade(percentage = 0.8, weight = 2.0, uuid = "w1")
    private var lastSelectedId: String? = "builtin-0"
    private val app = NavTestApp(
        listOf(
            presentationModule,
            calculatorFeatureModule,
            gradeScalesFeatureModule,
            weightedCalculatorFeatureModule,
            module {
                single { SharingAvailability(isAvailable = false) }
                single { SnackbarHostState() }
                single<DispatcherProvider> { MainDispatchers }
                single { GetAllGradeScalesUseCase { scales.map { it.toImmutableList() } } }
                single { GetGradeScaleByIdUseCase { id -> scales.map { list -> list.firstOrNull { it.id == id } } } }
                single { GetLastSelectedGradeScaleIdUseCase { lastSelectedId } }
                single { SetLastSelectedGradeScaleIdUseCase { id -> Some(Unit).also { lastSelectedId = id } } }
                single { DeleteGradeScaleUseCase { Some(Unit) } }
                single { InsertGradeScaleUseCase { name, gradeName -> insertScale(name, gradeName) } }
                single { UpdateGradeScaleUseCase { _, _, _ -> error("not used") } }
                single { GetAllWeightedGradesUseCase { flowOf(persistentListOf(partialGrade)) } }
                single { UpsertWeightedGradeUseCase { Some(1) } }
                single { DeleteWeightedGradeUseCase { Some(Unit) } }
                single { GetImportedItemsUseCase { flowOf(persistentListOf()) } }
                single { ShowSnackbarUseCase { _, _, _ -> ShowSnackbarUseCase.SnackbarResult.Dismissed } }
                single { EvaluationListScreenEntry { _, _, _, _, _, _ -> } }
                single { NewClassWindowEntry { _, _ -> } }
            },
        ),
    )

    @Test
    fun `Without scales every tab comes to rest, and a new scale brings the partial grades back`() = app.run {
        onNodeWithText(NO_SCALES).assertIsDisplayed()
        select(Destinations.GradeScaleCalculator)
        onNodeWithText("No grade scales selected").assertIsDisplayed()
        select(Destinations.WeightedGradeCalculator)
        onNodeWithText(NO_SCALES).assertIsDisplayed()

        select(Destinations.GradeScaleList)
        onNodeWithText("Add New Grade Scale").performClick()
        waitForIdle()
        onNode(hasSetTextAction()).performTextReplacement(NEW_NAME)
        waitForIdle()
        onNodeWithText("Save new").performClick()
        waitForIdle()
        onNodeWithText(NO_SCALES).assertDoesNotExist()
        onAllNodesWithText(NEW_NAME).onFirst().assertIsDisplayed()

        select(Destinations.WeightedGradeCalculator)
        onNodeWithText(NO_SCALES).assertDoesNotExist()
        // The list header and the summary card count the same way.
        onAllNodesWithText("1 grade").onFirst().assertIsDisplayed()
    }

    private fun ComposeUiTest.select(tab: Destinations) = with(app) { navigate { selectTab(tab) } }

    private fun insertScale(name: String, gradeName: String): Option<String> {
        scales.value = persistentListOf(newScale(name, gradeName))
        return Some(NEW_ID)
    }

    private fun newScale(name: String, gradeName: String) = GradeScale(
        id = NEW_ID,
        gradeScaleName = name,
        totalPoints = 10.0,
        grades = persistentListOf(Grade(gradeName, 0.5, NEW_ID, name, "g1")),
    )

    private companion object {
        const val NEW_ID = "new"
        const val NEW_NAME = "Own scale"
        const val NO_SCALES = "No grade scales"
    }
}
