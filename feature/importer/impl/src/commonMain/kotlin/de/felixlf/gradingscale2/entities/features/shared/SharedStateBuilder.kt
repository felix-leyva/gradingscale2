package de.felixlf.gradingscale2.entities.features.shared

import kotlinx.collections.immutable.toImmutableList

/** Puts the state together. What is hidden is left out here, never where it is read: "Undo" needs no new request (#298). */
internal object SharedStateBuilder {
    fun build(
        listing: SharedListing,
        preview: SharedPreviewState,
        input: SharedScreenInput,
        moderation: ModerationLists,
    ): SharedImportUIState = SharedImportUIState(
        search = listing.search,
        query = input.query,
        list = shownList(listing.state, input.query, moderation),
        preview = shownPreview(preview, input.showsDescriptors, moderation),
        awaitingRules = input.awaitingRules,
        moderation = moderation,
    )

    fun withCopy(fetched: FetchedPreview, own: OwnItems?, progress: ImportProgress?): SharedPreviewState {
        val shown = fetched.state as? SharedPreviewState.Shown
        val content = fetched.content
        if (shown == null || content == null || own == null) return fetched.state
        return shown.copy(copy = SharedCopyStates.of(shown.id, content, own, progress))
    }

    private fun shownList(list: SharedListState, query: String, moderation: ModerationLists): SharedListState {
        if (list !is SharedListState.Results) return list
        val found = list.entries.matching(query)
        val shown = found.filterNot { moderation.hides(it.id, it.by) }.toImmutableList()
        return SharedListState.Results(shown, hiddenCount = found.size - shown.size)
    }

    private fun shownPreview(preview: SharedPreviewState, showsDescriptors: Boolean, moderation: ModerationLists): SharedPreviewState =
        when {
            preview !is SharedPreviewState.Shown -> preview
            moderation.hides(preview.id, preview.by) -> SharedPreviewState.None
            else -> preview.copy(showsDescriptors = showsDescriptors)
        }
}
