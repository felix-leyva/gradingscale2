package de.felixlf.gradingscale2.features.list

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import de.felixlf.gradingscale2.entities.models.GradeScaleNameAndId
import de.felixlf.gradingscale2.features.list.components.GradeScaleListHeader
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val CARD = "card"
private const val TOTAL = "Total Points"
private const val SELECT = "Select a grade scale"

/** The floating labels stand whole inside the card, on one line, with large text too (#282). */
@OptIn(ExperimentalTestApi::class)
class GradeScaleListHeaderLabelsTest {
    private val fontScales = listOf(1f, 1.3f, 1.5f, 2f)

    /** From the narrowest window with the list pane (840 dp) to a large tablet. */
    @Test
    fun wideHeader_showsTheWholeLabelAndEveryButton() = listOf(442.dp, 502.dp, 562.dp, 900.dp).forEach { width ->
        fontScales.forEach { fontScale ->
            listOf(false, true).forEach { canShare ->
                show(isListPaneVisible = true, width = width, fontScale = fontScale, canShare = canShare) {
                    val case = "card $width, font $fontScale, share $canShare"
                    assertWholeInsideCard(TOTAL, case)
                    assertButtonsWhole(count = if (canShare) 8 else 7, case)
                }
            }
        }
    }

    /** A half-folded tablet has the list pane but no rail, so all buttons there are stand in this header (#396). */
    @Test
    fun wideHeader_hasRoomForTheSettingsToo() = listOf(442.dp, 562.dp, 900.dp).forEach { width ->
        fontScales.forEach { fontScale ->
            show(isListPaneVisible = true, width = width, fontScale = fontScale, canShare = true, onOpenSettings = {}) {
                val case = "card $width, font $fontScale"
                assertWholeInsideCard(TOTAL, case)
                assertButtonsWhole(count = 9, case)
            }
        }
    }

    @Test
    fun compactHeader_showsBothLabelsWhole() = fontScales.forEach { fontScale ->
        show(isListPaneVisible = false, width = 390.dp, fontScale = fontScale) {
            assertWholeInsideCard(SELECT, "font $fontScale")
            assertWholeInsideCard(TOTAL, "font $fontScale")
        }
    }

    /** The card on phones of 320 and 360 dp. A button beside the dropdown cut its label there (#351). */
    @Test
    fun compactHeader_showsTheDropdownLabelWholeOnSmallPhones() {
        listOf(304.dp, 344.dp).forEach { width ->
            assertDropdownLabelWhole(Locale.ENGLISH, SELECT, width)
            assertDropdownLabelWhole(Locale.GERMAN, "Notenschlüssel wählen", width)
        }
        // Not at 304 dp: there the longest label leaves no room for the wider fonts of some desktops.
        assertDropdownLabelWhole(Locale.forLanguageTag("es"), "Elige una escala de notas", 344.dp)
    }

    /** On a new device, whose first screen this is: the label is larger, because it stands inside the empty field (#396). */
    @Test
    fun compactHeader_showsTheDropdownLabelWholeWithoutAChosenScale() = listOf(304.dp, 344.dp, 374.dp).forEach { width ->
        assertDropdownLabelWhole(Locale.ENGLISH, SELECT, width, selectedId = null)
        assertDropdownLabelWhole(Locale.GERMAN, "Notenschlüssel wählen", width, selectedId = null)
        // At 304 dp the longest label is wider than the field, also without the gear.
        if (width > 304.dp) assertDropdownLabelWhole(Locale.forLanguageTag("es"), "Elige una escala de notas", width, selectedId = null)
    }

    /** Every phone width and text size, with and without a chosen scale: the label is never cut (#419). */
    @Test
    fun compactHeader_neverCutsTheDropdownLabel() {
        val failures = mutableListOf<String>()
        mapOf(
            Locale.ENGLISH to SELECT,
            Locale.GERMAN to "Notenschlüssel wählen",
            Locale.forLanguageTag("es") to "Elige una escala de notas",
        ).forEach { (locale, label) ->
            listOf(304.dp, 344.dp, 395.dp).forEach { width ->
                listOf(1f, 2f).forEach { fontScale ->
                    listOf("1", null).forEach { selectedId ->
                        runCatching {
                            inLanguage(locale) {
                                val isListPaneVisible = false
                                show(isListPaneVisible, width, fontScale, onOpenSettings = {}, selectedId = selectedId) {
                                    val case = "$locale, card $width, font $fontScale, chosen $selectedId"
                                    // One word is wider than the field there, so it has to break.
                                    val wordIsWider = locale == Locale.GERMAN && width == 304.dp && fontScale == 2f && selectedId == null
                                    assertReadableInsideCard(label, case, mayBreakWords = wordIsWider)
                                }
                            }
                        }.onFailure { failures += it.message.orEmpty() }
                    }
                }
            }
        }
        assertEquals(emptyList(), failures)
    }

    /** A tap on the empty field floats its label, which then needs the room above the field too. */
    @Test
    fun compactHeader_showsTheDropdownLabelWholeAfterATapOnTheEmptyField() = mapOf(
        Locale.ENGLISH to SELECT,
        Locale.GERMAN to "Notenschlüssel wählen",
        Locale.forLanguageTag("es") to "Elige una escala de notas",
    ).forEach { (locale, label) ->
        listOf(304.dp, 344.dp, 395.dp).forEach { width ->
            inLanguage(locale) {
                show(isListPaneVisible = false, width = width, fontScale = 2f, selectedId = null) {
                    val inside = layout(label).layoutInput.style.fontSize
                    onNodeWithText(label, useUnmergedTree = true).performClick()
                    waitForIdle()
                    assertTrue(layout(label).layoutInput.style.fontSize < inside, "the label did not float")
                    assertReadableInsideCard(label, "$locale, card $width, tapped", mayBreakWords = false)
                }
            }
        }
    }

