package de.felixlf.gradingscale2.damaged

import io.github.aakira.napier.Napier

internal class LoggingDamagedDataReporter : DamagedDataReporter {
    override fun report(kind: DamagedDataKind, id: String, reason: String) {
        Napier.w { "Damaged ${kind.name} $id left out: $reason" }
    }
}
