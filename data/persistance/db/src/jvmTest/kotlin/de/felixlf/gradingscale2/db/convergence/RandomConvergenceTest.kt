package de.felixlf.gradingscale2.db.convergence

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Random work on two and three devices over bad lines always ends with the same data everywhere (#118). See `AGENTS.md` of
 * this module for more seeds and for repeating one.
 */
class RandomConvergenceTest {
    @Test
    fun random_work_ends_equal_on_all_devices() {
        val suite = SeedSuite(RunStyle.ROUNDS)
        suite.runAll()
        suite.assertAtLeast(minimums)
    }

    /** Or the seed of a failure would be worth nothing. */
    @Test
    fun one_seed_makes_the_same_steps_twice() {
        val (first, second) = List(2) { TeacherLedger().also { SeedSuite(RunStyle.ROUNDS).report(seed = 7, it) }.steps }
        assertTrue(first.size > 8)
        assertEquals(first, second)
    }

    /**
     * About half of what the default seeds did when this was written. A new action or another weight changes what every seed does:
     * measure again (the test prints the numbers) and never lower one without knowing why it fell.
     */
    private val minimums: Map<String, Int> = mapOf(
        Tally.BOTH_UNSENT to 120,
        Tally.LIVING_END to 90,
        Tally.SET_ASIDE to 16,
        Tally.CLASS_BACK to 9,
        Tally.RUBRIC_BACK to 4,
        Tally.COMBINED to 45,
        Tally.KEPT_LEVELS to 8,
    ) + minimumPerFault.mapKeys { (fault, _) -> Tally.nameOf(fault) } + RandomTeacher.actions.associate { action ->
        Tally.nameOf(action) to (minimumPerAction[action.name] ?: 20)
    }

    private companion object {
        val minimumPerFault = mapOf(
            Fault.OFFLINE to 17,
            Fault.LOST_ANSWER to 14,
            Fault.DROPPED_REQUEST to 20,
            Fault.LATE_COPY to 22,
            Fault.SMALL_PAGE to 11,
            Fault.ACTION_BETWEEN_PAGES to 12,
            Fault.KILL_BEFORE_REQUEST to 18,
            Fault.KILL_AFTER_ANSWER to 13,
            Fault.WRITE_KILL to 12,
            Fault.REFUSED_PUSH to 8,
        )
        val minimumPerAction = mapOf("delete a rubric" to 30, "remove a criterion" to 14, "enter a grade" to 170)
    }
}
