package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.shared.SharedImportUIState
import de.felixlf.gradingscale2.entities.features.shared.SharedListState
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The words of the two parts stay whole on a narrow phone with large text (#421), as on the public screen (#350). */
@OptIn(ExperimentalTestApi::class)
class SharedPartSelectorTest {
    private val deviceLocale = Locale.getDefault()
    private var width by mutableStateOf(360)
    private var fontScale by mutableStateOf(1f)

    @AfterTest
    fun restoreLocale() = Locale.setDefault(deviceLocale)

    private fun screen(language: String, block: ComposeUiTest.() -> Unit) {
        Locale.setDefault(Locale.forLanguageTag(language))
        runDesktopComposeUiTest(width = 420, height = 1200) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                    AppTheme {
                        // The list pane keeps 16 dp on both sides of the filters.
                        Box(Modifier.width((width - 32).dp)) {
                            SharedFilters(STATE, AdaptiveLayout.Phone, SharedScreenCallbacks())
                        }
                    }
                }
            }
            block()
        }
    }

    /** Lines that end inside a word. */
    private fun ComposeUiTest.brokenWords(label: String): List<String> {
        val layouts = mutableListOf<TextLayoutResult>()
        onNodeWithText(label, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        return (0 until layout.lineCount - 1).map { layout.getLineEnd(it) }
            .filter { end -> !label[end - 1].isWhitespace() && !label[end].isWhitespace() }
            .map { end -> "${label.take(end)}|${label.drop(end)}" }
    }

    private fun ComposeUiTest.assertWholeWords(labels: List<String>) = listOf(1f, 1.15f, 1.3f, 1.5f, 2f).forEach { scale ->
        (320..420 step 4).forEach { dp ->
            fontScale = scale
            width = dp
            waitForIdle()
            labels.forEach { assertEquals(emptyList(), brokenWords(it), "$dp dp at $scale") }
        }
    }

    @Test
    fun germanWordsDoNotBreak() = screen("de") { assertWholeWords(listOf("Notenschlüssel", "Raster")) }

    @Test
    fun spanishWordsDoNotBreak() = screen("es") { assertWholeWords(listOf("Escalas de notas", "Rúbricas")) }

    /** Nothing changes where the words fitted before, even on the narrowest phone. */
    @Test
    fun atNormalTextTheSegmentsStayBesideEachOther() = screen("de") {
        fontScale = 1f
        width = 320
        waitForIdle()
        val scales = onNodeWithText("Notenschlüssel").getUnclippedBoundsInRoot()
        val rubrics = onNodeWithText("Raster").getUnclippedBoundsInRoot()

        assertTrue(rubrics.left > scales.left && rubrics.top == scales.top, "$scales, $rubrics")
    }

    private companion object {
        val STATE = SharedScreenState(ImportPart.GradeScales, "DE", SharedImportUIState(list = SharedListState.Loading))
    }
}
