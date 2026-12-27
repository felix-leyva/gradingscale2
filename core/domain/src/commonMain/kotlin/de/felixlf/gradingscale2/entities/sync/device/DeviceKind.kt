package de.felixlf.gradingscale2.entities.sync.device

/** [wireName] is on the server for good: never change one. */
enum class DeviceKind(val wireName: String) {
    Phone("phone"),
    Tablet("tablet"),
    Computer("computer"),
    Browser("browser"),
    ;

    companion object {
        /** Null for a kind that only a newer app knows. */
        fun of(wireName: String?): DeviceKind? = entries.firstOrNull { it.wireName == wireName }
    }
}
