package de.felixlf.gradingscale2.sharedprefs

/** One text, stored where neither a system backup nor a copy of the database takes it. Both functions throw when they fail. */
internal interface InstallationIdPlace {
    /** Null only when it is certain that nothing is stored: any other failure throws, or a locked device would look like a new one. */
    suspend fun read(): String?

    suspend fun write(id: String)
}
