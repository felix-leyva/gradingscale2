package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta

/** [batch] arrived. Nothing else proves it (§4.2). */
internal fun ServerMeta.names(batch: FrozenBatch): Boolean = ack?.batch == batch.id

/** The server takes only rising numbers, so a [batch] that is not named by now can never land. */
internal fun ServerMeta.hasPassed(batch: FrozenBatch): Boolean = ack.let { it != null && it.seq >= batch.seq }
