package de.felixlf.gradingscale2.entities.models.rubric

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** The criteria a teacher grades for this one: its sub-criteria, or itself when it has none. */
fun Criterion.leaves(): ImmutableList<Criterion> = if (isLeaf) persistentListOf(this) else subCriteria

/**
 * Leaves of a rubric's main criteria, in rubric order. The one place for this rule, because counts, grades and
 * descriptors must all agree on what can be graded.
 */
fun List<Criterion>.leaves(): ImmutableList<Criterion> = flatMap { main -> main.leaves() }.toImmutableList()
