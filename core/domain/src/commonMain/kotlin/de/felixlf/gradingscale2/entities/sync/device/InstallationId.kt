package de.felixlf.gradingscale2.entities.sync.device

import arrow.core.Option

/**
 * Tells one installation from a copy of its data (#117). Kept where neither a system backup nor a copy of the database takes it.
 * It is not the device id, which changes with every take-over and could not be stored in two places at once.
 */
fun interface InstallationId {
    /**
     * Makes the id the first time, and answers only with what is stored. None: cannot be read now, which must never be taken
     * for "missing", or a locked device would count as a copy.
     */
    suspend fun read(): Option<String>
}
