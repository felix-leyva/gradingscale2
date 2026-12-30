package de.felixlf.gradingscale2.entities.sync.store

/**
 * A complete download that has not ended (#117). Until it has, nothing may be sent. [epoch]: the newest one this device knows,
 * null if it never had one. Without it an emptied account would look like a new one.
 */
data class Resync(val reason: ResyncReason, val epoch: Long?)
