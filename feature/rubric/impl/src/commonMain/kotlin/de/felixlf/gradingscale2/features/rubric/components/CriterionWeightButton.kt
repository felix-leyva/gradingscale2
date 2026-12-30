package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_weight_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_weight_percent
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.utils.fractionToPercentText
import de.felixlf.gradingscale2.utils.localizedDecimals
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun CriterionWeightButton(
    criterionName: String,
    weight: Double,
    baseMinWidth: Dp,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val rubricColors = MaterialTheme.rubricColors
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val scaledMinWidth = baseMinWidth * fontScale
    val weightPercentText = weight.fractionToPercentText().localizedDecimals()
    val weightDescription = stringResource(Res.string.rubric_criteria_weight_cd, criterionName, weightPercentText)

    Surface(
        onClick = onClick,
        modifier = modifier
            .widthIn(min = scaledMinWidth)
            .heightIn(min = 44.dp)
            .semantics { contentDescription = weightDescription },
        shape = RoundedCornerShape(4.dp),
        color = rubricColors.raisedCard,
        border = BorderStroke(1.dp, colorScheme.outline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.rubric_criteria_weight_percent, weightPercentText),
                style = MaterialTheme.typography.bodyLarge,
                color = colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier.clearAndSetSemantics {},
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Outlined.PieChart,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = colorScheme.primary,
            )
        }
    }
}

@Preview
@Composable
private fun CriterionWeightButtonLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        CriterionWeightButton(
            criterionName = "Vocabulary",
            weight = 0.3,
            baseMinWidth = 96.dp,
            onClick = {},
            modifier = Modifier.padding(8.dp),
        )
    }
}

@Preview
@Composable
private fun CriterionWeightButtonDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        CriterionWeightButton(
            criterionName = "Grammar",
            weight = 1.0 / 3.0,
            baseMinWidth = 104.dp,
            onClick = {},
            modifier = Modifier.padding(8.dp),
        )
    }
}
