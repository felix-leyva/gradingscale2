package de.felixlf.gradingscale2.entities.features.export

/**
 * [content] is complete; whoever saves it writes these bytes and adds nothing.
 *
 * Not a data class: a generated `equals` would compare the array by identity and look as if it compared the content.
 */
class ExportFile(
    val name: String,
    val mimeType: String,
    val content: ByteArray,
) {
    /** Without the content: it holds pupil names, and any message or log which includes this file would quote them. */
    override fun toString(): String = "ExportFile(name=$name, mimeType=$mimeType, content=${content.size} bytes)"
}
