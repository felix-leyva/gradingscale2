package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_add_main_desktop
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_add_main_phone
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_share_pie_cd
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_total_percent
import de.felixlf.gradingscale2.entities.rubric.WeightMath
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.utils.fractionToPercentText
import de.felixlf.gradingscale2.utils.localizedDecimals
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun CriteriaTreeFooter(
    layout: CriteriaTreeLayout,
    totalWeight: Double,
    hasCriteria: Boolean,
    onAddMainClick: () -> Unit = {},
    onPieClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val addMainLabel = stringResource(
        if (layout == CriteriaTreeLayout.Phone) {
            Res.string.rubric_criteria_add_main_phone
        } else {
            Res.string.rubric_criteria_add_main_desktop
        },
    )

    Column(modifier = modifier.fillMaxWidth().background(colorScheme.surfaceContainer)) {
        if (hasCriteria) {
            HorizontalDivider(thickness = 1.dp, color = colorScheme.outlineVariant)
        }
        CriteriaFooterLayout(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            minHeight = 48.dp,
            leading = { FooterAddMainButton(label = addMainLabel, onClick = onAddMainClick) },
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (hasCriteria) {
                        FooterTotalIndicator(totalWeight = totalWeight)
                    }
                    if (onPieClick != null) {
                        FooterPieButton(enabled = hasCriteria, onClick = onPieClick)
                    }
                }
            },
        )
    }
}

@Composable
private fun FooterAddMainButton(
    label: String,
    onClick: () -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = primary,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = primary,
        )
    }
}

@Composable
private fun FooterTotalIndicator(totalWeight: Double) {
    val colorScheme = MaterialTheme.colorScheme
    val isComplete = WeightMath.sumsToTotal(listOf(totalWeight))
    val totalColor = if (isComplete) colorScheme.primary else colorScheme.error
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isComplete) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = totalColor,
            )
        }
        Text(
            text = stringResource(Res.string.rubric_criteria_total_percent, totalWeight.fractionToPercentText().localizedDecimals()),
            style = MaterialTheme.typography.labelLarge,
            color = totalColor,
        )
    }
}

@Composable
private fun FooterPieButton(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val rubricColors = MaterialTheme.rubricColors
    val pieDescription = stringResource(Res.string.rubric_criteria_share_pie_cd)
    Box(
        modifier = Modifier
            .size(44.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = pieDescription },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = CircleShape,
            color = rubricColors.warningContainer,
            contentColor = rubricColors.onWarningContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.PieChart,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Preview
@Composable
private fun CriteriaTreeFooterPhoneLightPreview() = AppTheme(darkTheme = false) {
    CriteriaTreeFooter(
        layout = CriteriaTreeLayout.Phone,
        totalWeight = 1.0,
        hasCriteria = true,
        onAddMainClick = {},
        onPieClick = {},
    )
}

@Preview
@Composable
private fun CriteriaTreeFooterDesktopDarkPreview() = AppTheme(darkTheme = true) {
    CriteriaTreeFooter(
        layout = CriteriaTreeLayout.Desktop,
        totalWeight = 1.0,
        hasCriteria = true,
        onAddMainClick = {},
        onPieClick = null,
    )
}
