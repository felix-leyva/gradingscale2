package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.CaptureWorld
import de.felixlf.gradingscale2.entities.rubric.DeletedScaleLevels

internal object ScaleActions {
    val all = listOf(
        TeacherAction("new scale", weight = 3) { create() },
        TeacherAction("edit a grade of a scale", weight = 4) { editGrade() },
        TeacherAction("delete a scale", weight = 4) { pick("grade_scale")?.let { deleteScale(it) } },
    )

    private suspend fun TeacherAtDevice.create(): String {
        val id = choices.newId("g")
        save { scaleDao.upsertGradeScale(CaptureWorld.scale(id, "$id-1" to 0.8, "$id-2" to 0.4, "$id-3" to 0.0)) }
        return id
    }

    private suspend fun TeacherAtDevice.editGrade(): String? {
        val scaleId = pick("grade_scale") ?: return null
        val scale = world.inStore { localRows.gradeScale(scaleId).getOrNull() } ?: return null
        val grade = choices.pick(scale.grades.sortedBy { it.uuid }) ?: return null
        save { gradesDao.upsertGrade(grade.copy(namedGrade = choices.newId("Renamed"), percentage = choices.random.nextInt(100) / 100.0)) }
        return "$scaleId ${grade.uuid}"
    }

    /** As `DeleteGradeScaleUseCaseImpl` does it: first the levels go into the rubrics that have them from here. */
    suspend fun TeacherAtDevice.deleteScale(id: String): String {
        val scale = world.inStore { localRows.gradeScale(id).getOrNull() }
        val rubrics = ids("rubric").mapNotNull { rubric(it) }.mapNotNull { rubric -> scale?.let { DeletedScaleLevels.keepIn(rubric, it) } }
        rubrics.forEach { save { daos.rubricDao.upsertRubric(it) } }
        save { scaleDao.deleteGradeScale(id) }
        return "$id, levels kept in ${rubrics.map { it.id }}"
    }
}
