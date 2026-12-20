package de.felixlf.gradingscale2.features.rubric.editor

/** What a back gesture or Esc does, by view-state priority (EditorBackResolver). */
internal enum class EditorBackAction {
    CloseOverlay,
    LeaveDescriptorMode,
    SendBack,
}
