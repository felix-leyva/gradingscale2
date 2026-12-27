package de.felixlf.gradingscale2.features.classes.newclass

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_class_name_label
import de.felixlf.gradingscale2.core.ui.resources.classes_new_copy
import de.felixlf.gradingscale2.core.ui.resources.classes_new_copy_sub
import de.felixlf.gradingscale2.core.ui.resources.classes_new_create
import de.felixlf.gradingscale2.core.ui.resources.classes_new_create_with
import de.felixlf.gradingscale2.core.ui.resources.classes_new_name_placeholder
import de.felixlf.gradingscale2.core.ui.resources.classes_new_start_empty
import de.felixlf.gradingscale2.core.ui.resources.classes_new_start_empty_sub
import de.felixlf.gradingscale2.core.ui.resources.classes_new_students
import de.felixlf.gradingscale2.entities.features.classes.common.CopySourceOption
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.RadioCard
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.LabeledTextFieldContent
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * New class body (boards 51/64), shared by the phone sheet and the desktop dialog: name, "Start empty" / "Copy the
 * students of a class" and the source (phone list / desktop dropdown). Stateless: the overlay host owns the field
 * state, mode, source and menu flag. The phone keeps the create button in a footer below the scrolling form.
 */
@Composable
internal fun NewClassFormContent(
    nameState: TextFieldState,
    mode: NewClassMode,
    sources: ImmutableList<CopySourceOption>,
    selectedSourceId: String?,
    layout: AdaptiveLayout,
    onModeChange: (NewClassMode) -> Unit,
    onSourceChange: (classId: String) -> Unit,
    onCreate: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    isSourceMenuExpanded: Boolean = false,
    onSourceMenuExpandedChange: (Boolean) -> Unit = {},
    isCreating: Boolean = false,
) {
    val selectedSource = sources.firstOrNull { it.classId == selectedSourceId }
    val isCopy = mode == NewClassMode.CopyStudents
    val createLabel = if (isCopy && selectedSource != null) {
        pluralStringResource(Res.plurals.classes_new_create_with, selectedSource.studentCount, selectedSource.studentCount)
    } else {
        stringResource(Res.string.classes_new_create)
    }
    val canCreate = !isCreating && (!isCopy || selectedSource != null)
    val fields: @Composable () -> Unit = {
        NameAndModeFields(nameState, mode, onModeChange)
        if (isCopy && layout == AdaptiveLayout.Phone) CopySourceList(sources, selectedSourceId, onSourceChange)
        if (isCopy && layout == AdaptiveLayout.Desktop) {
            CopySourceDropdown(sources, selectedSourceId, isSourceMenuExpanded, onSourceMenuExpandedChange, onSourceChange)
        }
    }
    if (layout == AdaptiveLayout.Phone) {
        NewClassPhoneForm(createLabel, canCreate, onCreate, onClose, modifier, fields)
    } else {
        NewClassDesktopForm(createLabel, canCreate, onCreate, onClose, modifier, fields)
    }
}

@Composable
private fun NameAndModeFields(nameState: TextFieldState, mode: NewClassMode, onModeChange: (NewClassMode) -> Unit) {
    LabeledTextFieldContent(
        state = nameState,
        label = stringResource(Res.string.classes_class_name_label),
        placeholder = stringResource(Res.string.classes_new_name_placeholder),
        containerColor = MaterialTheme.rubricColors.raisedCard,
    )
    Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(Res.string.classes_new_students),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            modifier = Modifier.semantics { heading() },
        )
        RadioCard(
            title = stringResource(Res.string.classes_new_start_empty),
            subtitle = stringResource(Res.string.classes_new_start_empty_sub),
            isSelected = mode == NewClassMode.StartEmpty,
            onSelect = { onModeChange(NewClassMode.StartEmpty) },
        )
        RadioCard(
            title = stringResource(Res.string.classes_new_copy),
            subtitle = stringResource(Res.string.classes_new_copy_sub),
            isSelected = mode == NewClassMode.CopyStudents,
            onSelect = { onModeChange(NewClassMode.CopyStudents) },
        )
    }
}

@Composable
private fun NewClassFormPreview(darkTheme: Boolean, layout: AdaptiveLayout, mode: NewClassMode) = AppTheme(darkTheme = darkTheme) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(color = if (layout == AdaptiveLayout.Desktop) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLow) {
        NewClassFormContent(
            nameState = rememberTextFieldState("10b"),
            mode = mode,
            sources = ClassesPreviewData.copySources,
            selectedSourceId = "9b",
            layout = layout,
            onModeChange = {},
            onSourceChange = {},
            onCreate = {},
            onClose = {},
        )
    }
}

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun NewClassFormPhoneCopyPreview() = NewClassFormPreview(
    darkTheme = false,
    layout = AdaptiveLayout.Phone,
    mode = NewClassMode.CopyStudents,
)

@Preview(widthDp = 360, heightDp = 760)
@Composable
private fun NewClassFormPhoneEmptyDarkPreview() = NewClassFormPreview(
    darkTheme = true,
    layout = AdaptiveLayout.Phone,
    mode = NewClassMode.StartEmpty,
)

@Preview(widthDp = 560)
@Composable
private fun NewClassFormDesktopCopyPreview() = NewClassFormPreview(
    darkTheme = false,
    layout = AdaptiveLayout.Desktop,
    mode = NewClassMode.CopyStudents,
)
