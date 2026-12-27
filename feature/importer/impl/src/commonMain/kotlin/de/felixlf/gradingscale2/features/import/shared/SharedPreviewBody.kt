package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.shared_by
import de.felixlf.gradingscale2.core.ui.resources.shared_descriptors
import de.felixlf.gradingscale2.core.ui.resources.shared_descriptors_written
import de.felixlf.gradingscale2.core.ui.resources.shared_grade_count
import de.felixlf.gradingscale2.core.ui.resources.shared_scale_card
import de.felixlf.gradingscale2.entities.features.shared.SharedCopyState
import de.felixlf.gradingscale2.entities.features.shared.SharedPreview
import de.felixlf.gradingscale2.uicomponents.country.Countries
import de.felixlf.gradingscale2.core.ui.resources.shared_scale_reused
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SharedPreviewBody(
    preview: SharedPreview,
    copy: SharedCopyState?,
    onOpenDescriptors: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        copy?.own?.let { SharedOwnBanner(it) }
        PreviewChips(preview)
        when (preview) {
            is SharedPreview.Scale -> SharedGradeTable(preview.grades)
            is SharedPreview.Rubric -> RubricParts(preview, copy, onOpenDescriptors)
        }
    }
}

@Composable
private fun PreviewChips(preview: SharedPreview) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SharedChip(listOfNotNull(Countries.byCode(preview.country)?.name ?: preview.country, preview.city).joinToString(" · "))
        preview.subject?.let { SharedChip(it) }
        preview.sharedBy?.let { SharedChip(stringResource(Res.string.shared_by, it)) }
    }
}

@Composable
private fun RubricParts(preview: SharedPreview.Rubric, copy: SharedCopyState?, onOpenDescriptors: () -> Unit) {
    SharedCriteriaTable(preview.criteria)
    SharedInfoCard(
        icon = Icons.AutoMirrored.Rounded.ListAlt,
        title = stringResource(Res.string.shared_scale_card, preview.scaleName),
        // Said only before the first import; afterwards the banner says what the teacher has.
        subtitle = if (copy?.reusesScale == true && copy.own == null) {
            stringResource(Res.string.shared_scale_reused)
        } else {
            pluralStringResource(Res.plurals.shared_grade_count, preview.grades.size, preview.grades.size)
        },
    )
    SharedInfoCard(
        icon = Icons.Rounded.Edit,
        title = stringResource(Res.string.shared_descriptors),
        subtitle = stringResource(
            Res.string.shared_descriptors_written,
            preview.writtenDescriptors,
            preview.possibleDescriptors,
        ),
        onClick = onOpenDescriptors.takeIf { preview.writtenDescriptors > 0 },
    )
}
