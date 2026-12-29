package de.felixlf.gradingscale2.entities.daos

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.GradeScale
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.coroutines.flow.Flow

interface GradeScaleDao {
    /**
     * Get a [GradeScale] by its unique identifier.
     */
    fun getGradeScaleById(id: String): Flow<GradeScale?>

    /**
     * Get all [GradeScale]s.
     */
    fun getGradeScales(): Flow<ImmutableList<GradeScale>>

    /**
     * The ids of every stored scale, also of those too damaged to be read, which [getGradeScales] leaves out. A writer
     * that did not get an id from the teacher must not use one of these.
     */
    suspend fun getStoredGradeScaleIds(): Option<ImmutableSet<String>>

    /**
     * Whether this install has got its built-in scales. True also for upgraded installs that hold data: what the teacher
     * deleted there stays deleted. None = cannot tell, so write nothing.
     */
    suspend fun areBuiltInGradeScalesCreated(): Option<Boolean>

    /**
     * Stores [scales] and the flag in one transaction, so a failure halfway is retried whole. Insert only: an id that is
     * already stored (also of a damaged scale) fails it instead of being overwritten. No-op if the flag is set.
     */
    suspend fun createBuiltInGradeScales(scales: ImmutableList<GradeScale>): Option<Unit>

    /**
     * Insert or update a [GradeScale].
     */
    suspend fun upsertGradeScale(gradeScale: GradeScale): Option<Unit>

    /**
     * Stores the deleted [gradeScale] again under its old ids, in one transaction. Insert only: an update would replace the
     * grades of a stored scale or move a grade away from another one. The copies of these levels in the rubrics are deleted with it,
     * as Rubric.deletedScaleLevels demands: an old copy would else survive later changes of the scale.
     */
    suspend fun restoreGradeScale(gradeScale: GradeScale): RestoreGradeScaleResult

    /**
     * Delete a [GradeScale].
     */
    suspend fun deleteGradeScale(gradeScaleId: String): Option<Unit>
}
