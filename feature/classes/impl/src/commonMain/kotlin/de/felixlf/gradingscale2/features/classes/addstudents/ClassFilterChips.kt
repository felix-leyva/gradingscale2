package de.felixlf.gradingscale2.features.classes.addstudents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_other_all_classes
import de.felixlf.gradingscale2.core.ui.resources.classes_other_show_from_cd
import de.felixlf.gradingscale2.entities.features.classes.addstudents.ClassFilterItem
import de.felixlf.gradingscale2.features.classes.components.nameOrMissing
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Phone class filter (board 55): wrapping FilterChips, "All classes" first; the selected chip amber without an outline
 * and with a check, so the choice never relies on colour alone. Names only, no counts and no archived marker (OQ-9 c).
 */
@Composable
internal fun ClassFilterChips(
    filters: ImmutableList<ClassFilterItem>,
    onFilter: (classId: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val groupLabel = stringResource(Res.string.classes_other_show_from_cd)
    FlowRow(
        modifier = modifier.semantics { contentDescription = groupLabel },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        filters.forEach { filter ->
            FilterChip(
                selected = filter.isSelected,
                onClick = { onFilter(filter.classId) },
                label = {
                    Text(
                        text = filterLabel(filter),
                        fontStyle = if (filter.isNameMissing) FontStyle.Italic else FontStyle.Normal,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                },
                leadingIcon = if (filter.isSelected) {
                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                } else {
                    null
                },
                shape = RoundedCornerShape(8.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.rubricColors.warningContainer,
                    selectedLabelColor = MaterialTheme.rubricColors.onWarningContainer,
                    selectedLeadingIconColor = MaterialTheme.rubricColors.onWarningContainer,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = filter.isSelected,
                    borderColor = MaterialTheme.colorScheme.outline,
                    selectedBorderColor = Color.Transparent,
                    selectedBorderWidth = 0.dp,
                ),
                modifier = Modifier.heightIn(min = 36.dp),
            )
        }
    }
}

/** "All classes", the class name, or "Name missing" for a blank one. */
@Composable
internal fun filterLabel(filter: ClassFilterItem): String =
    if (filter.isAllClasses) stringResource(Res.string.classes_other_all_classes) else nameOrMissing(filter.name)

@Composable
private fun ClassFilterChipsPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        ClassFilterChips(filters = AddStudentsPreviewData.board63.otherClasses.filters, onFilter = {}, modifier = Modifier.padding(16.dp))
    }
}

@Preview(widthDp = 360)
@Composable
private fun ClassFilterChipsLightPreview() = ClassFilterChipsPreview(darkTheme = false)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun ClassFilterChipsHugeDarkPreview() = ClassFilterChipsPreview(darkTheme = true)
