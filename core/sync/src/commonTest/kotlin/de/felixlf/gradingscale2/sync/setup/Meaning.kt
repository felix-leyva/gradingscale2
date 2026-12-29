package de.felixlf.gradingscale2.sync.setup

/**
 * One thing a side says: about [subject], with the level [key]. [level] is what the key means on that side, null if the
 * side has no such level (a grade removed from its scale); then only the key itself can be looked for.
 */
internal data class Meaning(val subject: String, val key: String, val level: String?) {
    fun isIn(others: Set<Meaning>): Boolean =
        others.any { it.subject == subject && if (level == null) it.key == key else it.level == level }
}