    /** The gear is the widest that can stand beside the total points. */
    @Test
    fun compactHeader_showsTheTotalPointsWholeBesideTheGear() = mapOf(
        Locale.ENGLISH to TOTAL,
        Locale.GERMAN to "Gesamtpunkte",
        Locale.forLanguageTag("es") to "Puntos totales",
    ).forEach { (locale, label) ->
        listOf(304.dp, 344.dp, 374.dp).forEach { width ->
            fontScales.forEach { fontScale ->
                showFreshDevice(locale, width, fontScale) {
                    assertWholeInsideCard(label, "$locale, card $width, font $fontScale")
                    assertButtonsWhole(count = 3, "$locale, card $width, font $fontScale")
                }
            }
        }
    }

    /** The other tests rely on this check: `isLineEllipsized` never saw a cut label. */
    @Test
    fun aLabelThatIsWiderThanItsRoomCountsAsCut() = runDesktopComposeUiTest {
        setContent { Text("Notenschlüssel wählen", maxLines = 1, modifier = Modifier.width(40.dp)) }
        assertTrue(isCut("Notenschlüssel wählen"))
    }

    private fun showFreshDevice(locale: Locale, width: Dp, fontScale: Float = 1f, assert: ComposeUiTest.() -> Unit) = inLanguage(locale) {
        show(isListPaneVisible = false, width = width, fontScale = fontScale, onOpenSettings = {}, selectedId = null, assert = assert)
    }

    private fun assertDropdownLabelWhole(locale: Locale, label: String, width: Dp, selectedId: String? = "1") = inLanguage(locale) {
        show(isListPaneVisible = false, width = width, fontScale = 1f, onOpenSettings = {}, selectedId = selectedId) {
            assertWholeInsideCard(label, "$locale, card $width, chosen $selectedId")
        }
    }

    private fun inLanguage(locale: Locale, block: () -> Unit) {
        val before = Locale.getDefault()
        Locale.setDefault(locale)
        try {
            block()
        } finally {
            Locale.setDefault(before)
        }
    }

    private fun show(
        isListPaneVisible: Boolean,
        width: Dp,
        fontScale: Float,
        canShare: Boolean = false,
        onOpenSettings: (() -> Unit)? = null,
        selectedId: String? = "1",
        assert: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(width = 1000, height = 600) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = fontScale)) {
                AppTheme {
                    GradeScaleListHeader(
                        isListPaneVisible = isListPaneVisible,
                        gradeScaleItems = persistentListOf(GradeScaleNameAndId(name = "Letter grades", id = "1")),
                        selectedGradeScaleId = selectedId,
                        selectedGradeScaleName = "Letter grades",
                        totalPointsState = TextFieldState("50"),
                        isGridView = false,
                        onToggleViewMode = {},
                        onSelectGradeScaleId = {},
                        onOpenDialog = {},
                        canShare = canShare,
                        onOpenSettings = onOpenSettings,
                        modifier = Modifier.width(width).testTag(CARD),
                    )
                }
            }
        }
        assert()
    }

    private fun ComposeUiTest.assertOneLineInsideCard(label: String, case: String) {
        val card = onNodeWithTag(CARD).getUnclippedBoundsInRoot()
        val bounds = bounds(label)
        assertTrue(bounds.top >= card.top, "$label starts at ${bounds.top}, above the card at ${card.top}, $case")
        assertEquals(1, layout(label).lineCount, "lines of $label, $case")
    }

    /** On one line or wrapped: nothing cut off, no line above the card and, where the words fit, none broken. */
    private fun ComposeUiTest.assertReadableInsideCard(label: String, case: String, mayBreakWords: Boolean) {
        val card = onNodeWithTag(CARD).getUnclippedBoundsInRoot()
        val bounds = bounds(label)
        assertTrue(bounds.top >= card.top, "$label starts at ${bounds.top}, above the card at ${card.top}, $case")
        assertFalse(isCut(label), "$label is cut short, $case")
        assertFalse(layout(label).didOverflowHeight, "$label is lower than its lines, $case")
        if (mayBreakWords) return
        val layout = layout(label)
        (0 until layout.lineCount - 1).forEach { line ->
            assertTrue(label[layout.getLineEnd(line) - 1].isWhitespace(), "$label breaks inside a word, $case")
        }
    }

    private fun ComposeUiTest.assertWholeInsideCard(label: String, case: String) {
        assertOneLineInsideCard(label, case)
        assertFalse(isCut(label), "$label is cut short, $case")
    }

    /** Not `isLineEllipsized`: it is always false on the desktop. */
    private fun ComposeUiTest.isCut(label: String): Boolean = layout(label).multiParagraph.didExceedMaxLines

    private fun ComposeUiTest.assertButtonsWhole(count: Int, case: String) {
        val card = onNodeWithTag(CARD).getUnclippedBoundsInRoot()
        val buttons = onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        buttons.assertCountEquals(count)
        repeat(count) { index ->
            val bounds = buttons[index].getUnclippedBoundsInRoot()
            assertTrue(bounds.width >= 40.dp, "button $index is ${bounds.width} wide, $case")
            assertTrue(bounds.right <= card.right, "button $index ends at ${bounds.right}, past the card, $case")
            assertTrue(bounds.bottom <= card.bottom, "button $index ends at ${bounds.bottom}, below the card, $case")
        }
    }

    private fun ComposeUiTest.layout(label: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        onNodeWithText(label, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        return results.single()
    }

    private fun ComposeUiTest.bounds(label: String) =
        onNodeWithText(label, useUnmergedTree = true).getUnclippedBoundsInRoot()
}
