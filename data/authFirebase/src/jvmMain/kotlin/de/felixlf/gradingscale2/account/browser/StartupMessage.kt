package de.felixlf.gradingscale2.account.browser

/** The "new launch" message of the freedesktop startup notification specification, cut as X11 client messages carry it. */
internal class StartupMessage(id: String, screen: Int) {
    val chunks: List<ByteArray> = chunksOf("new: ID=\"$id\" NAME=\"Sign in\" SCREEN=$screen")

    private fun chunksOf(message: String): List<ByteArray> {
        // The zero byte ends the message, so it needs a chunk of its own when the text fills the last one.
        val bytes = message.encodeToByteArray() + 0.toByte()
        return bytes.asList().chunked(CHUNK_BYTES) { it.toByteArray().copyOf(CHUNK_BYTES) }
    }

    private companion object {
        const val CHUNK_BYTES = 20
    }
}
