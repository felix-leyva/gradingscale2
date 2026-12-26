package de.felixlf.gradingscale2.webmigration

import de.felixlf.gradingscale2.damaged.DamagedDataKind

/** One stored item that is not copied. [reason] is a fixed text: it ends up in logs. */
internal data class LegacySkip(
    val kind: DamagedDataKind,
    val id: String,
    val reason: String,
)
