package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.convergence.RubricEdits.editAnyRubric
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

/** The parts of a rubric that grades hang on. The weights always sum to 1. */
internal object CriteriaActions {
    val all = listOf(
        TeacherAction("change the weights of a rubric", weight = 6) { editAnyRubric { changeWeights(it) } },
        TeacherAction("split a criterion", weight = 5) { editAnyRubric { split(it) } },
        TeacherAction("merge sub-criteria", weight = 4) { editAnyRubric { merge(it) } },
        TeacherAction("add a criterion", weight = 4) { editAnyRubric { add(it) } },
        TeacherAction("remove a criterion", weight = 3) { editAnyRubric { remove(it) } },
    )

    private fun TeacherAtDevice.changeWeights(rubric: Rubric): Rubric? {
        if (rubric.criteria.size < 2) return null
        val shares = rubric.criteria.map { choices.random.nextInt(1, 100) }
        val sum = shares.sum().toDouble()
        val changed = rubric.criteria.zip(shares) { criterion, share -> criterion.copy(weight = share / sum) }
        return rubric.copy(criteria = changed.toPersistentList())
    }

    private fun TeacherAtDevice.split(rubric: Rubric): Rubric? {
        val main = choices.pick(rubric.criteria.filter { it.isLeaf }.sortedBy { it.id }) ?: return null
        val halves = persistentListOf(Criterion(choices.newId("c"), "Half", 0.5), Criterion(choices.newId("c"), "Half", 0.5))
        return rubric.replacing(main, main.copy(subCriteria = halves))
    }

    private fun TeacherAtDevice.merge(rubric: Rubric): Rubric? {
        val main = choices.pick(rubric.criteria.filterNot { it.isLeaf }.sortedBy { it.id }) ?: return null
        return rubric.replacing(main, main.copy(subCriteria = persistentListOf()))
    }

    private fun TeacherAtDevice.add(rubric: Rubric): Rubric? {
        val main = choices.pick(rubric.criteria.sortedBy { it.id }) ?: return null
        val half = main.weight / 2
        val halved = rubric.criteria.map { if (it == main) it.copy(weight = half) else it }
        return rubric.copy(criteria = (halved + Criterion(choices.newId("c"), "New", half)).toPersistentList())
    }

    private fun TeacherAtDevice.remove(rubric: Rubric): Rubric? {
        if (rubric.criteria.size < 2) return null
        val rest = rubric.criteria - rubric.criteria.sortedBy { it.id }.random(choices.random)
        val sum = rest.sumOf { it.weight }
        return rubric.copy(criteria = rest.map { it.copy(weight = (it.weight / sum).coerceAtMost(1.0)) }.toPersistentList())
    }

    private fun Rubric.replacing(old: Criterion, new: Criterion) =
        copy(criteria = criteria.map { if (it == old) new else it }.toPersistentList())
}
