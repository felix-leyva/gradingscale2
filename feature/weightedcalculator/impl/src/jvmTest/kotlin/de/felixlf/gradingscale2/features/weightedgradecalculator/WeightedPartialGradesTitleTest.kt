package de.felixlf.gradingscale2.features.weightedgradecalculator

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.WeightedPhoneTop
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.WeightedWideTop
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.weightedCalculatorPreviewState
import de.felixlf.gradingscale2.theme.AppTheme
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** #451: with large text "Partial grades" touched the count, and the total weight after it was not whole. */
@OptIn(ExperimentalTestApi::class)
class WeightedPartialGradesTitleTest {
    private data class Language(val tag: String, val heading: String, val count: String, val countAndWeight: String)

    private val languages = listOf(
        Language("en", "Partial grades", "2 grades", "2 grades • Total weight: 3"),
        Language("es", "Notas parciales", "2 notas", "2 notas • Peso total: 3"),
        Language("de", "Teilnoten", "2 Noten", "2 Noten • Gesamtgewichtung: 3"),
    )

    @Test
    fun `the count and the total weight are whole and apart from the heading with large text`() {
        val problems = mutableListOf<String>()
        forEach(fontScales = listOf(1f, 1.3f, 2f)) { case, heading, count ->
            val title = heading.node.boundsInRoot
            val counted = count.node.boundsInRoot
            val isBelow = counted.top >= title.bottom

            if (!isBelow && counted.left - title.right < MIN_GAP_PX) problems += "$case: the count touches the heading"
            listOf(heading, count).forEach { text ->
                if (text.isCut) problems += "$case: \"${text.text}\" is cut"
                if (text.isClipped) problems += "$case: \"${text.text}\" is clipped by its parent"
                if (text.splitsWord) problems += "$case: \"${text.text}\" is broken inside a word"
            }
        }

        assertEquals("", problems.joinToString("\n"))
    }

    @Test
    fun `the count stands at the end of the heading's line where both fit`() {
        forEach(fontScales = listOf(1f)) { case, heading, count ->
            val title = heading.node.boundsInRoot
            val counted = count.node.boundsInRoot

            assertTrue(counted.top < title.bottom && counted.left > title.right, case)
            assertEquals(title.center.y, counted.center.y, ROUNDING_PX, case)
            assertEquals(heading.node.parent!!.boundsInRoot.right - END_PADDING_PX, counted.right, ROUNDING_PX, case)
        }
    }

    private fun forEach(fontScales: List<Float>, check: (case: String, heading: CardText, count: CardText) -> Unit) {
        val before = Locale.getDefault()
        try {
            languages.forEach { language ->
                Locale.setDefault(Locale.forLanguageTag(language.tag))
                fontScales.forEach { fontScale ->
                    checkTop(
                        "${language.tag} wide ${(fontScale * 100).toInt()} %",
                        fontScale,
                        PANE_DP,
                        check,
                        language.heading,
                        language.countAndWeight,
                    ) {
                        WeightedWideTop(weightedCalculatorPreviewState(), {}, {})
                    }
                    checkTop(
                        "${language.tag} phone ${(fontScale * 100).toInt()} %",
                        fontScale,
                        PHONE_DP,
                        check,
                        language.heading,
                        language.count,
                    ) {
                        WeightedPhoneTop(weightedCalculatorPreviewState(), {}, {}, {})
                    }
                }
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    private fun checkTop(
        case: String,
        fontScale: Float,
        width: Int,
        check: (case: String, heading: CardText, count: CardText) -> Unit,
        heading: String,
        count: String,
        content: @Composable () -> Unit,
    ) = runComposeUiTest {
        // At density 1 these are px.
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                AppTheme { Box(Modifier.width(width.dp)) { content() } }
            }
        }
        waitForIdle()
        check(case, heading(heading), count(count))
    }

    private fun ComposeUiTest.heading(text: String): CardText = cardTexts().single { it.text == text }

    /** On phones the result card counts the grades too, above the heading. */
    private fun ComposeUiTest.count(text: String): CardText = cardTexts().last { it.text == text }

    private companion object {
        /** Beside the list pane of a half-folded tablet, without the grid's 24 dp on each side. */
        const val PANE_DP = 536 - 48

        /** A 360 dp phone without the list's 16 dp on each side. */
        const val PHONE_DP = 360 - 32

        const val MIN_GAP_PX = 8f
        const val END_PADDING_PX = 4f
        const val ROUNDING_PX = 1f
    }
}
