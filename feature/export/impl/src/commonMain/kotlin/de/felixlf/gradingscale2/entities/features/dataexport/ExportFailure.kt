package de.felixlf.gradingscale2.entities.features.dataexport

/** What the teacher can do something about, and the rest. */
internal enum class ExportFailure {
    ReadFailed,
    NoSpace,
    NoPermission,
    Other,
}
