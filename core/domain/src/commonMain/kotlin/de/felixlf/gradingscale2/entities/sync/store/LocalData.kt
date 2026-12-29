package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import kotlinx.collections.immutable.ImmutableList

/**
 * The stored data as a whole, for the moment in which it gets another owner (#116). The order of a take-over: [forgetAccount]
 * and [removeAll] if the data goes, rows and built-in scales, [SyncStateRecord.adopt], [markAll].
 */
interface LocalData {
    /** Every stored row of [collection], damaged ones too, in the order of the ids. */
    suspend fun keys(collection: SyncCollectionType): ImmutableList<RowKey>

    /** Every stored rubric as the tables have it, damaged ones too, in the order of the ids. */
    suspend fun storedRubrics(): ImmutableList<StoredRubric>

    /**
     * What would be lost with this database: rows with a change that the server is not known to have, on their way and refused
     * ones too, and grades that sync has set aside. A row counts once.
     */
    suspend fun unsentChanges(): Int

    /** Records every stored row as changed. Fails the transaction while capture is off, where all marks would be lost. */
    suspend fun markAll()

    /**
     * The owner and all that is known about the server, not the data. Afterwards capture is off. Grades that sync has set aside
     * are data and stay with their notices.
     */
    suspend fun forgetAccount()

    /**
     * Everything of the teacher and the built-in scales. [keepsCalculator]: the weighted grades, which no account has a copy
     * of. Fails the transaction while there is an owner ([forgetAccount] goes first), or every row would leave a tombstone.
     * The data of the replaced app is never imported afterwards, or it would get into the account of the next owner.
     */
    suspend fun removeAll(keepsCalculator: Boolean)

    /** From now on this database never creates built-in scales: which ones there are is up to the account. */
    suspend fun setBuiltInScalesCreated()

    /**
     * Like a new installation, with the same ids and places, so that two devices make the same rows. Does nothing if this
     * database had them before: the teacher may have deleted them.
     */
    suspend fun createBuiltInScales(scales: ImmutableList<GradeScale>)
}
