package de.felixlf.gradingscale2.secrets

/** Where the file key lives. The id is written into the file so a later launch asks the same place. */
internal interface KeyProtector {
    val protection: KeyProtection

    /** Missing and Unavailable are different on purpose: only Missing allows starting a new session file. */
    fun load(): KeyLookup

    /** False if the key could not be stored and read back; the next protector is then tried. */
    fun save(key: ByteArray): Boolean
}
