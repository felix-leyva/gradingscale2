package de.felixlf.gradingscale2.db.convergence

import kotlin.test.Test

/** Like [RandomConvergenceTest], but nobody calls a round: the real workers decide when to sync, in virtual time. */
class WorkerConvergenceTest {
    @Test
    fun random_work_with_the_real_worker_ends_equal() {
        val suite = SeedSuite(RunStyle.WORKER)
        suite.runAll()
        suite.assertAtLeast(minimums)
    }

    /** See [RandomConvergenceTest]; which action does what is counted there. */
    private val minimums: Map<String, Int> = mapOf(
        Tally.BOTH_UNSENT to 16,
        Tally.LIVING_END to 12,
        Tally.COMBINED to 6,
        Tally.nameOf(Fault.OFFLINE) to 65,
        Tally.nameOf(Fault.LOST_ANSWER) to 6,
        Tally.nameOf(Fault.DROPPED_REQUEST) to 8,
        Tally.nameOf(Fault.HIDDEN) to 20,
        Tally.nameOf(Fault.APP_KILLED) to 14,
        Tally.nameOf(Fault.WRITE_KILL) to 3,
    )
}
