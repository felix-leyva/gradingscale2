package de.felixlf.gradingscale2.db.convergence

import kotlin.random.Random

/** All that is random or new in one run comes from here, or the seed would not repeat it. */
internal class Choices(val random: Random) {
    private var idCount = 0
    private var gradeCount = 0

    /** Give it a list sorted by id: the order of a query comes from `sort_key`, and that from the clock. */
    fun <T> pick(sorted: List<T>): T? = sorted.takeIf { it.isNotEmpty() }?.random(random)

    fun isChance(oneIn: Int): Boolean = random.nextInt(oneIn) == 0

    /** With a hyphen, which no id of the start data has. */
    fun newId(prefix: String): String = "$prefix-${++idCount}"

    /** Never the same twice, so that a grade tells which entry of the teacher it is. */
    fun newPercent(): Double = ++gradeCount / PERCENTS

    private companion object {
        const val PERCENTS = 10_000.0
    }
}
