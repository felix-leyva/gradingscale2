package de.felixlf.gradingscale2.db.convergence

/** One thing that is wrong at the end of a run. */
internal data class ConvergenceProblem(val check: Check, val detail: String) {
    override fun toString(): String = "$check: $detail"
}
