package de.felixlf.gradingscale2.webmigration

/** Items to copy, [damagedItems] of which the models refuse: the copy drops their unknown JSON fields. */
internal data class LegacyCopied<T>(
    val items: LegacyFiltered<T>,
    val damagedItems: Int,
)
