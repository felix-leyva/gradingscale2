package de.felixlf.gradingscale2.entities.features.rubric.list

/** One row of the rubric list; a blank [name] is shown as "Name missing" (drafts may have none). */
internal data class RubricListItem(
    val id: String,
    val name: String,
    val subject: String?,
)
