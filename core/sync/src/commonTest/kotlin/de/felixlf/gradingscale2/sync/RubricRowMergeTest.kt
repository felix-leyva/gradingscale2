package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** What surrounds the merge of the parts, which has its own tests in `:core:domain`. */
class RubricRowMergeTest {
    private val base = SyncItem.Rubric(
        rubric = Rubric(
            id = "r1",
            name = "Essay",
            gradeScaleId = "g1",
            criteria = persistentListOf(Criterion("c1", "Content", 0.5), Criterion("c2", "Style", 0.5)),
        ),
        sortKey = 5,
        sourceShareId = "share",
    )
    private val duplicateIds = persistentListOf(Criterion("c1", "Content", 0.5), Criterion("c1", "Style", 0.5))
    private val custom = LevelMode.Custom(persistentListOf(CustomLevel("l1", "Good", 0.0)))

    private fun SyncItem.Rubric.with(change: Rubric.() -> Rubric) = copy(rubric = rubric.change())

    private fun merge(local: SyncItem.Rubric, server: SyncItem.Rubric, base: SyncItem.Rubric? = this.base) =
        RubricRowMerge.merge(base, local, server, persistentListOf())

    @Test
    fun without_a_base_local_is_kept() {
        val local = base.with { copy(name = "Here") }
        val server = base.copy(sortKey = 9, sourceShareId = null).with { copy(subject = "There") }
        assertEquals(local, merge(local, server, base = null))
    }

    @Test
    fun changes_of_both_sides_are_combined() {
        val merged = merge(local = base.with { copy(name = "Here") }, server = base.with { copy(subject = "There") })
        assertEquals(base.with { copy(name = "Here", subject = "There") }, merged)
    }

    /** The rubric stays on its scale, which is back with one grade less: only the scale tells that the text has lost its level. */
    @Test
    fun the_scales_reach_the_merge() {
        val text = Descriptor("r1", "c1", "g1b", "Old")
        val copy = persistentListOf(CustomLevel("g1a", "1", 0.5), CustomLevel("g1b", "2", 0.0))
        val before = base.with { copy(deletedScaleLevels = copy, descriptors = persistentListOf(text)) }
        val local = before.with { copy(descriptors = persistentListOf(text.copy(text = "Edited"))) }
        val server = base
        val other = GradeScale("g0", "Other", 10.0, persistentListOf(Grade("1", 0.0, "g0", "Other", "g0a")))
        val scale = GradeScale("g1", "Scale", 10.0, persistentListOf(Grade("1", 0.0, "g1", "Scale", "g1a")))

        assertEquals(server, RubricRowMerge.merge(before, local, server, persistentListOf(other, scale)))
        assertEquals(
            server.with { copy(descriptors = local.rubric.descriptors) },
            RubricRowMerge.merge(before, local, server, persistentListOf(other)),
        )
    }

    /** The server cannot have it, because no device reads such a row. */
    @Test
    fun a_result_with_bad_ids_keeps_local() {
        val local = base.with { copy(criteria = duplicateIds) }
        val server = base.copy(sortKey = 9).with { copy(name = "There") }
        assertEquals(local, merge(local, server))
    }

    @Test
    fun sort_key_and_source_follow_the_parts() {
        assertEquals(9, merge(local = base.copy(sortKey = 9), server = base).sortKey, "here")
        assertEquals(9, merge(local = base, server = base.copy(sortKey = 9)).sortKey, "there")
        assertEquals(8, merge(local = base.copy(sortKey = 8), server = base.copy(sortKey = 9)).sortKey, "both")

        listOf("other", null).forEach { source ->
            assertEquals(source, merge(local = base.copy(sourceShareId = source), server = base).sourceShareId, "here")
            assertEquals(source, merge(local = base, server = base.copy(sourceShareId = source)).sourceShareId, "there")
            val both = merge(local = base.copy(sourceShareId = source), server = base.copy(sourceShareId = "there"))
            assertEquals(source, both.sourceShareId, "both")
        }
    }

    @Test
    fun only_scales_of_one_per_grade_versions_are_needed() {
        val onScale = { id: String -> base.with { copy(gradeScaleId = id) } }
        val customOn = { id: String -> onScale(id).with { copy(levelMode = custom) } }

        assertEquals(setOf("g1"), RubricRowMerge.neededScaleIds(base, base, base))
        assertEquals(setOf("g1", "g2", "g3"), RubricRowMerge.neededScaleIds(base, onScale("g2"), onScale("g3")))
        assertEquals(setOf("g2"), RubricRowMerge.neededScaleIds(null, onScale("g2"), customOn("g3")))
        assertEquals(setOf("g3"), RubricRowMerge.neededScaleIds(customOn("g1"), customOn("g2"), onScale("g3")))
        assertEquals(emptySet(), RubricRowMerge.neededScaleIds(customOn("g1"), customOn("g2"), customOn("g3")))
    }
}
