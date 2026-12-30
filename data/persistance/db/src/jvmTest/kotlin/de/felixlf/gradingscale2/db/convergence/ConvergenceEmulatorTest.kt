package de.felixlf.gradingscale2.db.convergence

import kotlin.test.Test

/**
 * The hard cases and a few random seeds with the real transport against the real rules, by hand: see `AGENTS.md`. The time of the
 * emulator is real, so these short runs stay in the overlap of a pull and do not test its cursor; [RandomConvergenceTest] does.
 */
class ConvergenceEmulatorTest {
    @Test
    fun hard_cases_end_equal_under_the_real_rules() =
        HardCases.all.forEach { HardCaseRun(it) { EmulatorConvergenceServer }.assertConverges() }

    @Test
    fun random_work_ends_equal_under_the_real_rules() = SeedSuite(RunStyle.EMULATOR).runAll()

    @Test
    fun a_restore_ends_equal_under_the_real_rules() = SeedSuite(RunStyle.RESTORE_EMULATOR).runAll()

    @Test
    fun false_old_copies_end_equal_under_the_real_rules() = SeedSuite(RunStyle.OLD_COPY_EMULATOR).runAll()
}
