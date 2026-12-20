package de.felixlf.gradingscale2.features.rubric.editor

import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout

/** Back priority of the editor's view state. Pure, so the priority is unit-tested instead of hidden in a composable. */
internal object EditorBackResolver {
    /**
     * An open overlay first (the phone descriptor sheet counts as one), then phone descriptor mode, then Back to the
     * UIModel. Descriptor mode does not exist on desktop, so a stale flag after a resize never swallows Back there.
     */
    fun resolve(hasOverlay: Boolean, isDescriptorMode: Boolean, layout: CriteriaTreeLayout): EditorBackAction = when {
        hasOverlay -> EditorBackAction.CloseOverlay
        isDescriptorMode && layout == CriteriaTreeLayout.Phone -> EditorBackAction.LeaveDescriptorMode
        else -> EditorBackAction.SendBack
    }
}
