package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.convergence.RubricEdits.editAnyRubric
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

internal object RubricActions {
    val all = listOf(
        TeacherAction("new rubric", weight = 5) { create() },
        TeacherAction("delete a rubric", weight = 1) { delete() },
        TeacherAction("rename a rubric", weight = 4) { editAnyRubric { it.copy(name = choices.newId("Renamed")) } },
        TeacherAction("edit a text of a rubric", weight = 5) { editAnyRubric { editText(it) } },
    )

    private suspend fun TeacherAtDevice.create(): String? {
        val scale = pick("grade_scale") ?: return null
        val id = choices.newId("r")
        val grades = gradeIds(scale)
        val hasOwnLevels = choices.random.nextBoolean()
        val levels = persistentListOf(CustomLevel("$id-l1", "Good", 0.5), CustomLevel("$id-l2", "Basic", 0.0))
        val criteria = persistentListOf(Criterion("$id-c1", "One", 0.5), Criterion("$id-c2", "Two", 0.5))
        val levelKey = if (hasOwnLevels) levels.first().id else choices.pick(grades) ?: return null
        val rubric = Rubric(
            id = id,
            name = "Rubric $id",
            gradeScaleId = scale,
            levelMode = if (hasOwnLevels) LevelMode.Custom(levels) else LevelMode.OnePerGrade,
            criteria = criteria,
            descriptors = persistentListOf(Descriptor(id, criteria.first().id, levelKey, "Text")),
        )
        save { daos.rubricDao.upsertRubric(rubric) }
        return "$id $scale ownLevels=$hasOwnLevels"
    }

    private suspend fun TeacherAtDevice.delete(): String? {
        val rubric = pick("rubric") ?: return null
        val evaluations = ids("evaluation", "rubric_id = '$rubric'")
        evaluations.forEach { save { daos.evaluationDao.deleteEvaluation(it) } }
        save { daos.rubricDao.deleteRubric(rubric).getOrNone() }
        return "$rubric $evaluations"
    }

    private fun TeacherAtDevice.editText(rubric: Rubric): Rubric? {
        val text = choices.pick(rubric.descriptors.sortedBy { "${it.criterionId}~${it.levelKey}" }) ?: return null
        val changed = rubric.descriptors.map { if (it == text) it.copy(text = choices.newId("Text")) else it }
        return rubric.copy(descriptors = changed.toPersistentList())
    }
}
