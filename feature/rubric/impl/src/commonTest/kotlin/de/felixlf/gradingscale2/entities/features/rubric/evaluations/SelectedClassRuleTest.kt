package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals

class SelectedClassRuleTest {
    private fun options(vararg ids: String) =
        ids.map { EvaluationClassOption(classId = it, name = it, studentNames = persistentListOf()) }.toImmutableList()

    @Test
    fun nothingChosen_staysEmpty() {
        assertEquals(SelectedClass(), SelectedClassRule.next(SelectedClass(), options("c-9b")))
    }

    @Test
    fun offeredClass_countsAsSeen() {
        assertEquals(SelectedClass("c-9b", wasSeen = true), SelectedClassRule.next(SelectedClass("c-9b"), options("c-9", "c-9b")))
    }

    @Test
    fun justCreatedClass_isKeptUntilItArrives() {
        val created = SelectedClass("c-new")
        assertEquals(created, SelectedClassRule.next(created, options("c-9b")))
        assertEquals(SelectedClass("c-new", wasSeen = true), SelectedClassRule.next(created, options("c-9b", "c-new")))
    }

    @Test
    fun seenClassThatDisappears_isDropped_evenIfASimilarIdRemains() {
        assertEquals(SelectedClass(), SelectedClassRule.next(SelectedClass("c-9b", wasSeen = true), options("c-9", "c-9bb")))
        assertEquals(SelectedClass(), SelectedClassRule.next(SelectedClass("c-9b", wasSeen = true), options()))
    }
}
