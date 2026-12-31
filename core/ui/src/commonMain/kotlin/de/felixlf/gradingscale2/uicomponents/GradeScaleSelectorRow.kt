package de.felixlf.gradingscale2.uicomponents

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_select_grade_scale
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.models.GradeScaleNameAndId
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkHelpButton
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

private val ButtonGap = 4.dp

/** What an outlined field keeps free on both sides of its label, both of a floating one and of one inside the field. */
private val LabelPadding = 32.dp

/**
 * The [GradeScaleSelectorDropdown] with the [buttons] of its screen: beside it while that leaves room for its whole label,
 * else below it, at the end. A label wider than the whole row wraps, and the row then starts higher by the room that the
 * floating label needs.
 * Until a scale is chosen the label stands inside the field and is larger, so the first choice may move the buttons up beside
 * the dropdown. The name of the scale has no say, or they would jump with every other choice too.
 * [selectorModifier] is for the dropdown alone, for example its help mark.
 */
@Composable
fun GradeScaleSelectorRow(
    items: PersistentList<GradeScaleNameAndId>,
    selectedItemId: String?,
    onSelectionChange: (String?) -> Unit,
    modifier: Modifier = Modifier,
    selectorModifier: Modifier = Modifier,
    buttons: @Composable () -> Unit,
) {
    val label = stringResource(Res.string.gradescale_list_select_grade_scale)
    val hasSelection = items.any { it.id == selectedItemId }
    val labelStyle = if (hasSelection) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyLarge
    val floatingLabelStyle = MaterialTheme.typography.bodySmall
    val textMeasurer = rememberTextMeasurer()
    Layout(
        contents = listOf(
            { GradeScaleSelectorDropdown(items, selectedItemId, onSelectionChange, selectorModifier) },
            { Row { buttons() } },
        ),
        modifier = modifier.fillMaxWidth(),
    ) { (selectors, buttonRows), constraints ->
        val rowWidth = constraints.maxWidth
        val buttonRow = buttonRows.single().measure(Constraints(maxWidth = rowWidth))
        val besideButtons = rowWidth - buttonRow.width - if (buttonRow.width > 0) ButtonGap.roundToPx() else 0
        val labelWidth = textMeasurer.measure(label, labelStyle, maxLines = 1, softWrap = false, density = this).size.width
        val isOneRow = buttonRow.width == 0 || besideButtons >= labelWidth + LabelPadding.roundToPx()
        val selectorWidth = if (isOneRow) besideButtons else rowWidth
        val selector = selectors.single().measure(Constraints.fixedWidth(selectorWidth))
        // A floating label stands half above its field. Callers leave room for one line of it, so the row adds the rest, also
        // before a scale is chosen: a tap on the empty field floats its label.
        val labelRoom = Constraints(maxWidth = (selectorWidth - LabelPadding.roundToPx()).coerceAtLeast(0))
        val floating = textMeasurer.measure(label, floatingLabelStyle, constraints = labelRoom, density = this)
        val floatingLabelTop = (floating.size.height - floating.size.height / floating.lineCount) / 2
        val rowHeight = if (isOneRow) maxOf(selector.height, buttonRow.height) else selector.height
        val height = floatingLabelTop + rowHeight + if (isOneRow) 0 else buttonRow.height
        layout(rowWidth, height) {
            selector.placeRelative(0, floatingLabelTop + Alignment.CenterVertically.align(selector.height, rowHeight))
            val buttonsTop = if (isOneRow) Alignment.CenterVertically.align(buttonRow.height, rowHeight) else rowHeight
            buttonRow.placeRelative(rowWidth - buttonRow.width, floatingLabelTop + buttonsTop)
        }
    }
}

@Composable
private fun GradeScaleSelectorRowPreview(darkTheme: Boolean, selectedItemId: String? = "1") = AppTheme(darkTheme = darkTheme) {
    Surface {
        GradeScaleSelectorRow(
            items = persistentListOf(GradeScaleNameAndId(name = "Grades 1 to 6", id = "1")),
            selectedItemId = selectedItemId,
            onSelectionChange = {},
        ) {
            CoachMarkHelpButton(CoachMarkScreen.GradeScaleCalculator)
            SettingsButton(onClick = {})
        }
    }
}

@Preview(widthDp = 358)
@Composable
private fun GradeScaleSelectorRowLightPreview() = GradeScaleSelectorRowPreview(darkTheme = false)

/** The buttons in a row of their own. */
@Preview(widthDp = 288, fontScale = 2f, locale = "de")
@Composable
private fun GradeScaleSelectorRowHugeFontDarkPreview() = GradeScaleSelectorRowPreview(darkTheme = true)

/** Nothing is chosen on a new device: the larger label needs the whole row here. */
@Preview(widthDp = 328, locale = "es")
@Composable
private fun GradeScaleSelectorRowNoneChosenPreview() = GradeScaleSelectorRowPreview(darkTheme = false, selectedItemId = null)
