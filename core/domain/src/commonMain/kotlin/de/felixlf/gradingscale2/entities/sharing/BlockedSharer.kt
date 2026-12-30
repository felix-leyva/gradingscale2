package de.felixlf.gradingscale2.entities.sharing

/**
 * Someone whose shared items this device leaves out (#298). [sharedBy] and [fromItem] are what the list shows: the code
 * means nothing to a teacher.
 */
data class BlockedSharer(val code: SharerCode, val sharedBy: String?, val fromItem: String, val blockedAt: Long)
