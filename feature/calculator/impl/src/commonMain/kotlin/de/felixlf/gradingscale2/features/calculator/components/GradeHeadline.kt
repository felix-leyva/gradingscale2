package de.felixlf.gradingscale2.features.calculator.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme

private val BESIDE_GAP = 20.dp
private val BELOW_GAP = 12.dp
private val TEXT_GAP = 4.dp

/**
 * The badge with percentage and points beside it, or above them where one of the two would break there: a narrow card or
 * large text (#289). It asks the texts how wide they are, so no screen width or text size has to be guessed.
 */
@Composable
internal fun GradeHeadline(
    badge: @Composable () -> Unit,
    percentageText: String,
    pointsText: String,
    modifier: Modifier = Modifier,
) {
    Layout(
        contents = listOf(badge, { PercentageText(percentageText) }, { PointsText(pointsText) }),
        modifier = modifier,
    ) { (badges, percentages, points), constraints ->
        val width = constraints.maxWidth
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val grade = badges.single().measure(loose)
        val percentage = percentages.single().measure(loose)
        val score = points.single().measure(loose)

        val textGap = TEXT_GAP.roundToPx()
        val textsHeight = percentage.height + textGap + score.height
        val textsWidth = maxOf(
            percentages.single().maxIntrinsicWidth(constraints.maxHeight),
            points.single().maxIntrinsicWidth(constraints.maxHeight),
        )
        val besideWidth = grade.width + BESIDE_GAP.roundToPx() + textsWidth

        if (besideWidth <= width) {
            val height = maxOf(grade.height, textsHeight)
            val start = (width - besideWidth) / 2
            val textStart = start + grade.width + BESIDE_GAP.roundToPx()
            val textTop = (height - textsHeight) / 2
            layout(width, height) {
                grade.placeRelative(start, (height - grade.height) / 2)
                percentage.placeRelative(textStart, textTop)
                score.placeRelative(textStart, textTop + percentage.height + textGap)
            }
        } else {
            val textTop = grade.height + BELOW_GAP.roundToPx()
            layout(width, textTop + textsHeight) {
                grade.placeRelative((width - grade.width) / 2, 0)
                percentage.placeRelative((width - percentage.width) / 2, textTop)
                score.placeRelative((width - score.width) / 2, textTop + percentage.height + textGap)
            }
        }
    }
}

@Composable
private fun PercentageText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun PointsText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Preview(widthDp = 320)
@Composable
private fun GradeHeadlineBesidePreview() = AppTheme {
    GradeHeadline(badge = { GradeBadge("B", 0.85) }, percentageText = "85%", pointsText = "8.5 / 10 Points")
}

@Preview(widthDp = 254, fontScale = 1.5f)
@Composable
private fun GradeHeadlineBelowPreview() = GradeHeadlineBesidePreview()
