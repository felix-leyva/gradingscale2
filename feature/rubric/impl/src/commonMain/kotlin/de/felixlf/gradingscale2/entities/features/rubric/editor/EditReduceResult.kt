package de.felixlf.gradingscale2.entities.features.rubric.editor

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** The next session plus the effects the UIModel runs, in order. */
internal data class EditReduceResult(
    val session: EditRubricSession,
    val effects: ImmutableList<EditorEffect> = persistentListOf(),
)
