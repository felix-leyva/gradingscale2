package de.felixlf.gradingscale2.features.classes.newclass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_new_copy_header
import de.felixlf.gradingscale2.entities.features.classes.common.CopySourceOption
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.features.classes.components.nameOrMissing
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/** Phone "COPY THE STUDENTS OF" (board 51): one 52 dp pill per class, the chosen one in amber; count on the right. */
@Composable
internal fun CopySourceList(
    sources: ImmutableList<CopySourceOption>,
    selectedClassId: String?,
    onSelect: (classId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().selectableGroup()) {
        Text(
            text = stringResource(Res.string.classes_new_copy_header),
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 8.dp).semantics { heading() },
        )
        sources.forEach { option -> CopySourceRow(option, option.classId == selectedClassId) { onSelect(option.classId) } }
    }
}

@Composable
private fun CopySourceRow(option: CopySourceOption, isSelected: Boolean, onSelect: () -> Unit) {
    val contentColor = if (isSelected) MaterialTheme.rubricColors.onWarningContainer else MaterialTheme.colorScheme.onSurface
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(50))
            .background(if (isSelected) MaterialTheme.rubricColors.warningContainer else Color.Transparent)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        // A FlowRow puts its lines at the top of the 52 dp minimum; centre them like a Row would.
        verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = nameOrMissing(option.name),
            style = MaterialTheme.typography.bodyLarge.copy(fontStyle = if (option.isNameMissing) FontStyle.Italic else FontStyle.Normal),
            color = if (option.isNameMissing) MaterialTheme.colorScheme.error else contentColor,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = copySourceCountText(option),
            style = MaterialTheme.typography.bodySmall,
            color = if (isSelected) contentColor else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CopySourceListPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        CopySourceList(sources = ClassesPreviewData.copySources, selectedClassId = "9b", onSelect = {}, modifier = Modifier.padding(16.dp))
    }
}

@Preview(widthDp = 360)
@Composable
private fun CopySourceListLightPreview() = CopySourceListPreview(darkTheme = false)

@Preview(widthDp = 360)
@Composable
private fun CopySourceListDarkPreview() = CopySourceListPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun CopySourceListHugeFontPreview() = CopySourceListPreview(darkTheme = false)
