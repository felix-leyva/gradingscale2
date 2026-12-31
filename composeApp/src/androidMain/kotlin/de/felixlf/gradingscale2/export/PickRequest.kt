package de.felixlf.gradingscale2.export

/** One "Save as" dialog. */
internal class PickRequest(
    val name: String,
    val mimeType: String,
    /** False once the export window was closed: no dialog may open then. */
    val isWaiting: () -> Boolean,
)
