package de.felixlf.gradingscale2.entities.rubric

/** What became of the [server]'s version of one part of a rubric, or of one text, for [RubricMergeReport]. */
internal class PartChange<T>(base: T, local: T, server: T, merged: T) {
    /** Something this device did not have. */
    private val isNews: Boolean = server != base && server != local
    val isTaken: Boolean = isNews && merged == server
    val isOverruled: Boolean = isNews && merged != server
}
