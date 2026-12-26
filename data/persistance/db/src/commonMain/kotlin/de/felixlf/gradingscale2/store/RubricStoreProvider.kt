package de.felixlf.gradingscale2.store

import arrow.core.Option
import arrow.core.flatten
import de.felixlf.gradingscale2.damaged.DamagedDataKind
import de.felixlf.gradingscale2.damaged.DamagedDataReporter
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import io.github.xxfast.kstore.KStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class RubricStoreProvider(
    private val store: KStore<RubricStoreData>,
    private val dispatcherProvider: DispatcherProvider,
    private val reporter: DamagedDataReporter,
) : RubricStore {
    // KStore.update cannot report a rejected transform, so read-transform-write is serialized here instead.
    private val writeMutex = Mutex()

    // Pre-classes snapshots are upgraded on every read and before every write, so callers only ever see v2.
    override val data: Flow<RubricStoreData> = store.updates
        .map { RubricStoreMigration.migrate(it ?: RubricStoreData()) }
        .onEach { reporter.reportStored(DamagedDataKind.RUBRIC, it.damagedRubrics) }

    override suspend fun <R> updateWithResult(transform: (RubricStoreData) -> Option<StoreUpdate<R>>): Option<R> =
        withContext(dispatcherProvider.io) {
            Option.catch {
                writeMutex.withLock {
                    val stored = store.get() ?: RubricStoreData()
                    transform(RubricStoreMigration.migrate(stored)).map { update ->
                        writeIfChanged(stored, update.data)
                        update.result
                    }
                }
            }.flatten()
        }

    /** Compared with the raw stored value, so even a no-op transform persists a freshly migrated snapshot. */
    private suspend fun writeIfChanged(
        stored: RubricStoreData,
        updated: RubricStoreData,
    ) {
        if (updated !== stored) store.set(updated)
    }
}
