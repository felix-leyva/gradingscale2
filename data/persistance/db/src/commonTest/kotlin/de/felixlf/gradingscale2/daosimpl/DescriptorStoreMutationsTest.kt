package de.felixlf.gradingscale2.daosimpl

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.store.RubricStoreData
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class DescriptorStoreMutationsTest {

    private val distractor = Rubric(
        id = "r-dist",
        name = "Dist",
        gradeScaleId = "de",
        criteria = persistentListOf(Criterion("d-leaf", "Leaf", 1.0)),
        descriptors = persistentListOf(Descriptor("r-dist", "d-leaf", "1", "Dist text")),
    )
    private val target = Rubric(
        id = "r-1",
        name = "Target",
        gradeScaleId = "de",
        criteria = persistentListOf(
            Criterion("c-leaf", "Leaf", 0.5),
            Criterion("c-parent", "Parent", 0.5, persistentListOf(Criterion("c-sub", "Sub", 1.0))),
        ),
        descriptors = persistentListOf(
            Descriptor("r-1", "c-leaf", "1", "Old leaf"),
            Descriptor("r-1", "c-sub", "2", "Sub"),
        ),
    )
    private val seeded = RubricStoreData(rubrics = persistentListOf(distractor, target))

    @Test
    fun canonicalize_filters_non_leaves_rewrites_rubric_id_last_wins_and_sorts() {
        val result = DescriptorStoreMutations.canonicalize(
            rubricId = "r-1",
            descriptors = listOf(
                Descriptor("other", "c-sub", "2", "B"),
                Descriptor("r-1", "c-parent", "1", "Not a leaf"),
                Descriptor("r-1", "c-leaf", "2", "A2"),
                Descriptor("r-1", "c-leaf", "1", "A1 first"),
                Descriptor("r-1", "c-leaf", "1", "A1 last"),
            ),
            validLeafIds = target.leafCriterionIds,
        )

        assertEquals(
            listOf(
                Descriptor("r-1", "c-leaf", "1", "A1 last"),
                Descriptor("r-1", "c-leaf", "2", "A2"),
                Descriptor("r-1", "c-sub", "2", "B"),
            ),
            result,
        )
    }

    @Test
    fun upsert_merges_into_target_only_and_overwrites_same_key() {
        val updated = assertNotNull(
            DescriptorStoreMutations.upsertDescriptors(
                seeded,
                listOf(Descriptor("r-1", "c-sub", "1", "New sub"), Descriptor("r-1", "c-leaf", "1", "New leaf")),
            ).getOrNull(),
        )

        assertEquals(distractor, updated.rubrics[0])
        assertEquals(
            listOf(
                Descriptor("r-1", "c-leaf", "1", "New leaf"),
                Descriptor("r-1", "c-sub", "1", "New sub"),
                Descriptor("r-1", "c-sub", "2", "Sub"),
            ),
            updated.rubrics[1].descriptors,
        )
    }

    @Test
    fun upsert_rejects_whole_batch_when_any_descriptor_targets_unknown_rubric_or_non_leaf() {
        val valid = Descriptor("r-1", "c-leaf", "1", "Valid")
        assertTrue(DescriptorStoreMutations.upsertDescriptors(seeded, listOf(valid, Descriptor("missing", "c-leaf", "1", "X"))).isNone())
        assertTrue(DescriptorStoreMutations.upsertDescriptors(seeded, listOf(valid, Descriptor("r-1", "c-parent", "1", "X"))).isNone())
        // A leaf of another rubric is not a leaf of this one.
        assertTrue(DescriptorStoreMutations.upsertDescriptors(seeded, listOf(valid, Descriptor("r-1", "d-leaf", "1", "X"))).isNone())
    }

    @Test
    fun delete_for_criterion_removes_only_matching_descriptors_of_target_rubric() {
        val updated = DescriptorStoreMutations.deleteDescriptorsForCriterion(seeded, "r-1", "c-leaf")

        assertEquals(distractor, updated.rubrics[0])
        assertEquals(listOf(Descriptor("r-1", "c-sub", "2", "Sub")), updated.rubrics[1].descriptors)
    }

    @Test
    fun delete_for_criterion_returns_same_instance_when_nothing_matches() {
        assertSame(seeded, DescriptorStoreMutations.deleteDescriptorsForCriterion(seeded, "r-1", "missing"))
        assertSame(seeded, DescriptorStoreMutations.deleteDescriptorsForCriterion(seeded, "missing", "c-leaf"))
        // Same criterion ID owned by another rubric is not touched.
        assertSame(seeded, DescriptorStoreMutations.deleteDescriptorsForCriterion(seeded, "r-1", "d-leaf"))
    }
}
