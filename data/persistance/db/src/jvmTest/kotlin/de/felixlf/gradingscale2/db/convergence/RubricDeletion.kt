package de.felixlf.gradingscale2.db.convergence

/**
 * A teacher deleted the rubric [rubricId] on [device]. [outside]: evaluations with it that were anywhere else at that moment.
 * [gone]: those that bring nothing back, because the teacher had deleted them there before.
 */
internal class RubricDeletion(
    val rubricId: String,
    val device: String,
    outside: Set<String>,
    private val gone: Set<String>,
) {
    private val outside = outside.toMutableSet()
    private val lostOn = mutableSetOf(device)

    /** Only an evaluation can explain that the rubric is back. */
    fun isReturnExplained(): Boolean = outside.isNotEmpty()

    fun noteLost(device: String) {
        lostOn += device
    }

    /**
     * A teacher wrote [evaluationId] with the rubric on [device]. On a device that had lost the rubric this explains nothing: the
     * teacher could do it only because the rubric was back already.
     */
    fun noteUse(device: String, evaluationId: String) {
        if (device !in lostOn && evaluationId !in gone) outside += evaluationId
    }

    /** The server kept [evaluationIds] alive under the dead rubric, although [device] had asked it to delete them. */
    fun noteRefused(evaluationIds: Set<String>) {
        outside += evaluationIds
    }
}
