package de.felixlf.gradingscale2.feature.importer.api

/** What the preview of a shared item knows about it, for windows which another module draws. */
data class PreviewedShare(
    val part: ImportPart,
    val shareId: String,
    val sharerCode: String,
    val sharedBy: String?,
    val name: String,
)
