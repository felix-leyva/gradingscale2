package de.felixlf.gradingscale2.uicomponents

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.times
import androidx.compose.ui.unit.width
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.models.GradeScaleNameAndId
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkHelpButton
import kotlinx.collections.immutable.persistentListOf
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The row of both calculators on phones of 320, 360 and 390 dp, inside their margins of 16 dp. */
@OptIn(ExperimentalTestApi::class)
class GradeScaleSelectorRowTest {
    /** [isCut] asks for what did not fit in the one line: `isLineEllipsized` is always false on the desktop. */
    private data class Label(val fontSize: TextUnit, val isCut: Boolean, val lineCount: Int, val top: Dp)

    private data class Places(
        val row: DpRect,
        val selector: DpRect,
        val help: DpRect,
        val settings: DpRect,
        val label: Label,
    ) {
        val isOneRow = help.top < selector.bottom
    }

    private val labels = mapOf("en" to "Select a grade scale", "es" to "Elige una escala de notas", "de" to "Notenschlüssel wählen")

    @Test
    fun `The label is whole beside the buttons, or has the whole row`() = assertWholeOrInOwnRow(selectedId = "1", labelSize = 12.sp)

    /** On a new device. The label is larger than above, because it stands inside the empty field. */
    @Test
    fun `The label is whole or has the whole row without a chosen scale too`() = assertWholeOrInOwnRow(selectedId = null, labelSize = 16.sp)

    @Test
    fun `With text of the normal size the label is always whole`() = labels.keys.forEach { language ->
        listOf(288, 328, 358).forEach { width ->
            listOf(null, "1").forEach { selectedId ->
                val places = placesOf(language, width, fontScale = 1f, selectedId = selectedId)
                assertFalse(places.label.isCut, "$language, $width dp, chosen $selectedId")
            }
        }
    }

    /** The window of these tests is low: a wrapped label inside the empty field must not keep it busy for ever. */
    @Test
    fun `The largest German label wraps on the smallest phone`() = listOf(null, "1").forEach { selectedId ->
        val label = placesOf("de", width = 288, fontScale = 2f, selectedId = selectedId).label
        assertTrue(label.lineCount > 1, "chosen $selectedId: $label")
    }

    @Test
    fun `The first choice may move the buttons up`() {
        assertFalse(placesOf("de", width = 288, fontScale = 1f, selectedId = null).isOneRow)
        assertTrue(placesOf("de", width = 288, fontScale = 1f).isOneRow)
    }

    @Test
    fun `A chosen scale that is not in the list counts as none`() {
        val none = placesOf("de", width = 288, fontScale = 1f, selectedId = null)
        val gone = placesOf("de", width = 288, fontScale = 1f, selectedId = "gone")

        assertEquals(none, gone)
    }

    private fun assertWholeOrInOwnRow(selectedId: String?, labelSize: TextUnit) = labels.keys.forEach { language ->
        listOf(288, 328, 358).forEach { width ->
            listOf(1f, 1.3f, 2f).forEach { fontScale ->
                val places = placesOf(language, width, fontScale, selectedId = selectedId)
                val case = "$language, $width dp, font $fontScale: $places"

                assertEquals(labelSize, places.label.fontSize, case)
                if (places.isOneRow) {
                    assertFalse(places.label.isCut, case)
                    assertTrue(places.selector.right <= places.help.left, case)
                } else {
                    assertEquals(width.dp, places.selector.width, case)
                }
                // A label that is wider than the phone wraps, and the row makes room for what reaches above the field.
                assertFalse(places.label.isCut, case)
                assertTrue(places.label.top >= places.row.top - ONE_LINE_ABOVE_THE_ROW * fontScale - 1.dp, case)
                listOf(places.help, places.settings).forEach { button ->
                    assertTrue(button.width >= 48.dp && button.height >= 48.dp, case)
                    assertTrue(button.left >= places.row.left && button.right <= places.row.right, case)
                    assertTrue(button.top >= places.row.top && button.bottom <= places.row.bottom, case)
                }
                assertEquals(places.help.right, places.settings.left, case)
                assertEquals(places.row.right, places.settings.right, case)
            }
        }
    }

