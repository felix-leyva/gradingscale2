package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme

/**
 * Rail | main | aside with widths from [DesktopWizardWidths], measured from the real incoming constraints (no
 * BoxWithConstraints, compose-ui-previews §4.3), so insets and previews get the same maths. All three slots are always
 * composed in the same order, so their state survives a resize across 1196 dp; the aside is simply not placed when
 * hidden. Main gets the full bounded height (LevelsStep and DescriptorEditor need it); rail and aside wrap their
 * content up to that height.
 */
@Composable
internal fun WizardDesktopRow(
    showsAside: Boolean,
    rail: @Composable () -> Unit,
    main: @Composable () -> Unit,
    aside: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(contents = listOf(rail, main, aside), modifier = modifier) { (railMeasurables, mainMeasurables, asideMeasurables), constraints ->
        val widths = DesktopWizardWidths.forContainer(constraints.maxWidth.toDp(), showsAside)
        val padding = DesktopWizardWidths.PADDING.roundToPx()
        val gap = DesktopWizardWidths.GAP.roundToPx()
        val railWidth = DesktopWizardWidths.RAIL.roundToPx()
        val innerHeight = (constraints.maxHeight - padding * 2).coerceAtLeast(0)

        fun fixedWidth(width: Dp, fillHeight: Boolean): Constraints {
            val px = width.roundToPx()
            return Constraints(minWidth = px, maxWidth = px, minHeight = if (fillHeight) innerHeight else 0, maxHeight = innerHeight)
        }

        val railPlaceables = railMeasurables.map { it.measure(fixedWidth(DesktopWizardWidths.RAIL, fillHeight = false)) }
        val mainPlaceables = mainMeasurables.map { it.measure(fixedWidth(widths.main, fillHeight = true)) }
        val asidePlaceables = widths.aside?.let { asideWidth ->
            asideMeasurables.map { it.measure(fixedWidth(asideWidth, fillHeight = false)) }
        }.orEmpty()

        layout(constraints.maxWidth, constraints.maxHeight) {
            railPlaceables.forEach { it.place(padding, padding) }
            val mainX = padding + railWidth + gap
            mainPlaceables.forEach { it.place(mainX, padding) }
            val asideX = mainX + widths.main.roundToPx() + gap
            asidePlaceables.forEach { it.place(asideX, padding) }
        }
    }
}

@Composable
private fun WizardDesktopRowPreview() = AppTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
        WizardDesktopRow(
            showsAside = true,
            rail = { PreviewSlot(label = "Rail 220 dp", height = 280.dp) },
            main = { PreviewSlot(label = "Main", height = null) },
            aside = { PreviewSlot(label = "Aside ≥ 440 dp", height = 400.dp) },
        )
    }
}

@Composable
private fun PreviewSlot(label: String, height: Dp?) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (height == null) Modifier.fillMaxHeight() else Modifier.height(height))
            .border(1.dp, MaterialTheme.colorScheme.outline),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label)
    }
}

@Preview(widthDp = 1196, heightDp = 600)
@Composable
private fun WizardDesktopRowThreePanePreview() = WizardDesktopRowPreview()
