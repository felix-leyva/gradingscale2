package de.felixlf.gradingscale2.features.calculator.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.gradeColors

/** The grade in the colour of its percentage. Its height is fixed, so the card does not jump between grades. */
@Composable
internal fun GradeBadge(gradeName: String, percentage: Double, modifier: Modifier = Modifier) {
    val gradeColor = MaterialTheme.gradeColors.forPercentage(percentage)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = gradeColor.badgeColor,
        modifier = modifier.height(76.dp).widthIn(min = 88.dp, max = 136.dp),
    ) {
        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Text(
                text = gradeName.ifEmpty { "-" },
                style = when {
                    gradeName.length <= 2 -> MaterialTheme.typography.displaySmall
                    gradeName.length <= 5 -> MaterialTheme.typography.headlineMedium
                    else -> MaterialTheme.typography.titleLarge
                }.copy(fontWeight = FontWeight.Bold),
                color = gradeColor.onBadgeColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Preview
@Composable
private fun GradeBadgePreview() = AppTheme {
    GradeBadge(gradeName = "B", percentage = 0.85)
}
