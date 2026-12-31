package de.felixlf.gradingscale2.db.convergence

/** How often what a test is about really happened, over all seeds: a test in which nothing happens passes too. */
internal class Tally {
    private val counts = mutableMapOf<String, Int>()

    fun count(what: String, times: Int = 1) {
        counts[what] = of(what) + times
    }

    fun count(fault: Fault) = count(nameOf(fault))

    fun of(what: String): Int = counts[what] ?: 0

    /** `name: count, at least minimum` of each that is too low. */
    fun below(minimums: Map<String, Int>): List<String> =
        minimums.filter { (what, minimum) -> of(what) < minimum }.map { (what, minimum) -> "$what: ${of(what)}, at least $minimum" }

    override fun toString(): String = counts.toSortedMap().map { (what, times) -> "$what: $times" }.joinToString("\n")

    companion object {
        const val SEEDS = "seeds"
        const val BOTH_UNSENT = "seeds with unsent changes on two devices at once"
        const val LIVING_END = "seeds that end with grades, evaluations and members"
        const val SET_ASIDE = "outcome: grades set aside"
        const val CLASS_BACK = "outcome: class came back"
        const val RUBRIC_BACK = "outcome: deleted rubric came back"
        const val COMBINED = "outcome: rubric combined"
        const val RESTORE_DELETED = "seeds whose restore deleted rows"
        const val RESTORE_REVIVED = "seeds whose restore brought deleted rows back"
        const val RESET_UNSENT = "false old copies with unsent changes"
        const val KEPT_LEVELS = "outcome: rubric with the levels of a deleted scale"

        fun nameOf(fault: Fault) = "fault: $fault"

        fun nameOf(action: TeacherAction) = "action: ${action.name}"
    }
}
