package de.felixlf.gradingscale2.entities.examples

import kotlinx.collections.immutable.ImmutableList

/** Every version of the example inside the app: which one was installed depends on the language at that time, not now. */
fun interface ShippedExamples {
    /** Empty if the file cannot be read: the example then counts as the teacher's, which only leads to a question. */
    suspend fun all(): ImmutableList<BundledExample>
}
