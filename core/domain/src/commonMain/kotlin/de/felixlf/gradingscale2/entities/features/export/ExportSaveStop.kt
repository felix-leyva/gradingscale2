package de.felixlf.gradingscale2.entities.features.export

/** Why the file was not saved; the screen has words for each. */
enum class ExportSaveStop {
    Cancelled,
    NoSpace,
    NoPermission,
    Failed,
}
