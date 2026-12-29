package de.felixlf.gradingscale2.entities.features.export.xlsx

/** One file of the package. [name] is ASCII, with "/" between folders. */
internal class ZipPart(
    val name: String,
    val content: ByteArray,
) {
    companion object {
        private const val DECLARATION = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"

        fun xml(name: String, root: String): ZipPart = ZipPart(name, (DECLARATION + root).encodeToByteArray())
    }
}
