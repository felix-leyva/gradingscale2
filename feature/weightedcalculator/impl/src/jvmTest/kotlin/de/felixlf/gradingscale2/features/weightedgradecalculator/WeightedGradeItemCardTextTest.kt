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
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGradeWithName
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.WeightedGradeItemCard
import de.felixlf.gradingscale2.theme.AppTheme
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** #418: on phones with large text the card read "Gewichtung: 1 (…" instead of the weight and its share. */
@OptIn(ExperimentalTestApi::class)
class WeightedGradeItemCardTextTest {
    private companion object {
        /** A phone leaves 16 dp on each side of the card. */
        val PHONE_CARD_WIDTHS = listOf(320, 360, 411).map { it - 32 }

        /** The narrowest card of the grid on wide windows. */
        const val GRID_CARD_WIDTH = 300

        /** As the card writes them, but with plain spaces. */
        val SHORT_LINES = mapOf(
            "en" to listOf("95 % • 0.95 pts", "Weight: 1 (50 %)"),
            "es" to listOf("95 % • 0.95 pts", "Peso: 1 (50 %)"),
            "de" to listOf("95 % • 0.95 Pkt.", "Gewichtung: 1 (50 %)"),
        )
        val LONG_LINES = mapOf(
            "en" to listOf("87.65 % • 10.96 pts", "Weight: 12.5 (33.33 %)"),
            "es" to listOf("87.65 % • 10.96 pts", "Peso: 12.5 (33.33 %)"),
            "de" to listOf("87.65 % • 10.96 Pkt.", "Gewichtung: 12.5 (33.33 %)"),
        )
    }

    @Test
    fun `the lines of a partial grade are complete on narrow cards with large text`() {
        val problems = mutableListOf<String>()
        val contents = listOf(
            Triple(WeightedGradeItemCardFixture.short, WeightedGradeItemCardFixture.SHORT_TOTAL_WEIGHT, SHORT_LINES),
            Triple(WeightedGradeItemCardFixture.long, WeightedGradeItemCardFixture.LONG_TOTAL_WEIGHT, LONG_LINES),
        )
        forEachLanguage { language ->
            (PHONE_CARD_WIDTHS + GRID_CARD_WIDTH).forEach { cardWidth ->
                listOf(1f, 1.3f, 2f).forEach { fontScale ->
                    contents.forEach { (item, totalWeight, lines) ->
                        runComposeUiTest {
                            setContent { Card(cardWidth, fontScale, item, totalWeight) }
                            waitForIdle()
                            val case = "$language card $cardWidth dp ${(fontScale * 100).toInt()} %"
                            val texts = cardTexts()
                            lines.getValue(language).forEach { line ->
                                val text = texts.singleOrNull { it.plainText == line }
                                when {
                                    text == null -> problems += "$case: no \"$line\""
                                    text.isCut -> problems += "$case: \"$line\" is cut"
                                    text.isClipped -> problems += "$case: \"$line\" is clipped by its parent"
                                    text.splitsWord -> problems += "$case: \"$line\" is broken inside a word"
                                }
                            }
                        }
                    }
                }
            }
        }

        assertEquals("", problems.joinToString("\n"))
    }

    @Test
    fun `the lines stand beside the badge while each fits there on one line, else below it`() {
        forEachLanguage { language ->
            val (percentageLine, weightLine) = SHORT_LINES.getValue(language)

            runComposeUiTest {
                setContent { ShortCard(cardWidth = 411 - 32, fontScale = 1f) }
                assertTrue(startsAfterBadge(percentageLine), language)
                assertTrue(startsAfterBadge(weightLine), language)
            }
            runComposeUiTest {
                setContent { ShortCard(cardWidth = 320 - 32, fontScale = 2f) }
                assertTrue(!startsAfterBadge(percentageLine), language)
                assertTrue(!startsAfterBadge(weightLine), language)
            }
        }
    }

    private fun ComposeUiTest.startsAfterBadge(line: String): Boolean {
        waitForIdle()
        val texts = cardTexts()
        val badgeName = texts.single { it.text == WeightedGradeItemCardFixture.short.name }.node
        return texts.single { it.plainText == line }.node.positionInRoot.x > badgeName.positionInRoot.x + badgeName.size.width
    }

    private val CardText.plainText: String get() = text.replace('\u00A0', ' ')

    private fun forEachLanguage(check: (language: String) -> Unit) {
        val before = Locale.getDefault()
        try {
            SHORT_LINES.keys.forEach { language ->
                Locale.setDefault(Locale.forLanguageTag(language))
                check(language)
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    @Composable
    private fun ShortCard(cardWidth: Int, fontScale: Float) =
        Card(cardWidth, fontScale, WeightedGradeItemCardFixture.short, WeightedGradeItemCardFixture.SHORT_TOTAL_WEIGHT)

    @Composable
    private fun Card(cardWidth: Int, fontScale: Float, item: WeightedGradeWithName, totalWeight: Double) =
        CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
            AppTheme {
                Box(Modifier.width(cardWidth.dp)) {
                    WeightedGradeItemCard(item = item, totalWeight = totalWeight, onEditClick = {}, onDeleteClick = {})
                }
            }
        }
}
