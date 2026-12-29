package de.felixlf.gradingscale2.entities.sync

import kotlinx.coroutines.flow.Flow

/** The rubrics that sync changes while somebody listens: who reads a rubric before collecting can miss a change. */
interface RubricArrivals {
    fun observe(): Flow<RubricArrival>
}
