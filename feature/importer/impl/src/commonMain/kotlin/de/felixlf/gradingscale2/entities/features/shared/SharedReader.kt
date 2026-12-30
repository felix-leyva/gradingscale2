package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.entities.sharing.SharedEntry
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Reads the catalogue. A list is kept per type and country, so that switching parts does not ask again. */
internal class SharedReader(private val catalog: SharedCatalog) {
    private val lists = mutableMapOf<SharedSearch, ImmutableList<SharedEntry>>()

    fun list(wanted: SharedSearch?): Flow<SharedListing> = flow {
        val country = wanted?.country
        if (country == null) {
            emit(SharedListing(wanted, SharedListState.NoCountry))
            return@flow
        }
        val key = wanted.copy(attempt = 0)
        lists[key]?.let { kept ->
            emit(SharedListing(wanted, SharedListState.Results(kept)))
            return@flow
        }
        emit(SharedListing(wanted, SharedListState.Loading))
        val state = catalog.search(wanted.type, country).fold(
            { SharedListState.Failed(it) },
            { entries -> SharedListState.Results(entries.also { lists[key] = it }) },
        )
        emit(SharedListing(wanted, state))
    }

    fun preview(opening: SharedOpening?): Flow<FetchedPreview> = flow {
        if (opening == null) {
            emit(FetchedPreview(SharedPreviewState.None))
            return@flow
        }
        emit(FetchedPreview(SharedPreviewState.Loading(opening.id)))
        emit(
            catalog.item(opening.id).fold(
                { FetchedPreview(SharedPreviewState.Failed(opening.id, it)) },
                { FetchedPreview(SharedPreviewState.Shown(opening.id, it.toPreview(), it.by), it.content) },
            ),
        )
    }
}
