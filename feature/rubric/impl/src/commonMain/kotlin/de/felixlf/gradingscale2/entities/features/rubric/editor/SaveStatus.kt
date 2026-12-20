package de.felixlf.gradingscale2.entities.features.rubric.editor

/** Saved = nothing dirty; Pending = debounce or write in flight; Failed = the dirty copy's last write failed. */
internal enum class SaveStatus {
    Saved,
    Pending,
    Failed,
}
