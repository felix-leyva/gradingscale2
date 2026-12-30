package de.felixlf.gradingscale2.sharedprefs

/** One text, stored where neither a system backup nor a copy of the database takes it. All functions throw when they fail. */
internal interface InstallationIdPlace {
    /** Null only when it is certain that nothing is stored: any other failure throws, or a locked device would look like a new one. */
    suspend fun read(): String?

    /** Leaves what is there already: two processes that found nothing at the same moment have to end with one id. */
    suspend fun create(id: String)

    /** Only for text that is no id. */
    suspend fun replace(id: String)
}
