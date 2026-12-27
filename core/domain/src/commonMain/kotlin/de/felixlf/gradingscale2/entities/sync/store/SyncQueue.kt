package de.felixlf.gradingscale2.entities.sync.store

/**
 * [waiting]: rows that the server does not confirm yet, each once. [newestEntry] rises only when a change is recorded, never
 * when the engine moves its entries on, or sync would wake itself. 0 without entries.
 */
data class SyncQueue(val waiting: Int, val newestEntry: Long)
