package de.felixlf.gradingscale2.store

import arrow.core.Option
import arrow.core.flatten
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import io.github.xxfast.kstore.KStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class RubricStoreProvider(
    private val store: KStore<RubricStoreData>,
    private val dispatcherProvider: DispatcherProvider,
) : RubricStore {
    // KStore.update cannot report a rejected transform, so read-transform-write is serialized here instead.
    private val writeMutex = Mutex()

    override val data: Flow<RubricStoreData> = store.updates.map { it ?: RubricStoreData() }

    override suspend fun update(transform: (RubricStoreData) -> Option<RubricStoreData>): Option<Unit> =
        withContext(dispatcherProvider.io) {
            Option.catch {
                writeMutex.withLock {
                    val current = store.get() ?: RubricStoreData()
                    transform(current).map { updated -> writeIfChanged(current, updated) }
                }
            }.flatten()
        }

    private suspend fun writeIfChanged(
        current: RubricStoreData,
        updated: RubricStoreData,
    ) {
        if (updated !== current) store.set(updated)
    }
}
