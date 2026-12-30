package de.felixlf.gradingscale2.uicomponents.coachmark

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.toSize

/**
 * [content], and over it the help mark while there is one. Meanwhile [content] is only a picture: no tap, no keyboard focus
 * and no screen reader gets to it. It keeps its place in the tree, so it loses no state when a mark comes or goes.
 *
 * @param onNext gets the step of the mark that was pressed. It can be the one before [step], which stays until [mark] is in view.
 */
@Composable
fun CoachMarkLayer(
    mark: CoachMark?,
    step: Int,
    stepCount: Int,
    anchors: CoachMarkAnchors,
    onNext: (step: Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var layerInRoot by remember { mutableStateOf(Rect.Zero) }
    Box(modifier.fillMaxSize().onGloballyPositioned { layerInRoot = Rect(it.positionInRoot(), it.size.toSize()) }) {
        Box(Modifier.fillMaxSize().coveredWhile(mark != null), propagateMinConstraints = true) { content() }
        if (mark != null) {
            ActiveCoachMark(
                next = ShownCoachMark(mark, step, stepCount),
                anchors = anchors,
                layerInRoot = { layerInRoot },
                onNext = onNext,
                onClose = onClose,
            )
        }
    }
}

/** The focus rule is always there: adding it later would rebuild the focus of the whole app below it. */
private fun Modifier.coveredWhile(isCovered: Boolean): Modifier = this
    .focusProperties { onEnter = { if (isCovered) cancelFocusChange() } }
    .focusGroup()
    .then(if (isCovered) Modifier.clearAndSetSemantics {} else Modifier)
