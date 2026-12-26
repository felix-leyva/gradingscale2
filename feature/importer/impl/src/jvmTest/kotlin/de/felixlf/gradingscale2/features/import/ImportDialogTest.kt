package de.felixlf.gradingscale2.features.import

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.import.ImportUIState
import de.felixlf.gradingscale2.entities.models.remote.GradeDTO
import de.felixlf.gradingscale2.entities.models.remote.GradeScaleDTO
import de.felixlf.gradingscale2.features.import.dialogs.ImportDialog
import de.felixlf.gradingscale2.features.import.dialogs.ImportDialogContent
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class ImportDialogTest {
    private val saveFailedText = "The grade scale could not be saved. Please try again."
    private val scale = GradeScaleDTO(
        gradeScaleName = "Scale",
        country = "Germany",
        grades = listOf(GradeDTO("1", 0.9)),
    )

    @Test
    fun percentages_areShownAsTheGradeScalesListShowsThem() = runComposeUiTest {
        val expected = listOf(
            0.57 to "57%",
            0.29 to "29%",
            0.58 to "58%",
            0.895 to "89.5%",
            2.0 / 3.0 to "66.67%",
            0.0 to "0%",
            1.0 to "100%",
        )
        val grades = expected.mapIndexed { index, (percentage, _) -> GradeDTO("Grade $index", percentage) }
        setContent {
            AppTheme { ImportDialog(scale.copy(grades = grades), saveFailed = false, onConfirm = {}, onDismiss = {}) }
        }

        expected.forEach { (_, text) -> onNodeWithText(text).assertIsDisplayed() }
    }

    @Test
    fun failureMessage_isShownWhenTheSaveFailed() = runComposeUiTest {
        setContent { AppTheme { ImportDialog(scale, saveFailed = true, onConfirm = {}, onDismiss = {}) } }

        onNodeWithText(saveFailedText).assertIsDisplayed()
    }

    @Test
    fun failureMessage_isAnnouncedPolitely() = runComposeUiTest {
        setContent { AppTheme { ImportDialog(scale, saveFailed = true, onConfirm = {}, onDismiss = {}) } }

        onNodeWithText(saveFailedText)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    @Test
    fun failureMessage_isAbsentBeforeAFailure() = runComposeUiTest {
        setContent { AppTheme { ImportDialog(scale, saveFailed = false, onConfirm = {}, onDismiss = {}) } }

        onNodeWithText(saveFailedText).assertDoesNotExist()
    }

    @Test
    fun failureMessage_staysVisible_whenThePreviewDoesNotFit() = runComposeUiTest {
        val manyGrades = (1..30).map { GradeDTO("Grade $it", it / 30.0) }
        setContent {
            AppTheme {
                Box(modifier = Modifier.size(width = 320.dp, height = 200.dp)) {
                    ImportDialogContent(scale.copy(grades = manyGrades), saveFailed = true)
                }
            }
        }

        onNodeWithText(saveFailedText).assertIsDisplayed()
        onNodeWithText("Grade 30").assertIsNotDisplayed()
        onNodeWithText("Grade 30").performScrollTo().assertIsDisplayed()
        onNodeWithText(saveFailedText).assertIsDisplayed()
    }

    @Test
    fun screen_passesTheFailureToItsDialog() = runComposeUiTest {
        val state = ImportUIState(
            countryGradingScales = persistentListOf(),
            displayedGradeScaleDTO = scale,
            selectedCountry = null,
            error = null,
            isLoading = false,
            saveFailed = true,
        )
        setContent { AppTheme { ImportScreen(uiState = state, onSendCommand = {}) } }

        onNodeWithText(saveFailedText).assertIsDisplayed()
    }
}
