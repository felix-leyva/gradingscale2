package de.felixlf.gradingscale2.features.list

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import de.felixlf.gradingscale2.entities.models.GradeScaleNameAndId
import de.felixlf.gradingscale2.features.list.components.GradeScaleListHeader
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertTrue

private const val CARD = "card"
private const val LABEL_LINE = 16
private const val TOTAL = "Total Points"
private const val SELECT = "Select a grade scale"

/** The floating labels stand whole inside the card, on one line, with large text too (#282). */
@OptIn(ExperimentalTestApi::class)
class GradeScaleListHeaderLabelsTest {
    private val fontScales = listOf(1f, 1.3f, 1.5f, 2f)

    @Test
    fun wideHeader_showsTheWholeTotalPointsLabel() = fontScales.forEach { fontScale ->
        show(isListPaneVisible = true, width = 900.dp, fontScale = fontScale) {
            assertInsideCard(TOTAL, fontScale)
            assertOneLine(TOTAL, fontScale)
        }
    }

    @Test
    fun compactHeader_showsBothLabelsWhole() = fontScales.forEach { fontScale ->
        show(isListPaneVisible = false, width = 390.dp, fontScale = fontScale) {
            listOf(SELECT, TOTAL).forEach {
                assertInsideCard(it, fontScale)
                assertOneLine(it, fontScale)
            }
        }
    }

    private fun show(isListPaneVisible: Boolean, width: Dp, fontScale: Float, assert: ComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width = 1000, height = 600) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = fontScale)) {
                    AppTheme {
                        GradeScaleListHeader(
                            isListPaneVisible = isListPaneVisible,
                            gradeScaleItems = persistentListOf(GradeScaleNameAndId(name = "Letter grades", id = "1")),
                            selectedGradeScaleId = "1",
                            selectedGradeScaleName = "Letter grades",
                            totalPointsState = TextFieldState("50"),
                            isGridView = false,
                            onToggleViewMode = {},
                            onSelectGradeScaleId = {},
                            onOpenDialog = {},
                            modifier = Modifier.width(width).testTag(CARD),
                        )
                    }
                }
            }
            assert()
        }

    private fun ComposeUiTest.assertInsideCard(label: String, fontScale: Float) {
        val card = onNodeWithTag(CARD).getUnclippedBoundsInRoot()
        val bounds = bounds(label)
        assertTrue(bounds.top >= card.top, "$label starts at ${bounds.top}, above the card at ${card.top}, font $fontScale")
    }

    /** One line is as high as the floating label's line, two are twice that. */
    private fun ComposeUiTest.assertOneLine(label: String, fontScale: Float) {
        val height = bounds(label).height
        assertTrue(height < (LABEL_LINE * fontScale * 1.5f).dp, "$label is $height high, font $fontScale")
    }

    private fun ComposeUiTest.bounds(label: String) =
        onNodeWithText(label, useUnmergedTree = true).getUnclippedBoundsInRoot()
}
