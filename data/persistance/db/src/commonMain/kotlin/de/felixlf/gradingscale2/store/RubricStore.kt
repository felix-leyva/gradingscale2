package de.felixlf.gradingscale2.store

import arrow.core.Option
import kotlinx.coroutines.flow.Flow

/**
 * Narrow persistence port for the web rubric aggregate, hiding KStore and threading from the DAOs so
 * they only describe *what* changes as pure [RubricStoreData] transforms.
 */
internal interface RubricStore {
    /** Latest persisted snapshot; an empty snapshot stands in for a missing or cleared store. */
    val data: Flow<RubricStoreData>

    /**
     * Atomically applies [transform] to the current snapshot and returns [StoreUpdate.result], computed under the same
     * lock, so a DAO can report what it changed (a deleted student's snapshot) without a second, racy read.
     *
     * Returning `None` rejects the change (nothing is written, result is `None`); returning the very same data
     * instance is a no-op that skips the write but still returns the result. Storage failures also yield `None`.
     */
    suspend fun <R> updateWithResult(transform: (RubricStoreData) -> Option<StoreUpdate<R>>): Option<R>

    /** [updateWithResult] for transforms that only change data; same rules. */
    suspend fun update(transform: (RubricStoreData) -> Option<RubricStoreData>): Option<Unit> =
        updateWithResult { current -> transform(current).map { updated -> StoreUpdate(updated, Unit) } }
}
