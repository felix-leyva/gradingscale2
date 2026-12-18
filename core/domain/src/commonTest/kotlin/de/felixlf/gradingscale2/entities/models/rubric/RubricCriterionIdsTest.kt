package de.felixlf.gradingscale2.entities.models.rubric

import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RubricCriterionIdsTest {

    private val nestedRubric = Rubric(
        id = "r-1",
        name = "Oral exam",
        gradeScaleId = "de-1-6",
        criteria = persistentListOf(
            // Leaf main criterion placed before the parent so ordering bugs surface.
            Criterion(id = "m-leaf-first", name = "Pronunciation", weight = 0.2),
            Criterion(
                id = "m-parent",
                name = "Vocabulary",
                weight = 0.5,
                subCriteria = persistentListOf(
                    Criterion(id = "s-range", name = "Range", weight = 0.6),
                    Criterion(id = "s-choice", name = "Word choice", weight = 0.4),
                ),
            ),
            Criterion(id = "m-leaf-last", name = "Execution", weight = 0.3),
        ),
    )

    @Test
    fun allCriteria_lists_each_main_followed_by_its_subs_in_rubric_order() {
        assertEquals(
            listOf("m-leaf-first", "m-parent", "s-range", "s-choice", "m-leaf-last"),
            nestedRubric.allCriteria.map { it.id },
        )
    }

    @Test
    fun allCriterionIds_contains_mains_and_subs_in_rubric_order() {
        assertEquals(
            listOf("m-leaf-first", "m-parent", "s-range", "s-choice", "m-leaf-last"),
            nestedRubric.allCriterionIds.toList(),
        )
    }

    @Test
    fun leafCriterionIds_replaces_parents_with_their_subs_and_keeps_leaf_mains() {
        assertEquals(
            listOf("m-leaf-first", "s-range", "s-choice", "m-leaf-last"),
            nestedRubric.leafCriterionIds.toList(),
        )
        assertFalse("m-parent" in nestedRubric.leafCriterionIds)
    }

    @Test
    fun all_derived_ids_are_empty_for_a_rubric_without_criteria() {
        val empty = nestedRubric.copy(criteria = persistentListOf())

        assertTrue(empty.allCriteria.isEmpty())
        assertTrue(empty.allCriterionIds.isEmpty())
        assertTrue(empty.leafCriterionIds.isEmpty())
    }

    @Test
    fun duplicate_ids_collapse_in_id_sets_but_stay_visible_in_allCriteria() {
        val duplicated = nestedRubric.copy(
            criteria = persistentListOf(
                Criterion(
                    id = "dup",
                    name = "Vocabulary",
                    weight = 1.0,
                    subCriteria = persistentListOf(Criterion(id = "dup", name = "Range", weight = 1.0)),
                ),
            ),
        )

        assertEquals(2, duplicated.allCriteria.size)
        assertEquals(setOf("dup"), duplicated.allCriterionIds)
        assertEquals(setOf("dup"), duplicated.leafCriterionIds)
    }

    @Test
    fun derived_ids_are_recomputed_on_copy_and_not_serialized() {
        val updated = nestedRubric.copy(
            criteria = persistentListOf(Criterion(id = "only", name = "Only", weight = 1.0)),
        )
        assertEquals(setOf("only"), updated.leafCriterionIds)
        assertEquals(setOf("only"), updated.allCriterionIds)

        val json = Json.encodeToString(Rubric.serializer(), nestedRubric)
        assertFalse("leafCriterionIds" in json)
        assertFalse("allCriterionIds" in json)
        assertFalse("allCriteria" in json)
        val decoded = Json.decodeFromString(Rubric.serializer(), json)
        assertEquals(nestedRubric, decoded)
        assertEquals(nestedRubric.leafCriterionIds, decoded.leafCriterionIds)
    }
}
