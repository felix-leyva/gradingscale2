package de.felixlf.gradingscale2.webmigration

import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.daos.localdata.OldDataCopies

/** The documents that the web app kept in localStorage before it used SQLite, under [keys]. A missing one counts as removed. */
internal class LegacyWebCopies(
    private val keys: List<String>,
    private val removeItem: (String) -> Unit,
) : OldDataCopies {
    /** One key that fails does not keep the others. */
    override suspend fun remove(): Option<Unit> {
        val removals = keys.map { key -> Option.catch { removeItem(key) } }
        return Some(Unit).filter { removals.all { it.isSome() } }
    }
}
