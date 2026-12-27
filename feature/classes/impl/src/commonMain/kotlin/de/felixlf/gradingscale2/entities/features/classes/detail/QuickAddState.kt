package de.felixlf.gradingscale2.entities.features.classes.detail

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

internal data class QuickAddState(
    /** The UIModel owns the query; the field mirrors it (one source of truth, cleared when an add is accepted). */
    val query: String,
    /** Non-members containing the query, A–Z, at most four. */
    val suggestions: ImmutableList<SuggestionItem>,
    val hint: QuickAddHint,
    /** Goes up when an add clears the query, which [query] alone cannot show if the screen never saw the added text. */
    val clearCount: Int = 0,
) {
    val showsSuggestions: Boolean = query.isNotBlank()

    /** "Add “So” as a new student" is inert while a member has exactly that name (canvas addNew guard). */
    val isNewRowBlocked: Boolean = hint is QuickAddHint.AlreadyInClass

    companion object {
        val Idle = QuickAddState(query = "", suggestions = persistentListOf(), hint = QuickAddHint.Idle)
    }
}
