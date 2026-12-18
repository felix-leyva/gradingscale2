package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_collapse_all
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_expand_all
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_header
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun CriteriaTreeHeader(
    hasAnySubCriteria: Boolean,
    onExpandAll: () -> Unit = {},
    onCollapseAll: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val headerLabel = stringResource(Res.string.rubric_criteria_header)

    Column(modifier = modifier.fillMaxWidth().background(colorScheme.surfaceContainer)) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = headerLabel.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .semantics { contentDescription = headerLabel },
            )
            if (hasAnySubCriteria) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    HeaderTextAction(
                        label = stringResource(Res.string.rubric_criteria_expand_all),
                        onClick = onExpandAll,
                    )
                    HeaderTextAction(
                        label = stringResource(Res.string.rubric_criteria_collapse_all),
                        onClick = onCollapseAll,
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = colorScheme.outlineVariant)
    }
}

@Composable
private fun HeaderTextAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Preview
@Composable
private fun CriteriaTreeHeaderLightPreview() = AppTheme(darkTheme = false) {
    CriteriaTreeHeader(hasAnySubCriteria = true, onExpandAll = {}, onCollapseAll = {})
}

@Preview
@Composable
private fun CriteriaTreeHeaderDarkPreview() = AppTheme(darkTheme = true) {
    CriteriaTreeHeader(hasAnySubCriteria = true, onExpandAll = {}, onCollapseAll = {})
}
