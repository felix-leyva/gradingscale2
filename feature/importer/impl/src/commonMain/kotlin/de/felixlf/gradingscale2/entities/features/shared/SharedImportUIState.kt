package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.sharing.SharedType

/** [search] is what [list] and [preview] belong to. */
internal data class SharedImportUIState(
    val query: String = "",
    val list: SharedListState = SharedListState.NoCountry,
    val preview: SharedPreviewState = SharedPreviewState.None,
    val search: SharedSearch? = null,
) {
    /** The screen knows the wanted part and country a frame before the model; until then nothing old may show. */
    fun shownFor(type: SharedType, country: String?): SharedImportUIState =
        if (search?.type == type && search.country == country) {
            this
        } else {
            copy(list = SharedListState.Loading, preview = SharedPreviewState.None)
        }
}
