package de.felixlf.gradingscale2.entities.usecases.classes

import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

/** Classes list and pickers (§6): archived ones included and flagged; the UI collapses them under "Archived (n)". A–Z. */
fun interface GetClassesUseCase {
    operator fun invoke(): Flow<ImmutableList<ClassSummary>>
}
