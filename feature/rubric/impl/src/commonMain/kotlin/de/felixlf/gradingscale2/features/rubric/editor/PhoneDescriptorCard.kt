package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_descriptors_header
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_descriptors_help_phone_grade
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_descriptors_help_phone_level
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorEditorModel
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorEditorModelBuilder
import de.felixlf.gradingscale2.features.rubric.components.descriptors.descriptorListItems
import de.felixlf.gradingscale2.features.rubric.components.levels.levelsCardSegment
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

private const val HEADER_KEY = "descriptor-card-header"
private const val HEADER_CONTENT_TYPE = "descriptor-card-header"

/**
 * Phone descriptor mode (screen 29) inside the screen's single LazyColumn: a "DESCRIPTORS" header slice in the tree
 * header style plus the hint, then #17's rows as card slices (levelsCardSegment). The last row draws no divider of its
 * own, so the slice's rounded bottom border is the only line under it.
 */
internal fun LazyListScope.phoneDescriptorCard(
    model: DescriptorEditorModel,
    isGradeMode: Boolean,
    openCriterionId: String?,
    cardColor: Color,
    borderColor: Color,
    onLeafClick: (criterionId: String) -> Unit,
) {
    val hasRows = model.groups.isNotEmpty()
    item(key = HEADER_KEY, contentType = HEADER_CONTENT_TYPE) {
        CardHeader(isGradeMode = isGradeMode, modifier = Modifier.levelsCardSegment(true, !hasRows, cardColor, borderColor))
    }
    descriptorListItems(
        model = model,
        openCriterionId = openCriterionId,
        onLeafClick = onLeafClick,
        rowModifier = { _, isLast -> Modifier.levelsCardSegment(isFirst = false, isLast = isLast, cardColor, borderColor) },
        dividerAfterLastRow = false,
    )
}

@Composable
private fun CardHeader(isGradeMode: Boolean, modifier: Modifier = Modifier) {
    val colorScheme = MaterialTheme.colorScheme
    val label = stringResource(Res.string.rubric_editor_descriptors_header)
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .background(colorScheme.surfaceContainer)
                .heightIn(min = 44.dp)
                .wrapContentHeight()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .semantics { heading() },
        )
        HorizontalDivider(thickness = 1.dp, color = colorScheme.outlineVariant)
        Text(
            text = stringResource(helpRes(isGradeMode)),
            style = MaterialTheme.typography.bodySmall,
            color = colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

private fun helpRes(isGradeMode: Boolean) =
    if (isGradeMode) Res.string.rubric_wizard_descriptors_help_phone_grade else Res.string.rubric_wizard_descriptors_help_phone_level

@Composable
private fun PhoneDescriptorCardPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    val state = EditRubricPreviewData.state()
    val model = remember(state) { DescriptorEditorModelBuilder.build(state.criteria, state.levels, state.descriptors) }
    val cardColor = MaterialTheme.rubricColors.raisedCard
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    Surface(color = MaterialTheme.colorScheme.background) {
        LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            phoneDescriptorCard(model, state.isGradeMode, openCriterionId = null, cardColor, borderColor, onLeafClick = {})
        }
    }
}

@Preview(widthDp = 390, heightDp = 900)
@Composable
private fun PhoneDescriptorCardLightPreview() = PhoneDescriptorCardPreview(darkTheme = false)

@Preview(widthDp = 390, heightDp = 900)
@Composable
private fun PhoneDescriptorCardDarkPreview() = PhoneDescriptorCardPreview(darkTheme = true)
