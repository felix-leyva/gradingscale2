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
     * Atomically applies [transform] to the current snapshot.
     *
     * Returning `None` rejects the change (nothing is written, result is `None`); returning the very same
     * instance is a no-op that skips the write but still succeeds. Storage failures also yield `None`.
     */
    suspend fun update(transform: (RubricStoreData) -> Option<RubricStoreData>): Option<Unit>
}
