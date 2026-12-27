package de.felixlf.gradingscale2.entities.features.rubric.list

import de.felixlf.gradingscale2.entities.sharing.ImportedItem

/** One row of the rubric list; a blank [name] is shown as "Name missing" (drafts may have none). */
internal data class RubricListItem(
    val id: String,
    val name: String,
    val subject: String?,
    /** Set for a copy of a shared rubric. */
    val importedFrom: ImportedItem? = null,
)
