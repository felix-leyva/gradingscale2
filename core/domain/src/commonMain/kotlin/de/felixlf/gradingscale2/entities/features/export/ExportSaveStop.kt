package de.felixlf.gradingscale2.entities.features.export

/** Why no further file was saved; the screen has words for each. */
enum class ExportSaveStop {
    Cancelled,
    NoSpace,
    NoPermission,
    Failed,
}
