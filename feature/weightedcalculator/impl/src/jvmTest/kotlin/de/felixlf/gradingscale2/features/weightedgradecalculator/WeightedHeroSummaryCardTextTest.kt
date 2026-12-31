package de.felixlf.gradingscale2.features.weightedgradecalculator

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGradeSummary
import de.felixlf.gradingscale2.features.weightedgradecalculator.WeightedHeroSummaryCardFixture.LONG_SCALE_NAME
import de.felixlf.gradingscale2.features.weightedgradecalculator.WeightedHeroSummaryCardFixture.grades
import de.felixlf.gradingscale2.features.weightedgradecalculator.WeightedHeroSummaryCardFixture.longSummary
import de.felixlf.gradingscale2.features.weightedgradecalculator.WeightedHeroSummaryCardFixture.shortSummary
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.WeightedHeroSummaryCard
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** #401: on narrow phones with large text the card lost the "%", the unit of the points and the scale name. */
@OptIn(ExperimentalTestApi::class)
class WeightedHeroSummaryCardTextTest {
    private companion object {
        const val ROUNDING_PX = 1f

        /** Narrower than this, "…" is all that would be left of a name. At density 1 these are dp. */
        const val MIN_NAME_PX = 100
    }

    private val pointsTexts = mapOf("en" to "37.55 / 40.25 pts", "es" to "37.55 / 40.25 pts", "de" to "37.55 / 40.25 Pkt.")

    @Test
    fun `no text of the card is lost on narrow phones with large text`() {
        val problems = mutableListOf<String>()
        forEachPhone { phone, pointsText ->
            val texts = texts()
            val percentage = texts.singleOrNull { it.text == "87.65 %" }
            val points = texts.singleOrNull { it.text == pointsText }
            if (percentage?.layout?.lineCount != 1) problems += "$phone: percentage not on one line"
            if (points?.layout?.lineCount != 1) problems += "$phone: points not on one line"
            if (texts.none { it.text == LONG_SCALE_NAME }) problems += "$phone: no scale name"
            texts.forEach { text ->
                val isEllipsized = text.text == LONG_SCALE_NAME &&
                    text.layout.layoutInput.overflow == TextOverflow.Ellipsis &&
                    text.node.size.width >= MIN_NAME_PX
                if (text.isCut && !isEllipsized) problems += "$phone: \"${text.text}\" is cut"
                if (text.isClipped) problems += "$phone: \"${text.text}\" is clipped by its parent"
                if (text.splitsWord) problems += "$phone: \"${text.text}\" is broken inside a word"
            }
        }

        assertEquals("", problems.joinToString("\n"))
    }

    @Test
    fun `the hint of an empty card breaks between words only`() {
        val problems = mutableListOf<String>()
        forEachPhone(summary = null) { phone, _ ->
            texts().forEach { text ->
                val isName = text.text == LONG_SCALE_NAME
                if ((!isName && text.isCut) || text.isClipped || text.splitsWord) problems += "$phone: \"${text.text}\""
            }
        }

        assertEquals("", problems.joinToString("\n"))
    }

    @Test
    fun `the result goes below the donut only while it does not fit beside it`() = runComposeUiTest {
        var summary by mutableStateOf(shortSummary)
        setContent { Card(widthDp = 360, fontScale = 1f, summary = summary) }

        assertTrue(isBesideDonut("90 %"))
        summary = longSummary
        assertTrue(!isBesideDonut("87.65 %"))
        summary = shortSummary
        assertTrue(isBesideDonut("90 %"))
    }

    private fun ComposeUiTest.isBesideDonut(percentage: String): Boolean {
        waitForIdle()
        val texts = texts()
        val donutGrade = texts.single { it.text == "2+" }.node
        return texts.single { it.text == percentage }.node.positionInRoot.x > donutGrade.positionInRoot.x + donutGrade.size.width
    }

    private fun forEachPhone(
        summary: WeightedGradeSummary? = longSummary,
        check: ComposeUiTest.(phone: String, pointsText: String) -> Unit,
    ) {
        val before = Locale.getDefault()
        try {
            pointsTexts.forEach { (language, pointsText) ->
                Locale.setDefault(Locale.forLanguageTag(language))
                listOf(320, 360, 390).forEach { widthDp ->
                    listOf(1f, 1.3f, 2f).forEach { fontScale ->
                        runComposeUiTest {
                            setContent { Card(widthDp, fontScale, summary) }
                            waitForIdle()
                            check("$language $widthDp dp ${(fontScale * 100).toInt()} %", pointsText)
                        }
                    }
                }
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    /** As wide as on a phone, where the screen leaves 16 dp on each side. */
    @Composable
    private fun Card(widthDp: Int, fontScale: Float, summary: WeightedGradeSummary?) =
        CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
            AppTheme {
                Box(Modifier.width((widthDp - 32).dp)) {
                    WeightedHeroSummaryCard(
                        weightedGradeSummary = summary,
                        weightedGrades = if (summary == null) persistentListOf() else grades,
                        totalWeight = if (summary == null) 0.0 else 40.25,
                        scaleName = LONG_SCALE_NAME,
                    )
                }
            }
        }

    private fun ComposeUiTest.texts(): List<CardText> =
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .map { node ->
                val layouts = mutableListOf<TextLayoutResult>()
                runOnUiThread { node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) }
                CardText(node, layouts.single())
            }

    private class CardText(val node: SemanticsNode, val layout: TextLayoutResult) {
        val text: String = layout.layoutInput.text.text

        /**
         * Neither of the two usual questions works here: isLineEllipsized stays false on the desktop, and hasVisualOverflow
         * is true for every short Text, whose result is laid out again at the full width it was offered.
         */
        val isCut: Boolean = layout.multiParagraph.didExceedMaxLines ||
            (0 until layout.lineCount).any { layout.getLineRight(it) - layout.getLineLeft(it) > node.size.width + ROUNDING_PX } ||
            layout.multiParagraph.height > node.size.height + ROUNDING_PX

        val isClipped: Boolean = node.boundsInRoot.width < node.size.width || node.boundsInRoot.height < node.size.height

        /** A colon or a "+" belongs to its word too, so only a space or a hyphen may end a line. */
        val splitsWord: Boolean = (0 until layout.lineCount - 1).any { line ->
            val end = layout.getLineEnd(line)
            end in 1 until text.length && !text[end - 1].isWhitespace() && text[end - 1] != '-' && !text[end].isWhitespace()
        }
    }
}
