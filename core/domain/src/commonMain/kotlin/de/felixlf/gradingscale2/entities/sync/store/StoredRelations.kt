package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.sync.RowKey
import kotlinx.collections.immutable.ImmutableList

/** Questions over several tables that no single row answers. Read only: every decision is made in `:core:sync`. */
interface StoredRelations {
    /** "One per grade" rubrics on this scale without a copy of its levels, damaged ones too, in the order of their ids. */
    suspend fun rubricsWithoutLevelsOf(scaleId: String): ImmutableList<RowKey>

    /**
     * Student ids that an evaluation of the class has on its roster as not left, although they are no members of the class.
     * Each once, in the order of lists: `sort_key`, then id.
     */
    suspend fun studentsMissingInClass(classId: String): ImmutableList<String>

    /** The position after the last member of the class; 0 if it has none. */
    suspend fun nextMemberPosition(classId: String): Int
}
