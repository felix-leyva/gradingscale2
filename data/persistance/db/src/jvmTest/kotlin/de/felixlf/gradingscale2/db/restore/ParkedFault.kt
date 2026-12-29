package de.felixlf.gradingscale2.db.restore

import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.PullTestDevice
import de.felixlf.gradingscale2.db.SyncRowSamples
import de.felixlf.gradingscale2.entities.sync.store.ParkReason

/** Why a device cannot take over the restored evaluation `e1`, whose roster rows and grades come as usual. */
internal enum class ParkedFault(val reason: ParkReason, private val isRefusedHere: Boolean = false) {
    REFUSED(ParkReason.REFUSED, isRefusedHere = true),
    UNDECODABLE(ParkReason.UNDECODABLE),
    REFUSED_OF_NEWER_APP(ParkReason.NEWER_SCHEMA, isRefusedHere = true),
    MISSING_PARENT(ParkReason.MISSING_PARENT),
    ;

    /** The row as the restore left it, in a page of its own. */
    fun writeTo(device: PullTestDevice) = with(device) {
        val revision = nextRev(exam.key)
        when (this@ParkedFault) {
            REFUSED -> account.put(restored, revision)
            REFUSED_OF_NEWER_APP -> account.put(restored, revision, schema = 2)
            MISSING_PARENT -> account.put(restored.copy(rubricId = "nowhere"), revision)
            UNDECODABLE -> makeUnreadable(exam.key)
        }
    }

    /** SQLite refuses to note that this row was taken over, whatever the pull made of it. */
    suspend fun during(device: PullTestDevice, block: suspend () -> Unit) {
        val driver = device.world.driver
        if (isRefusedHere) WRITES.forEach { driver.sql(refusing(it)) }
        block()
        if (isRefusedHere) WRITES.forEach { driver.sql("DROP TRIGGER refuse_$it") }
    }

    private fun refusing(write: String) = "CREATE TRIGGER refuse_$write BEFORE $write ON sync_row " +
        "WHEN NEW.collection = 'evaluations' AND NEW.k1 = 'e1' AND NEW.rev > 0 BEGIN SELECT RAISE(ABORT, 'disk full'); END"

    companion object {
        private val WRITES = listOf("INSERT", "UPDATE")
        val exam = SyncRowSamples.evaluation
        val restored = exam.copy(name = "Restored")
    }
}
