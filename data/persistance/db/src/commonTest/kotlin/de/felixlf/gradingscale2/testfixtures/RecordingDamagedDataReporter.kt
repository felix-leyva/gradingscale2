package de.felixlf.gradingscale2.testfixtures

import de.felixlf.gradingscale2.damaged.DamagedDataKind
import de.felixlf.gradingscale2.damaged.DamagedDataReporter

internal class RecordingDamagedDataReporter : DamagedDataReporter {
    val reports = mutableListOf<ReportedDamage>()

    override fun report(kind: DamagedDataKind, id: String, reason: String) {
        reports += ReportedDamage(kind, id, reason)
    }
}
