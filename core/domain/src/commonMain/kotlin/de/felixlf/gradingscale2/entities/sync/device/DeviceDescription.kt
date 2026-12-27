package de.felixlf.gradingscale2.entities.sync.device

/**
 * What this device tells the account about itself. The name is made fit for the server here, so that nobody sees another
 * one than is sent, and a long one is not refused.
 */
class DeviceDescription(name: String?, val kind: DeviceKind) {
    val name: String? = name?.trim()?.let(::cut)?.ifEmpty { null }

    override fun toString(): String = "DeviceDescription(kind=$kind)"

    private companion object {
        /** In UTF-16 units, as the server rule counts. */
        const val NAME_LIMIT = 100

        /** The cut may fall inside a surrogate pair, or behind a space. */
        fun cut(name: String): String {
            val start = name.take(NAME_LIMIT)
            return if (start.lastOrNull()?.isHighSurrogate() == true) start.dropLast(1).trimEnd() else start.trimEnd()
        }
    }
}
