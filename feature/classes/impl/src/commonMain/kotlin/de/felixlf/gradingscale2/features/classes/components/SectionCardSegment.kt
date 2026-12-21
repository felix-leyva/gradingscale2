package de.felixlf.gradingscale2.features.classes.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors

/** Heading + count as the card's first slice ("Students 6", "Evaluations none yet"). */
@Composable
internal fun SectionHeading(title: String, count: String, position: SegmentPosition, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().outerSegment(position).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            modifier = Modifier.alignByBaseline().semantics { heading() },
        )
        Text(
            text = count,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.alignByBaseline(),
        )
    }
}

/** A slice of the outer card (surfaceContainer, 16 dp) holding a slice of the raised inner list (12 dp). */
@Composable
internal fun InnerSegment(
    innerPosition: SegmentPosition,
    showsDivider: Boolean,
    outerPosition: SegmentPosition = SegmentPosition.Middle,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .outerSegment(outerPosition)
            .padding(start = 8.dp, end = 8.dp, bottom = if (outerPosition.roundsBottom) 8.dp else 0.dp)
            .cardSegment(innerPosition, 12.dp, MaterialTheme.rubricColors.raisedCard, MaterialTheme.colorScheme.outlineVariant),
    ) {
        if (showsDivider) {
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(horizontal = 1.dp),
            )
        }
        content()
    }
}

/** The outer card's slice for one lazy item (surfaceContainer, 16 dp corners). */
@Composable
internal fun Modifier.outerSegment(position: SegmentPosition): Modifier =
    cardSegment(position, 16.dp, MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.colorScheme.outlineVariant)

@Composable
private fun SectionCardSegmentPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.padding(16.dp)) {
            SectionHeading(title = "Students", count = "3", position = SegmentPosition.Top)
            listOf("Jonas Weber", "Mia Koch").forEachIndexed { index, name ->
                InnerSegment(innerPosition = if (index == 0) SegmentPosition.Top else SegmentPosition.Middle, showsDivider = index > 0) {
                    Text(text = name, modifier = Modifier.padding(16.dp))
                }
            }
            InnerSegment(innerPosition = SegmentPosition.Bottom, showsDivider = true, outerPosition = SegmentPosition.Bottom) {
                Text(text = "Sofia Wolf", modifier = Modifier.padding(16.dp))
            }
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun SectionCardSegmentLightPreview() = SectionCardSegmentPreview(darkTheme = false)

@Preview(widthDp = 360)
@Composable
private fun SectionCardSegmentDarkPreview() = SectionCardSegmentPreview(darkTheme = true)
