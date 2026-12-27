package de.felixlf.gradingscale2.entities.sync.store

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.sync.RowKey

/** The entity tables, one synced row at a time. */
interface LocalRows {
    suspend fun read(key: RowKey): LocalRow

    /**
     * A stored scale with its grades, which are the levels of a "one per grade" rubric. None if it is not stored or is
     * damaged: a merge then knows no levels and drops no text for its level.
     */
    suspend fun gradeScale(id: String): Option<GradeScale>
}
