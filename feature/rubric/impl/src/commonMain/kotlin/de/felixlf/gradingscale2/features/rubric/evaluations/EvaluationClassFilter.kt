package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_filter_all
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_filter_archived
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_filter_cd
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationFilter
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationFilterOption
import de.felixlf.gradingscale2.features.rubric.students.EvaluationPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Filter chips over the evaluation list, in the look of the class filter in "Add students". One line that scrolls on the
 * phone, so many classes never push the list away; wrapped on the desktop, where a mouse cannot scroll sideways.
 * [contentPadding] is inside the scrolling line, so chips run to the edge of the screen.
 */
@Composable
internal fun EvaluationClassFilter(
    options: ImmutableList<EvaluationFilterOption>,
    layout: AdaptiveLayout,
    onChoose: (EvaluationFilter) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val label = stringResource(Res.string.rubric_evaluations_filter_cd)
    val groupModifier = modifier.fillMaxWidth().semantics { contentDescription = label }.selectableGroup()
    when (layout) {
        AdaptiveLayout.Phone -> LazyRow(
            modifier = groupModifier,
            // A restored choice may lie far to the right; the chip before it shows that there is more on the left.
            state = rememberLazyListState(initialFirstVisibleItemIndex = maxOf(0, options.indexOfFirst { it.isSelected } - 1)),
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(options, key = { it.key }, contentType = { "chip" }) { FilterOptionChip(it, onClick = { onChoose(it.filter) }) }
        }
        AdaptiveLayout.Desktop -> FlowRow(
            modifier = groupModifier.padding(contentPadding),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { FilterOptionChip(it, onClick = { onChoose(it.filter) }) }
        }
    }
}

/** The check says the choice without colour; the box says that "Archived" is no class. */
@Composable
private fun FilterOptionChip(option: EvaluationFilterOption, onClick: () -> Unit) {
    val isNameMissing = option.filter is EvaluationFilter.OfClass && option.className.isBlank()
    FilterChip(
        selected = option.isSelected,
        onClick = onClick,
        label = {
            Text(
                text = filterText(option),
                fontStyle = if (isNameMissing) FontStyle.Italic else FontStyle.Normal,
                modifier = Modifier.padding(vertical = 6.dp),
            )
        },
        leadingIcon = when {
            option.isSelected -> chipIcon(Icons.Rounded.Check)
            option.filter == EvaluationFilter.Archived -> chipIcon(Icons.Outlined.Archive)
            else -> null
        },
        shape = RoundedCornerShape(8.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.rubricColors.warningContainer,
            selectedLabelColor = MaterialTheme.rubricColors.onWarningContainer,
            selectedLeadingIconColor = MaterialTheme.rubricColors.onWarningContainer,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = option.isSelected,
            borderColor = MaterialTheme.colorScheme.outline,
            selectedBorderColor = Color.Transparent,
            selectedBorderWidth = 0.dp,
        ),
        modifier = Modifier.heightIn(min = 32.dp).semantics { role = Role.RadioButton },
    )
}

private fun chipIcon(icon: ImageVector): @Composable () -> Unit =
    { Icon(icon, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }

@Composable
private fun filterText(option: EvaluationFilterOption): String = when (option.filter) {
    EvaluationFilter.All -> stringResource(Res.string.rubric_evaluations_filter_all)
    EvaluationFilter.Archived -> stringResource(Res.string.rubric_evaluations_filter_archived)
    is EvaluationFilter.OfClass -> nameOrMissing(option.className)
}

@Composable
private fun EvaluationClassFilterPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.padding(16.dp)) {
            AdaptiveLayout.entries.forEach { layout ->
                EvaluationClassFilter(options = EvaluationPreviewData.manyFilterOptions, layout = layout, onChoose = {})
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun EvaluationClassFilterLightPreview() = EvaluationClassFilterPreview(darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun EvaluationClassFilterDarkPreview() = EvaluationClassFilterPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun EvaluationClassFilterHugeFontPreview() = EvaluationClassFilterPreview(darkTheme = false)
