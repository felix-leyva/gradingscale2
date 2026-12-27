package de.felixlf.gradingscale2.features.list

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import de.felixlf.gradingscale2.entities.features.list.GradeScaleListUIState
import de.felixlf.gradingscale2.entities.util.MockGradeScalesGenerator
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

private const val TITLE = "No grade scales"
private const val ADD = "Add New Grade Scale"

@OptIn(ExperimentalTestApi::class)
class GradeScaleListNoScalesTest {
    private val opened = mutableListOf<GradeScaleListDialogCommand>()
    private val progress = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)

    @Test
    fun withoutScalesTheScreenOffersToCreateOne() = runComposeUiTest {
        setContent { AppTheme { GradeScaleListScreen(uiState = state(isLoading = false), onOpenDialog = { opened += it }) } }
        waitForIdle()

        onNodeWithText(TITLE).assertIsDisplayed()
        onNode(progress).assertDoesNotExist()
        onNodeWithText(ADD).performClick()

        assertEquals<List<GradeScaleListDialogCommand>>(listOf(GradeScaleListDialogCommand.AddNewGradeScale), opened)
    }

    @Test
    fun whileLoadingNothingSaysThatThereAreNoScales() = runComposeUiTest {
        setContent { AppTheme { GradeScaleListScreen(uiState = state(isLoading = true)) } }
        waitForIdle()

        onNodeWithText(TITLE).assertDoesNotExist()
        onNodeWithText(ADD).assertDoesNotExist()
    }

    @Test
    fun withAScaleTheListIsShown() = runComposeUiTest {
        val scale = MockGradeScalesGenerator().gradeScales.first()
        val names = persistentListOf(GradeScaleListUIState.GradeScaleNameWithId(scale.gradeScaleName, scale.id))
        setContent { AppTheme { GradeScaleListScreen(uiState = GradeScaleListUIState(scale, names)) } }
        waitForIdle()

        onNodeWithText(TITLE).assertDoesNotExist()
        onNodeWithText(scale.sortedGrades.first().namedGrade).assertIsDisplayed()
    }

    private fun state(isLoading: Boolean) =
        GradeScaleListUIState(selectedGradeScale = null, gradeScalesNamesWithId = persistentListOf(), isLoading = isLoading)
}
