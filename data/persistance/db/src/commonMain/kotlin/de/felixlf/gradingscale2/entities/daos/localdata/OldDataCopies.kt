package de.felixlf.gradingscale2.entities.daos.localdata

import arrow.core.Option

/**
 * What earlier versions of the app left outside the database, as a fallback for a wrong import. Only a removal of all data on
 * this device, for a deleted account or at a sign-out, may take it, after the commit. Right to call again; nothing writes there any more.
 */
internal fun interface OldDataCopies {
    /** None if something may be left. */
    suspend fun remove(): Option<Unit>
}
