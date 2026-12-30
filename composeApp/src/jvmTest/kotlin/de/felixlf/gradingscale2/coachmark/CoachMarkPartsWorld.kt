package de.felixlf.gradingscale2.coachmark

import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import org.koin.core.module.Module

/** The real lists of "Rubrics & Classes", and what the device remembers of their help marks. */
internal class CoachMarkPartsWorld(seenAtStart: Set<CoachMarkScreen>) {
    val seen = MutableStateFlow(seenAtStart)
    val stored = EvaluationTestWorld("Ana")
    val modules: List<Module> = stored.modules + seenCoachMarksModule(seen)

    /** Then the first button of the evaluations leads to the rubrics. */
    fun withoutRubricAndEvaluation() = apply {
        stored.rubrics.value = persistentListOf()
        stored.evaluations.value = emptyMap()
    }

    /** More than any window of the tests shows at once. */
    fun withManyClasses() = apply {
        stored.otherClasses.value = List(MANY) { SchoolClass(id = "other$it", name = "10-${it + 1}") }.toImmutableList()
    }

    fun withOnlyAnArchivedClass() = apply {
        stored.isClassDeleted.value = true
        stored.otherClasses.value = persistentListOf(SchoolClass(id = "old", name = "8b", archived = true))
    }

    private companion object {
        const val MANY = 15
    }
}
