package de.felixlf.gradingscale2.entities.features.shared

/** A grade scale of the public catalogue; [country] is the name the catalogue files it under. */
internal data class OfficialScale(val country: String, val name: String) {
    /** Unique in a list and, unlike the object itself, savable on every platform. */
    val key: String = "$country\n$name"
}
