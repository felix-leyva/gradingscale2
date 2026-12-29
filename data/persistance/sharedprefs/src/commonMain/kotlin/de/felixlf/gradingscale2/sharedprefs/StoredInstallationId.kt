package de.felixlf.gradingscale2.sharedprefs

import arrow.core.Option
import arrow.core.catch
import de.felixlf.gradingscale2.entities.sync.device.InstallationId
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.uuid.Uuid

/** Touches [place] only when it is asked, so an app without accounts never makes an id. */
internal class StoredInstallationId(
    private val place: InstallationIdPlace,
    private val newId: () -> String = { Uuid.random().toString() },
) : InstallationId {
    private val mutex = Mutex()

    /** One at a time: two first reads would make two ids. */
    override suspend fun read(): Option<String> = mutex.withLock {
        Option.catch { stored() ?: make() }
    }

    /** Text that is no id counts as missing: it would never become readable again, and a new id costs no more than one download. */
    private suspend fun stored(): String? = place.read()?.trim()?.takeIf { Uuid.parseOrNull(it) != null }

    /** Read back: an id that was not really stored would make the data look like a copy at the next start. */
    private suspend fun make(): String {
        place.write(newId())
        return checkNotNull(stored()) { "The installation id was not stored" }
    }
}
