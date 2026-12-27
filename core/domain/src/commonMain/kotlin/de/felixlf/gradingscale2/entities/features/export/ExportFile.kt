package de.felixlf.gradingscale2.entities.features.export

/** [content] is complete; whoever saves it writes it as UTF-8 and adds nothing. */
data class ExportFile(
    val name: String,
    val mimeType: String,
    val content: String,
) {
    /** Without the content: it holds pupil names, and any message or log which includes this file would quote them. */
    override fun toString(): String = "ExportFile(name=$name, mimeType=$mimeType, content=${content.length} characters)"
}
