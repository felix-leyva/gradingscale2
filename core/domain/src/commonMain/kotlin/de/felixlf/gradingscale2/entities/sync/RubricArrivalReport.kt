package de.felixlf.gradingscale2.entities.sync

/**
 * Where the sync engine reports a [RubricArrival], after the change is committed, so that whoever reads the rubric then finds it.
 * It is called in the middle of a pull: an implementation neither blocks nor does the work itself.
 */
fun interface RubricArrivalReport {
    fun arrived(arrival: RubricArrival)
}
