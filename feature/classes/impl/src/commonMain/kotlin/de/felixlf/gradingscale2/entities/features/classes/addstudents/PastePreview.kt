package de.felixlf.gradingscale2.entities.features.classes.addstudents

import kotlinx.collections.immutable.ImmutableList

/** The Type or paste tab; counts come from PasteMatch, so the summary and the button never re-derive them. */
internal data class PastePreview(
    /** The draft text: the field's initial text when the window (re)opens; the field never receives it afterwards. */
    val text: String,
    val rows: ImmutableList<PasteRowItem>,
    val nameCount: Int,
    val newCount: Int,
    val existingCount: Int,
    val skippedCount: Int,
) {
    val addCount: Int = newCount + existingCount
    val hasRows: Boolean = rows.isNotEmpty()
}
