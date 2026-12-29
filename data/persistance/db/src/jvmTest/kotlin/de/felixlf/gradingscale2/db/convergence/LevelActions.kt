package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.convergence.RubricEdits.editAnyRubric
import de.felixlf.gradingscale2.db.convergence.RubricEdits.withTextsOn
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

/** Which levels a rubric has. Its texts move along, or they would lie on levels that do not exist. */
internal object LevelActions {
    val all = listOf(
        TeacherAction("change the level mode of a rubric", weight = 5) { editAnyRubric { changeMode(it) } },
        TeacherAction("change the own levels of a rubric", weight = 5) { editAnyRubric { changeLevels(it) } },
        TeacherAction("give a rubric another scale", weight = 5) { editAnyRubric { changeScale(it) } },
    )

    private suspend fun TeacherAtDevice.changeMode(rubric: Rubric): Rubric? = when (rubric.levelMode) {
        is LevelMode.Custom -> gradeIds(rubric.gradeScaleId).takeIf { it.isNotEmpty() }
            ?.let { rubric.withTextsOn(it).copy(levelMode = LevelMode.OnePerGrade) }
        LevelMode.OnePerGrade -> {
            val levels = persistentListOf(newLevel(start = 0.5), newLevel(start = 0.0))
            rubric.withTextsOn(levels.map { it.id }).copy(levelMode = LevelMode.Custom(levels), deletedScaleLevels = persistentListOf())
        }
    }

    /** A new best one, or a new name for one. */
    private fun TeacherAtDevice.changeLevels(rubric: Rubric): Rubric? {
        val levels = (rubric.levelMode as? LevelMode.Custom)?.levels ?: return null
        val changed = if (levels.size < MOST_LEVELS && choices.random.nextBoolean()) {
            listOf(newLevel(start = (1.0 + levels.first().startPercent) / 2)) + levels
        } else {
            val renamed = levels.minBy { it.id }
            levels.map { if (it == renamed) it.copy(name = choices.newId("Level")) else it }
        }
        return rubric.copy(levelMode = LevelMode.Custom(changed.toPersistentList()))
    }

    private suspend fun TeacherAtDevice.changeScale(rubric: Rubric): Rubric? {
        val scale = choices.pick(ids("grade_scale") - rubric.gradeScaleId) ?: return null
        val moved = if (rubric.levelMode == LevelMode.OnePerGrade) rubric.withTextsOn(gradeIds(scale)) else rubric
        return moved.copy(gradeScaleId = scale, deletedScaleLevels = persistentListOf())
    }

    private fun TeacherAtDevice.newLevel(start: Double) = choices.newId("l").let { CustomLevel(it, "Level $it", start) }

    private const val MOST_LEVELS = 5
}
