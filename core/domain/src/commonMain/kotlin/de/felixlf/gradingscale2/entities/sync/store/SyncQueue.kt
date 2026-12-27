package de.felixlf.gradingscale2.entities.sync.store

/**
 * [waiting]: rows that the server does not confirm yet, each once. [newestEntry] rises only when a row is marked as changed.
 * That is a change of the teacher or, now and then, `LocalChanges.mark` of the engine; never the way of an entry through a
 * batch, or sync would wake itself for ever. 0 without entries.
 */
data class SyncQueue(val waiting: Int, val newestEntry: Long)
