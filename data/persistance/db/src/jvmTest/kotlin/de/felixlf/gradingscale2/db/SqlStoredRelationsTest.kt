package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowSamples.takeOver
import de.felixlf.gradingscale2.db.SyncWorld.Companion.syncTest
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

class SqlStoredRelationsTest {
    private suspend fun SyncWorld.rubricsWithoutLevels(scaleId: String) = inStore { relations.rubricsWithoutLevelsOf(scaleId) }

    @Test
    fun a_rubric_needs_the_levels_of_its_scale_until_it_has_a_copy() = syncTest {
        takeOver()
        val talk = key(SyncCollectionType.Rubrics, "r2")
        assertEquals(emptyList(), rubricsWithoutLevels("g0"))
        assertEquals(listOf(talk), rubricsWithoutLevels("g1"), "r1 has its own levels")

        val levels = persistentListOf(CustomLevel("g1a", "1+", 0.0))
        takeOver(listOf(SyncItem.Rubric(SyncRowSamples.rubric2.copy(deletedScaleLevels = levels), sortKey = 1)))
        assertEquals(emptyList(), rubricsWithoutLevels("g1"))

        val draft = SyncRowSamples.rubric2.copy(levelMode = LevelMode.Custom(persistentListOf()))
        takeOver(listOf(SyncItem.Rubric(draft, sortKey = 1)))
        assertEquals(emptyList(), rubricsWithoutLevels("g1"), "the own levels of a draft can still be missing")
    }

    @Test
    fun members_and_the_next_place_on_a_roster() = syncTest {
        takeOver()
        val members = listOf("ben", ADA).map { key(SyncCollectionType.ClassMembers, "k1", it) }
        assertEquals(members, inStore { relations.membersOf("k1") }, "2 and 3, not in the order of the ids")
        assertEquals(emptyList(), inStore { relations.membersOf("k9") })
        assertEquals(5, inStore { relations.nextRosterPosition("e1") }, "after Ada's 4")
        assertEquals(0, inStore { relations.nextRosterPosition("e9") })
    }

    @Test
    fun evaluations_of_a_class_come_in_the_order_of_lists() = syncTest {
        takeOver()
        takeOver(listOf("e6", "e5").map { SyncItem.Evaluation(it, "r1", "Same place", "k1", sortKey = 6) })
        val expected = listOf("e2", "e5", "e6", "e1").map { key(SyncCollectionType.Evaluations, it) }
        assertEquals(expected, inStore { relations.evaluationsOf("k1") })
        assertEquals(emptyList(), inStore { relations.evaluationsOf("k0") })
    }

    @Test
    fun the_first_evaluation_of_a_rubric_in_the_order_of_lists() = syncTest {
        takeOver()
        takeOver(listOf("e6" to -6L, "e5" to -6L, "e4" to -5L).map { (id, sortKey) -> SyncItem.Evaluation(id, "r1", "Any", "k1", sortKey) })
        assertEquals(key(SyncCollectionType.Evaluations, "e5"), inStore { relations.firstEvaluationWith("r1") })
        assertEquals(null, inStore { relations.firstEvaluationWith("r9") })
    }

    @Test
    fun the_rubric_of_a_criterion_is_found_without_an_evaluation() = syncTest {
        takeOver(SyncRowSamples.all + SyncRowSamples.debate)
        suspend fun rubricWith(criterionId: String) = inStore { relations.rubricWith(criterionId) }
        assertEquals(SyncRowSamples.debate.key, rubricWith("n2"))
        assertEquals(SyncRowSamples.rubric.key, rubricWith("c1b"), "a sub-criterion")
        assertEquals(null, rubricWith("c9"))
    }

    @Test
    fun students_who_are_missing_in_a_class_are_those_on_its_rosters() = syncTest {
        takeOver()
        assertEquals(emptyList(), inStore { relations.studentsMissingInClass("k2") }, "Ada is a member")
        assertEquals(1, inStore { relations.nextMemberPosition("k2") })
        assertEquals(4, inStore { relations.nextMemberPosition("k1") }, "after the last one, whatever is missing before it")

        inStore { rowWriter.delete(key(SyncCollectionType.ClassMembers, "k2", ADA)) }
        assertEquals(listOf(ADA), inStore { relations.studentsMissingInClass("k2") })
        assertEquals(0, inStore { relations.nextMemberPosition("k2") })
        assertEquals(emptyList(), inStore { relations.studentsMissingInClass("k0") })
    }
}
