package de.felixlf.gradingscale2.testfixtures

import de.felixlf.gradingscale2.damaged.DamagedDataKind

internal data class ReportedDamage(val kind: DamagedDataKind, val id: String, val reason: String)
