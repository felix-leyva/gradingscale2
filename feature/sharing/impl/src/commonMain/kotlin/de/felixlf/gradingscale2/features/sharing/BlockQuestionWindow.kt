package de.felixlf.gradingscale2.features.sharing

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveModal
import de.felixlf.gradingscale2.uicomponents.adaptive.currentAdaptiveLayout

@Composable
internal fun BlockQuestionWindow(type: SharedType, onBlock: () -> Unit, onDismiss: () -> Unit) {
    val layout = currentAdaptiveLayout()
    AdaptiveModal(layout = layout, onDismissRequest = onDismiss) {
        BlockQuestionContent(type = type, layout = layout, onBlock = onBlock, onDismiss = onDismiss)
    }
}
