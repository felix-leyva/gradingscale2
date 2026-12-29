package de.felixlf.gradingscale2.entities.sharing

/** The server takes a claim once, so a publish says with [isNew] whether its [code] still has to be claimed. */
data class Sharer(val code: SharerCode, val isNew: Boolean)
