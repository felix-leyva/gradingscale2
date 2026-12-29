package de.felixlf.gradingscale2.db.convergence

import kotlin.test.Test

/** After a restore of the account all devices end with the restored data and their unsent work (#117), whatever it was. */
class RestoreConvergenceTest {
    @Test
    fun a_restore_after_random_work_ends_equal_on_all_devices() {
        val suite = SeedSuite(RunStyle.RESTORE)
        suite.runAll()
        suite.assertAtLeast(minimums)
    }

    /** About half of what the default seeds did when this was written, as in [RandomConvergenceTest]. */
    private val minimums = mapOf(
        Tally.BOTH_UNSENT to 20,
        Tally.LIVING_END to 25,
        Tally.RESTORE_DELETED to 25,
        Tally.RESTORE_REVIVED to 25,
    )
}
