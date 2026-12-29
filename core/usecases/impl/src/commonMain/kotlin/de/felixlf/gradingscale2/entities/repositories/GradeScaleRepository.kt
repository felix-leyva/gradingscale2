package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import de.felixlf.gradingscale2.entities.daos.RestoreGradeScaleResult
import de.felixlf.gradingscale2.entities.models.GradeScale
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow

/**
 * Repository for [GradeScale] entities.
 */
internal interface GradeScaleRepository {
    /**
     * Get a [GradeScale] by its unique identifier.
     */
    fun getGradeScaleById(id: String): Flow<GradeScale?>

    /**
     * Shared stream of all [GradeScale]s.
     */
    val gradeScales: SharedFlow<ImmutableList<GradeScale>>

    /**
     * The ids of every stored scale, also of the damaged ones that [gradeScales] leaves out.
     */
    suspend fun getStoredGradeScaleIds(): Option<ImmutableSet<String>>

    /**
     * Whether this install has got its built-in scales, whatever the teacher did with them since. None = cannot tell.
     */
    suspend fun areBuiltInGradeScalesCreated(): Option<Boolean>

    /**
     * Store the built-in [scales] once per install: all or nothing, never over a stored id, a no-op once done.
     */
    suspend fun createBuiltInGradeScales(scales: ImmutableList<GradeScale>): Option<Unit>

    /**
     * Insert or update a [GradeScale] and return its id.
     */
    suspend fun upsertGradeScale(gradeScale: GradeScale): Option<String>

    /**
     * Store a deleted [GradeScale] again under its old ids, never over a stored one.
     */
    suspend fun restoreGradeScale(gradeScale: GradeScale): RestoreGradeScaleResult

    /**
     * Delete a [GradeScale].
     */
    suspend fun deleteGradeScale(gradeScaleId: String): Option<Unit>
}
