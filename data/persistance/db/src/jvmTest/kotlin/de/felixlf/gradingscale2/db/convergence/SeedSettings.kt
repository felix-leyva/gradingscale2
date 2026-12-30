package de.felixlf.gradingscale2.db.convergence

/** Which seeds to run, from `-Pconvergence.*` of the Gradle call. */
internal object SeedSettings {
    const val SEEDS = "convergence.seeds"
    private const val RUNS = "convergence.runs"
    private const val WORKER_RUNS = "convergence.workerRuns"

    private const val DEFAULT_RUNS = 150
    private const val DEFAULT_WORKER_RUNS = 20
    private const val DEFAULT_RESTORE_RUNS = 60
    private const val DEFAULT_OLD_COPY_RUNS = 150
    private const val EMULATOR_RUNS = 10

    private val seeds: List<Int>? = property(SEEDS)?.split(",")?.map { it.trim().toInt() }

    /** With seeds of its own a run proves something else, so the numbers that a whole run must reach do not count then. */
    val isDefault: Boolean = listOf(SEEDS, RUNS, WORKER_RUNS).all { property(it) == null }

    /** Someone looks at these seeds: show the steps also when all is well. */
    val isRepeat: Boolean = seeds != null

    fun seedsOf(style: RunStyle): List<Int> = seeds ?: when (style) {
        RunStyle.ROUNDS -> firstSeeds(property(RUNS)?.toInt() ?: DEFAULT_RUNS)
        RunStyle.WORKER -> firstSeeds(property(WORKER_RUNS)?.toInt() ?: DEFAULT_WORKER_RUNS)
        RunStyle.RESTORE -> firstSeeds(property(RUNS)?.toInt() ?: DEFAULT_RESTORE_RUNS)
        RunStyle.OLD_COPY -> firstSeeds(property(RUNS)?.toInt() ?: DEFAULT_OLD_COPY_RUNS)
        RunStyle.EMULATOR, RunStyle.RESTORE_EMULATOR, RunStyle.OLD_COPY_EMULATOR -> firstSeeds(EMULATOR_RUNS)
    }

    private fun firstSeeds(count: Int) = (0 until count).toList()

    private fun property(name: String): String? = System.getProperty(name)?.takeIf { it.isNotBlank() }
}
