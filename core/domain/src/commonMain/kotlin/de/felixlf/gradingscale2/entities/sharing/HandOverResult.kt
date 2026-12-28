package de.felixlf.gradingscale2.entities.sharing

enum class HandOverResult {
    /** There was nothing to give. */
    Nothing,
    Done,

    /** At least one item did not move for now, as one that the review script holds; to be tried again. */
    Partly,
}
