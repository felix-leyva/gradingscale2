package de.felixlf.gradingscale2.network.sync

/** How one connection of the doorbell ended: [wasAlive] if it said anything, [lastEvent] if the server gave a reason. */
internal class ConnectionEnd(val wasAlive: Boolean, val lastEvent: StreamEvent?)
