package de.felixlf.gradingscale2.features.import

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
import kotlin.test.assertEquals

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

    private val sourceUrl = "https://www.ihk.de/pr%C3%B6fung?id=1"
    private val scaleWithSource = scale.copy(
        grades = (1..51).map { GradeDTO("Grade $it", 1.0 - it / 51.0) },
        source = sourceUrl,
        checked = "2026-12-30",
    )

    /** The content without the dialog, whose window would bring its own handler. */
    private fun ComposeUiTest.showContent(gradeScale: GradeScaleDTO, saveFailed: Boolean = false, onOpen: (String) -> Unit = {}) {
        val uriHandler = object : UriHandler {
            override fun openUri(uri: String) = onOpen(uri)
        }
        setContent {
            CompositionLocalProvider(LocalUriHandler provides uriHandler) {
                AppTheme {
                    Box(modifier = Modifier.size(width = 320.dp, height = 400.dp)) {
                        ImportDialogContent(gradeScale, saveFailed)
                    }
                }
            }
        }
    }

    @Test
    fun source_isShownAboveTheGradesAndOpensItsExactAddress() = runComposeUiTest {
        val opened = mutableListOf<String>()
        showContent(scaleWithSource, saveFailed = true) { opened += it }

        onNodeWithText("Checked on 2026-12-30").assertIsDisplayed()
        onNodeWithText(saveFailedText).assertIsDisplayed()
        onNodeWithText("Source: ihk.de").assertIsDisplayed().performClick()
        waitForIdle()

        assertEquals(listOf(sourceUrl), opened)
        onNodeWithText("Grade 51").performScrollTo().assertIsDisplayed()
        onNodeWithText(saveFailedText).assertIsDisplayed()
    }

    @Test
    fun source_thatNothingCanOpen_doesNothing() = runComposeUiTest {
        var attempts = 0
        showContent(scaleWithSource) {
            attempts++
            error("No browser")
        }

        onNodeWithText("Source: ihk.de").performClick()
        waitForIdle()

        assertEquals(1, attempts)
        onNodeWithText("Source: ihk.de").assertIsDisplayed()
    }

    @Test
    fun entryWithoutAValidSource_showsNeitherSourceNorDate() {
        listOf(null, "http://ihk.de/").forEach { source ->
            runComposeUiTest {
                showContent(scale.copy(source = source, checked = "2026-12-30"))

                onNodeWithText("Source", substring = true).assertDoesNotExist()
                onNodeWithText("Checked", substring = true).assertDoesNotExist()
                onNodeWithText("90%").assertIsDisplayed()
            }
        }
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
