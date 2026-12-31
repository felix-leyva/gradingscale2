package de.felixlf.gradingscale2.db.convergence

import kotlin.test.Test

/** A device that is wrongly taken for an old copy (#117), again and again, loses nothing that the teacher did. */
class OldCopyConvergenceTest {
    @Test
    fun a_false_old_copy_in_random_work_loses_nothing() {
        val suite = SeedSuite(RunStyle.OLD_COPY)
        suite.runAll()
        suite.assertAtLeast(minimums)
    }

    /** About half of what the default seeds did when this was written, as in [RandomConvergenceTest]. */
    private val minimums = mapOf(
        Tally.RESET_UNSENT to 200,
        Tally.RUBRIC_BACK to 4,
        Tally.BOTH_UNSENT to 50,
        Tally.LIVING_END to 60,
        Tally.nameOf(Fault.LOST_ANSWER) to 18,
        Tally.nameOf(Fault.KILL_AFTER_ANSWER) to 18,
        Tally.nameOf(Fault.LATE_COPY) to 17,
        Tally.nameOf(Fault.ACTION_BETWEEN_PAGES) to 12,
    )
}
