package de.felixlf.gradingscale2.features.classes.newclass

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.classes.common.CopySourceOption
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.AppSheetDefaults
import kotlinx.collections.immutable.ImmutableList

private val NewClassDialogWidth = 560.dp

/**
 * New class window: phone sheet or 560 dp desktop dialog (canvas). Owns the view-only form state (name, mode, source,
 * menu), so the body stays stateless. [copyFromClassId] = the class that opened "Copy to a new class": copy mode with
 * it preselected; null = "New class": start empty, source defaults to the first active class.
 */
@Composable
internal fun NewClassOverlayHost(
    layout: AdaptiveLayout,
    sources: ImmutableList<CopySourceOption>,
    copyFromClassId: String?,
    isCreating: Boolean,
    onCreate: (name: String, copyFromClassId: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val nameState = rememberTextFieldState()
    var mode by rememberSaveable { mutableStateOf(if (copyFromClassId != null) NewClassMode.CopyStudents else NewClassMode.StartEmpty) }
    var chosenSourceId by rememberSaveable { mutableStateOf(copyFromClassId) }
    var isSourceMenuExpanded by remember { mutableStateOf(false) }
    val selectedSourceId = chosenSourceId ?: defaultSourceId(sources)
    AdaptiveModal(
        layout = layout,
        onDismissRequest = onDismiss,
        maxWidth = if (layout == AdaptiveLayout.Desktop) NewClassDialogWidth else AppSheetDefaults.DialogMaxWidth,
    ) {
        NewClassFormContent(
            nameState = nameState,
            mode = mode,
            sources = sources,
            selectedSourceId = selectedSourceId,
            layout = layout,
            onModeChange = { mode = it },
            onSourceChange = { chosenSourceId = it },
            onCreate = {
                val copyFrom = selectedSourceId.takeIf { mode == NewClassMode.CopyStudents }
                onCreate(nameState.text.toString(), copyFrom)
            },
            onClose = onDismiss,
            isSourceMenuExpanded = isSourceMenuExpanded,
            onSourceMenuExpandedChange = { isSourceMenuExpanded = it },
            isCreating = isCreating,
        )
    }
}

private fun defaultSourceId(sources: List<CopySourceOption>): String? =
    (sources.firstOrNull { !it.isArchived } ?: sources.firstOrNull())?.classId
