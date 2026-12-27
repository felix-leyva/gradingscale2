package de.felixlf.gradingscale2.entities.features.export

/** [content] is complete; whoever saves it writes it as UTF-8 and adds nothing. */
data class ExportFile(
    val name: String,
    val mimeType: String,
    val content: String,
)
