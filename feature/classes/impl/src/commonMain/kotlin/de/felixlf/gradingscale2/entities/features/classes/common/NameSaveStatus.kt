package de.felixlf.gradingscale2.entities.features.classes.common

/** "✓ Saved" / "Saving…" / "Not saved" of an auto-saving name field. */
internal enum class NameSaveStatus {
    Saved,
    Pending,
    Failed,
}
