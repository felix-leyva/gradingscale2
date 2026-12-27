package de.felixlf.gradingscale2.entities.features.export

/** [name] is the real one (the teacher may rename); [mimeType] tells which file it is. */
data class SavedExportFile(
    val name: String,
    val mimeType: String,
)
