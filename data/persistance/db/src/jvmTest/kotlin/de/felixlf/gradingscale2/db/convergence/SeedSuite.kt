package de.felixlf.gradingscale2.db.convergence

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlin.test.assertEquals
import kotlin.test.fail
import kotlin.time.Duration.Companion.minutes

/** Runs the seeds of one style and reports all that fail, not only the first. */
internal class SeedSuite(private val style: RunStyle) {
    val tally = Tally()

    fun runAll(seeds: List<Int> = SeedSettings.seedsOf(style)) {
        val reports = seeds.map { report(it) }
        if (SeedSettings.isRepeat) reports.forEach(::println)
        println("${style.label}\n$tally")
        val failed = reports.filter { it.problems.isNotEmpty() }
        if (failed.isNotEmpty()) fail("${failed.size} of ${seeds.size} seeds failed\n" + failed.joinToString("\n\n"))
    }

    fun report(seed: Int, ledger: TeacherLedger = TeacherLedger()): SeedReport {
        tally.count(Tally.SEEDS)
        val problems = problemsOf {
            when (style) {
                RunStyle.ROUNDS -> rounds(seed, FakeConvergenceServer(), ledger)
                RunStyle.EMULATOR -> rounds(seed, EmulatorConvergenceServer, ledger)
                RunStyle.RESTORE -> restore(seed, FakeConvergenceServer(), ledger)
                RunStyle.RESTORE_EMULATOR -> restore(seed, EmulatorConvergenceServer, ledger)
                RunStyle.WORKER -> withWorker(seed, ledger)
            }
        }
        return SeedReport(style, seed, devicesOf(seed), ledger.steps, problems)
    }

    private fun rounds(seed: Int, server: ConvergenceServer, ledger: TeacherLedger): List<ConvergenceProblem> = limited {
        DeviceGroup.open(server, uid = "seed-$seed", size = devicesOf(seed)).use { RoundsRun(it, ledger, tally, seed).problems() }
    }

    private fun restore(seed: Int, server: ConvergenceServer, ledger: TeacherLedger): List<ConvergenceProblem> = limited {
        val uid = "restore-$seed"
        DeviceGroup.open(server, uid, size = devicesOf(seed)).use { RestoreSeedRun(it, uid, ledger, tally, seed).problems() }
    }

    private fun withWorker(seed: Int, ledger: TeacherLedger): List<ConvergenceProblem> {
        var problems = emptyList<ConvergenceProblem>()
        runTest { problems = WorkerRun.problems(this, seed, ledger, tally) }
        return problems
    }

    private fun devicesOf(seed: Int): Int = if (style == RunStyle.WORKER || seed % 2 == 0) 2 else 3

    /** Whether the seeds really did what they are for. Only the default ones: their numbers are known. */
    fun assertAtLeast(minimums: Map<String, Int>) {
        if (SeedSettings.isDefault) assertEquals(emptyList(), tally.below(minimums), "too little happened")
    }

    companion object {
        /** A timeout needs another thread than the run, which hardly ever suspends. */
        fun <T> limited(run: suspend () -> T): T = runBlocking(Dispatchers.Default) { withTimeout(1.minutes) { run() } }

        /** Whatever is thrown is a result too, or the seed would be missing in the report. No coroutine is left out here. */
        @Suppress("TooGenericExceptionCaught")
        fun problemsOf(run: () -> List<ConvergenceProblem>): List<ConvergenceProblem> = try {
            run()
        } catch (failure: Throwable) {
            listOf(ConvergenceProblem(Check.NO_EXCEPTION, failure.stackTraceToString().lineSequence().take(STACK_LINES).joinToString("\n")))
        }

        private const val STACK_LINES = 15
    }
}