    @Test
    fun `In German the label wraps on the smallest phone with the largest text only`() = listOf(288, 328, 358).forEach { width ->
        listOf(1f, 1.3f, 2f).forEach { fontScale ->
            val wraps = width == 288 && fontScale == 2f
            assertEquals(wraps, placesOf("de", width, fontScale).label.lineCount > 1, "$width dp, font $fontScale")
        }
    }

    @Test
    fun `German is one row on the smallest phone, and two with large text`() {
        assertTrue(placesOf("de", width = 288, fontScale = 1f).isOneRow)
        assertFalse(placesOf("de", width = 288, fontScale = 1.3f).isOneRow)
        assertFalse(placesOf("de", width = 358, fontScale = 2f).isOneRow)
    }

    @Test
    fun `The name of the chosen scale moves nothing`() = listOf(1f, 1.3f, 2f).forEach { fontScale ->
        val short = placesOf("en", width = 288, fontScale = fontScale, scaleName = "A")
        val long = placesOf("en", width = 288, fontScale = fontScale, scaleName = "Grades of the upper school, " + "very ".repeat(20))

        assertEquals(short, long)
    }

    @Test
    fun `Without buttons the dropdown has the row`() {
        var selector = DpRect(0.dp, 0.dp, 0.dp, 0.dp)
        var row = selector
        runDesktopComposeUiTest(width = 400, height = 300) {
            setContent { Row(width = 288, fontScale = 1f, scaleName = "A", selectedId = "1", hasButtons = false) }
            selector = onNodeWithTag(SELECTOR).getUnclippedBoundsInRoot()
            row = onNodeWithTag(ROW).getUnclippedBoundsInRoot()
        }

        assertEquals(row, selector)
        assertNotEquals(0.dp, row.height)
    }

    private fun placesOf(
        language: String,
        width: Int,
        fontScale: Float,
        scaleName: String = "Letter grades",
        selectedId: String? = "1",
    ): Places {
        val before = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag(language))
        try {
            lateinit var places: Places
            runDesktopComposeUiTest(width = 400, height = 300) {
                setContent { Row(width, fontScale, scaleName, selectedId, hasButtons = true) }
                places = Places(
                    row = boundsOf(ROW),
                    selector = boundsOf(SELECTOR),
                    help = touchBoundsOf(HELP),
                    settings = touchBoundsOf(SETTINGS),
                    label = labelOf(labels.getValue(language)),
                )
            }
            return places
        } finally {
            Locale.setDefault(before)
        }
    }

    @Composable
    private fun Row(width: Int, fontScale: Float, scaleName: String, selectedId: String?, hasButtons: Boolean) =
        CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
            AppTheme {
                GradeScaleSelectorRow(
                    items = persistentListOf(GradeScaleNameAndId("Other", "0"), GradeScaleNameAndId(scaleName, "1")),
                    selectedItemId = selectedId,
                    onSelectionChange = {},
                    modifier = Modifier.width(width.dp).testTag(ROW),
                    selectorModifier = Modifier.testTag(SELECTOR),
                ) {
                    if (hasButtons) {
                        CoachMarkHelpButton(CoachMarkScreen.GradeScaleCalculator, Modifier.testTag(HELP))
                        SettingsButton(onClick = {}, modifier = Modifier.testTag(SETTINGS))
                    }
                }
            }
        }

    private fun ComposeUiTest.boundsOf(tag: String): DpRect = onNodeWithTag(tag).getUnclippedBoundsInRoot()

    /** What a finger hits, which is also the room the button takes. In a density of 1. */
    private fun ComposeUiTest.touchBoundsOf(tag: String): DpRect =
        onNodeWithTag(tag).fetchSemanticsNode().touchBoundsInRoot.let { DpRect(it.left.dp, it.top.dp, it.right.dp, it.bottom.dp) }

    private fun ComposeUiTest.labelOf(text: String): Label {
        val results = mutableListOf<TextLayoutResult>()
        onNodeWithText(text, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        val top = onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot().top
        return results.single().let { Label(it.layoutInput.style.fontSize, it.multiParagraph.didExceedMaxLines, it.lineCount, top) }
    }

    private companion object {
        const val ROW = "row"
        const val SELECTOR = "selector"
        const val HELP = "help"
        const val SETTINGS = "settings"

        /** Half a line of the floating label, which every caller of the row leaves free above it. */
        val ONE_LINE_ABOVE_THE_ROW = 8.dp
    }
}
