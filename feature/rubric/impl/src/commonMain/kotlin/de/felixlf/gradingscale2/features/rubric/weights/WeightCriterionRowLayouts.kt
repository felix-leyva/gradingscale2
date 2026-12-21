package de.felixlf.gradingscale2.features.rubric.weights

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.features.rubric.components.CriteriaRowLayout
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.rubric.fontScaledSize

/** Phone: below this the name would break mid-word, so field and lock move under it instead (like custom levels). */
private val PHONE_NAME_MIN_WIDTH = 110.dp

/** Desktop: names start at the design's 128 dp column and may grow to 200 dp before wrapping, both font-scaled. */
private val DESKTOP_NAME_MIN_WIDTH = 128.dp
private val DESKTOP_NAME_MAX_WIDTH = 200.dp

/**
 * Phone weight row: swatch · name · field + lock on one line while the name keeps [PHONE_NAME_MIN_WIDTH] (scaled with
 * the font), else field + lock wrap right-aligned below the name ([CriteriaRowLayout], spec §11); then the note slot
 * and the slider.
 */
@Composable
internal fun PhoneCriterionRowContent(
    swatch: @Composable () -> Unit,
    label: @Composable (Modifier) -> Unit,
    slider: @Composable (Modifier) -> Unit,
    field: @Composable () -> Unit,
    lockButton: @Composable () -> Unit,
    note: @Composable (Modifier) -> Unit,
) {
    CriteriaRowLayout(
        nameMinWidth = fontScaledSize(PHONE_NAME_MIN_WIDTH),
        minRowHeight = 0.dp,
        leading = swatch,
        nameContent = { label(Modifier) },
        controls = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                field()
                lockButton()
            }
        },
        modifier = Modifier.fillMaxWidth(),
        horizontalGap = 8.dp,
    )
    note(Modifier.padding(start = 22.dp))
    slider(Modifier.fillMaxWidth().padding(top = WEIGHT_ROW_LINE_GAP).height(32.dp))
}

/** Desktop dialog weight row: swatch · name (wrapping, 128–200 dp × font scale) · slider · field · lock, then the note. */
@Composable
internal fun DesktopCriterionRowContent(
    swatch: @Composable () -> Unit,
    label: @Composable (Modifier) -> Unit,
    slider: @Composable (Modifier) -> Unit,
    field: @Composable () -> Unit,
    lockButton: @Composable () -> Unit,
    note: @Composable (Modifier) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        swatch()
        label(Modifier.widthIn(min = fontScaledSize(DESKTOP_NAME_MIN_WIDTH), max = fontScaledSize(DESKTOP_NAME_MAX_WIDTH)))
        slider(Modifier.weight(1f))
        field()
        lockButton()
    }
    note(Modifier.padding(start = 24.dp))
}

@Composable
private fun WeightCriterionRowLayoutsPreview(isDesktop: Boolean) = AppTheme {
    val colorScheme = MaterialTheme.colorScheme
    Surface(color = colorScheme.surfaceContainer) {
        Column(modifier = Modifier.padding(12.dp)) {
            val swatch: @Composable () -> Unit = { Box(Modifier.size(14.dp).background(colorScheme.primary)) }
            val label: @Composable (Modifier) -> Unit = { Text("Sentence structure and word order", modifier = it) }
            val slider: @Composable (Modifier) -> Unit = { Box(it.height(32.dp).background(colorScheme.secondaryContainer)) }
            val field: @Composable () -> Unit = { Box(Modifier.size(width = 64.dp, height = 40.dp).background(colorScheme.surface)) }
            val lock: @Composable () -> Unit = { Box(Modifier.size(44.dp).background(colorScheme.tertiaryContainer)) }
            val note: @Composable (Modifier) -> Unit = { Text("Back to 50%.", style = MaterialTheme.typography.bodySmall, modifier = it) }
            if (isDesktop) {
                DesktopCriterionRowContent(swatch, label, slider, field, lock, note)
            } else {
                PhoneCriterionRowContent(swatch, label, slider, field, lock, note)
            }
        }
    }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun PhoneCriterionRowContentHugeFontPreview() = WeightCriterionRowLayoutsPreview(isDesktop = false)

@Preview(widthDp = 560, fontScale = 1.3f)
@Composable
private fun DesktopCriterionRowContentLargeFontPreview() = WeightCriterionRowLayoutsPreview(isDesktop = true)
