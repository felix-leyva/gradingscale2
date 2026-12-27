package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.shared_descriptor_empty
import de.felixlf.gradingscale2.entities.features.shared.SharedDescriptorGroup
import de.felixlf.gradingscale2.entities.features.shared.SharedDescriptorText
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/** Every text of the rubric, by criterion and level, to read before importing. */
@Composable
internal fun SharedDescriptorList(groups: ImmutableList<SharedDescriptorGroup>, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(groups, key = { it.criterionId }) { group -> DescriptorGroup(group) }
    }
}

@Composable
private fun DescriptorGroup(group: SharedDescriptorGroup) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = group.criterionName,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        group.texts.forEach { DescriptorText(it) }
    }
}

@Composable
private fun DescriptorText(descriptor: SharedDescriptorText) {
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Text(descriptor.level, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = descriptor.text ?: stringResource(Res.string.shared_descriptor_empty),
            style = MaterialTheme.typography.bodyMedium,
            fontStyle = if (descriptor.text == null) FontStyle.Italic else null,
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun SharedDescriptorListPreview() = AppTheme(darkTheme = false) {
    Surface { SharedDescriptorList(SharedPreviewData.rubric.descriptors) }
}
