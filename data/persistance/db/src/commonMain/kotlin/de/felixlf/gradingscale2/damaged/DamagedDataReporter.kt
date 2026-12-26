package de.felixlf.gradingscale2.damaged

/**
 * Told about stored data that is left out because no model can be built from it.
 *
 * [reason] must never carry names or texts of the teacher: it ends up in logs.
 */
internal fun interface DamagedDataReporter {
    fun report(kind: DamagedDataKind, id: String, reason: String)
}
