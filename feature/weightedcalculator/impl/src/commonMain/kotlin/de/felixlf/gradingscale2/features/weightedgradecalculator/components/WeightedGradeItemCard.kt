package de.felixlf.gradingscale2.features.weightedgradecalculator.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.weighted_calculator_delete_grade_cd
import de.felixlf.gradingscale2.core.ui.resources.weighted_calculator_edit_grade_cd
import de.felixlf.gradingscale2.core.ui.resources.weighted_calculator_percent_and_points
import de.felixlf.gradingscale2.core.ui.resources.weighted_calculator_weight
import de.felixlf.gradingscale2.core.ui.resources.weighted_calculator_weight_share
import de.felixlf.gradingscale2.core.ui.resources.weighted_calculator_weight_with_share
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGradeWithName
import de.felixlf.gradingscale2.entities.util.stringWithDecimals
import de.felixlf.gradingscale2.theme.gradeColors
import de.felixlf.gradingscale2.utils.localizedDecimals
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun WeightedGradeItemCard(
    item: WeightedGradeWithName,
    totalWeight: Double,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gradeColor = MaterialTheme.gradeColors.forPercentage(item.percentage)
    val weightSharePercent = if (totalWeight > 0.0) {
        stringResource(
            Res.string.weighted_calculator_weight_share,
            (item.grade.weight / totalWeight * 100).stringWithDecimals().localizedDecimals(),
        )
    } else {
        ""
    }
    val weightText = item.grade.weight.stringWithDecimals().localizedDecimals()

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onEditClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp),
        ),
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
    ) {
        TextsBesideOrBelow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            // Colored grade badge
            start = {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = gradeColor.badgeColor,
                    modifier = Modifier
                        .height(48.dp)
                        .widthIn(min = 52.dp, max = 76.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                    ) {
                        Text(
                            text = item.name.ifEmpty { "-" },
                            style = when {
                                item.name.length <= 2 -> MaterialTheme.typography.titleLarge
                                item.name.length <= 5 -> MaterialTheme.typography.titleMedium
                                else -> MaterialTheme.typography.labelMedium
                            }.copy(fontWeight = FontWeight.Bold),
                            color = gradeColor.onBadgeColor,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            },
            // Percentage, points contribution and weight ratio
            texts = {
                Column {
                    Text(
                        text = stringResource(
                            Res.string.weighted_calculator_percent_and_points,
                            item.percentText.localizedDecimals(),
                            item.pointsText.localizedDecimals(),
                        ),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = if (weightSharePercent.isEmpty()) {
                            stringResource(Res.string.weighted_calculator_weight, weightText)
                        } else {
                            stringResource(Res.string.weighted_calculator_weight_with_share, weightText, weightSharePercent)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    LinearProgressIndicator(
                        progress = { item.percentage.toFloat().coerceIn(0f, 1f) },
                        // width(0.dp): as in WeightedSummaryStats, the bar's own width must not count as that of the texts.
                        modifier = Modifier
                            .fillMaxWidth()
                            .width(0.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(1.5.dp)),
                        color = gradeColor.badgeColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = StrokeCap.Round,
                    )
                }
            },
            // Action buttons
            end = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = stringResource(Res.string.weighted_calculator_edit_grade_cd),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = stringResource(Res.string.weighted_calculator_delete_grade_cd),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            },
        )
    }
}
