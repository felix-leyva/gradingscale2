package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** The table of descriptors only where its columns hold normal words, on any screen (issue #68). */
@OptIn(ExperimentalTestApi::class)
class DescriptorLayoutTest {
    @Test
    fun `The table starts where each of six columns has 108 dp`() {
        assertLayout(CriteriaTreeLayout.Phone, width = 847.dp, levelCount = 6)
        assertLayout(CriteriaTreeLayout.Desktop, width = 848.dp, levelCount = 6)
        assertLayout(CriteriaTreeLayout.Phone, width = 815.dp, levelCount = 6, widths = DescriptorTableWidths.Editor)
        assertLayout(CriteriaTreeLayout.Desktop, width = 816.dp, levelCount = 6, widths = DescriptorTableWidths.Editor)
    }

    @Test
    fun `The number of levels counts, and many levels scroll in a table`() {
        assertLayout(CriteriaTreeLayout.Phone, width = 523.dp, levelCount = 3)
        assertLayout(CriteriaTreeLayout.Desktop, width = 524.dp, levelCount = 3)
        assertLayout(CriteriaTreeLayout.Phone, width = 955.dp, levelCount = 7)
        assertLayout(CriteriaTreeLayout.Desktop, width = 956.dp, levelCount = 7)
        assertLayout(CriteriaTreeLayout.Desktop, width = 548.dp, levelCount = 8)
    }

    @Test
    fun `Larger text needs wider columns`() {
        assertLayout(CriteriaTreeLayout.Phone, width = 1327.dp, levelCount = 6, fontScale = 2f)
        assertLayout(CriteriaTreeLayout.Desktop, width = 1328.dp, levelCount = 6, fontScale = 2f)
        assertLayout(CriteriaTreeLayout.Phone, width = 548.dp, levelCount = 8, fontScale = 2f)
    }

    @Test
    fun `The phone never has the table`() =
        assertLayout(CriteriaTreeLayout.Phone, width = 2000.dp, levelCount = 3, screenLayout = CriteriaTreeLayout.Phone)

    /** Why 108 dp: the usual long words of a descriptor stay whole. */
    @Test
    fun `Usual words fit on one line of the narrowest column`() {
        listOf("satisfactory", "insufficient", "vocabulary", "noticeable", "irregular").forEach { word ->
            assertEquals(1, linesOf(word, cellWidth = 108.dp), word)
        }
        assertEquals(2, linesOf("satisfactory", cellWidth = 98.dp))
    }

    private fun linesOf(word: String, cellWidth: Dp): Int {
        val layouts = mutableListOf<TextLayoutResult>()
        runDesktopComposeUiTest(width = 400, height = 300) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    AppTheme {
                        DescriptorTableCell(
                            text = word,
                            column = DescriptorPreviewData.germanModel.columns.first(),
                            criterionName = "Accents",
                            isEditing = true,
                            modifier = Modifier.width(cellWidth),
                        )
                    }
                }
            }
            onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        }
        return layouts.single().lineCount
    }

    private fun assertLayout(
        expected: CriteriaTreeLayout,
        width: Dp,
        levelCount: Int,
        widths: DescriptorTableWidths = DescriptorTableWidths.Wizard,
        fontScale: Float = 1f,
        screenLayout: CriteriaTreeLayout = CriteriaTreeLayout.Desktop,
    ) = runDesktopComposeUiTest(width = 100, height = 100) {
        var layout: CriteriaTreeLayout? = null
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                layout = descriptorLayout(screenLayout, width, levelCount, widths)
            }
        }
        waitForIdle()
        assertEquals(expected, layout, "$levelCount levels in $width")
    }
}
