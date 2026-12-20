package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_undo
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricCommand
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIEvent
import de.felixlf.gradingscale2.utils.ObserveAsEvents
import kotlinx.coroutines.flow.Flow
import org.jetbrains.compose.resources.stringResource

/**
 * Route-level effects in one place so the screen stays thin: UIModel events (scale snackbar, navigation through the
 * entry callbacks) and the always-on back handler, routed through EditorBackResolver. The handler is composed inside
 * the NavDisplay entry, i.e. after NavDisplay's own: the most recently added enabled handler wins, so back never pops
 * the editor before its last write is flushed.
 */
@Composable
internal fun EditRubricEffects(
    events: Flow<EditRubricUIEvent>,
    scaleSnackbar: ScaleUndoSnackbar,
    onCommand: (EditRubricCommand) -> Unit,
    onBackAction: (EditorBackAction) -> Unit,
    resolveBack: () -> EditorBackAction,
    onBack: () -> Unit,
    onOpenRubric: (rubricId: String) -> Unit,
    onUseForEvaluation: ((rubricId: String) -> Unit)?,
) {
    val currentOnBack by rememberUpdatedState(onBack)
    val currentOnOpenRubric by rememberUpdatedState(onOpenRubric)
    val currentOnUseForEvaluation by rememberUpdatedState(onUseForEvaluation)
    val currentResolveBack by rememberUpdatedState(resolveBack)
    val currentOnBackAction by rememberUpdatedState(onBackAction)
    val currentOnCommand by rememberUpdatedState(onCommand)
    val undoLabel = stringResource(Res.string.rubric_criteria_undo)

    ObserveAsEvents(events) { event ->
        when (event) {
            is EditRubricUIEvent.ScaleChanged -> scaleSnackbar.show(
                resolveMessage = { scaleChangedMessage(event.gradeScaleName, event.outcome) },
                undoLabel = undoLabel.takeIf { event.previousGradeScaleId != null },
                onUndo = { event.previousGradeScaleId?.let { currentOnCommand(EditRubricCommand.UndoScaleChange(it)) } },
            )
            is EditRubricUIEvent.OpenRubric -> currentOnOpenRubric(event.rubricId)
            is EditRubricUIEvent.OpenEvaluation -> currentOnUseForEvaluation?.invoke(event.rubricId)
            EditRubricUIEvent.Closed -> currentOnBack()
        }
    }

    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = true,
        onBackCancelled = {},
        onBackCompleted = { currentOnBackAction(currentResolveBack()) },
    )
}

/**
 * Desktop Esc on the editor root (#18 precedent, CreateRubricScreen): consumed on KeyDown only, so the desktop's own
 * Esc → back mapping (also KeyDown) never fires a second Back. Dialogs, sheets and the exposed dropdown are separate
 * windows / popups and handle Esc first. [onFocusWithinChange] lets the screen request root focus only when nothing
 * inside has focus, so Esc works without a click and never steals focus from a field.
 */
internal fun Modifier.editorEscapeKey(
    focusRequester: FocusRequester,
    onFocusWithinChange: (Boolean) -> Unit,
    onEscape: () -> Unit,
): Modifier = onPreviewKeyEvent { event ->
    val isEscapeDown = event.key == Key.Escape && event.type == KeyEventType.KeyDown
    if (isEscapeDown) onEscape()
    isEscapeDown
}
    .onFocusChanged { onFocusWithinChange(it.hasFocus) }
    .focusRequester(focusRequester)
    .focusable()

/** Requests root focus once content is shown, unless a field inside already has it. */
@Composable
internal fun EditorRootFocus(focusRequester: FocusRequester, key: Any, hasFocusWithin: () -> Boolean) {
    LaunchedEffect(key) { if (!hasFocusWithin()) focusRequester.requestFocus() }
}
