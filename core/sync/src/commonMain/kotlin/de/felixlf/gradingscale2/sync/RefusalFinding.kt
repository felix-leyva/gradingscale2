package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta

/** What [RefusalCheck] found out about a refused batch that is still in the outbox. */
internal sealed interface RefusalFinding {
    /** An earlier copy of it landed. */
    data class Arrived(val server: ServerMeta) : RefusalFinding

    /** Only the token was refused, and it is a new one now. */
    data class TokenWasOld(val server: ServerMeta) : RefusalFinding

    /** It has to be given up, for [reason] or, if null, for something in the batch itself. */
    data class NotWanted(val server: ServerMeta, val reason: PushResult?) : RefusalFinding
}
