package de.felixlf.gradingscale2.features.gradeexport

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import de.felixlf.gradingscale2.entities.features.export.SheetTable
import de.felixlf.gradingscale2.entities.features.export.TableCell
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class GradeTablePreviewTest {
    private fun table(vararg rows: List<String>): SheetTable {
        val cells = rows.map { row -> row.map { TableCell.Text(it) }.toImmutableList() }
        return SheetTable(header = cells.first(), rows = cells.drop(1).toImmutableList())
    }

    private fun ComposeUiTest.show(table: SheetTable) {
        setContent { AppTheme { GradeTablePreview(table, Modifier.width(WIDTH.dp)) } }
        waitForIdle()
    }

    private fun ComposeUiTest.boundsOf(text: String): DpRect = onNodeWithText(text).getUnclippedBoundsInRoot()

    private fun ComposeUiTest.swipeSideways() {
        onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.CollectionInfo)).performTouchInput { swipeLeft() }
        waitForIdle()
    }

    @Test
    fun theFirstColumn_staysWhileTheOthersScrollSideways() = runComposeUiTest {
        show(
            table(
                listOf("Student", "Sentence structure", "Word choice and range", "Conjugation of verbs", "Grade"),
                listOf("Ana", "one", "two", "three", "four"),
            ),
        )
        val header = boundsOf("Student")
        val name = boundsOf("Ana")
        val value = boundsOf("one")

        swipeSideways()

        assertEquals(header, boundsOf("Student"))
        assertEquals(name, boundsOf("Ana"))
        assertTrue(boundsOf("one").left < value.left)
        assertEquals(name.top, boundsOf("one").top)
        assertEquals(name.height, boundsOf("one").height)
    }

    @Test
    fun aLongName_wraps_andLeavesHalfOfTheViewToTheOtherColumns() = runComposeUiTest {
        show(
            table(
                listOf("Student", "Sentence structure", "Word choice and range"),
                listOf("Ana", "one", "two"),
                listOf(LONG_NAME, "three", "four"),
            ),
        )

        assertEquals((WIDTH / 2).dp, boundsOf(LONG_NAME).width)
        assertTrue(boundsOf(LONG_NAME).height > boundsOf("Ana").height)
        assertEquals(boundsOf(LONG_NAME).height, boundsOf("three").height)
    }

    @Test
    fun aLongWord_isNotBrokenForTheSakeOfTheHalf_butLeavesAThird() = runComposeUiTest {
        show(
            table(
                listOf("Student", "Sentence structure", "Word choice and range"),
                listOf("Ana", "one", "two"),
                listOf(LONG_WORD, "three", "four"),
            ),
        )

        val width = boundsOf(LONG_WORD).width
        assertTrue(width > (WIDTH / 2).dp)
        assertTrue(width <= (WIDTH * 2 / 3).dp)
    }

    @Test
    fun aLongName_takesWhatTheOtherColumnsLeave() = runComposeUiTest {
        show(table(listOf("Student", "%"), listOf(LONG_NAME, "1")))

        assertTrue(boundsOf(LONG_NAME).width > (WIDTH / 2).dp)
        // Up to a pixel per column is lost when the rest of the width is shared.
        assertTrue(boundsOf(LONG_NAME).width + boundsOf("1").width >= (WIDTH - 2).dp)
    }

    private companion object {
        const val WIDTH = 320
        const val LONG_NAME = "Maximiliane Alexandra Schwarzenberger-Oberhausen"
        const val LONG_WORD = "Wolfeschlegelsteinhausenbergerdorff"
    }
}
