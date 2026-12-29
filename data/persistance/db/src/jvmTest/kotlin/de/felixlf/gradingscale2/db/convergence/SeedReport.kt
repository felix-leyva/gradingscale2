package de.felixlf.gradingscale2.db.convergence

/** What one seed ended with, and all that is needed to repeat it. */
internal class SeedReport(
    private val style: RunStyle,
    private val seed: Int,
    private val devices: Int,
    private val steps: List<String>,
    val problems: List<ConvergenceProblem>,
) {
    override fun toString(): String = listOf(
        "=== style ${style.label}, seed=$seed devices=$devices",
        problems.joinToString("\n").ifEmpty { "no problem" },
        "steps:",
        steps.joinToString("\n") { "  $it" },
        "repeat: ${style.repeatCommand(seed)}",
    ).joinToString("\n")
}
