package de.felixlf.gradingscale2.entities.sharing

/** A shared item which this device leaves out of search (#298). [name] is what the list of hidden items shows. */
data class HiddenShare(val id: ShareId, val type: SharedType, val name: String, val hiddenAt: Long)
