package de.felixlf.gradingscale2.entities.sync.setup

/** [total] is null while nobody knows it, as during a download after a restart: show a bar without an end then. */
data class FirstSyncPart(val group: SyncGroup, val done: Int, val total: Int?)
