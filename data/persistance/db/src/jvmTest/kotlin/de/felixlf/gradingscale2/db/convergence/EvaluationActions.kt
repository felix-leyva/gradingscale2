package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.entities.models.rubric.Evaluation

internal object EvaluationActions {
    val all = listOf(
        TeacherAction("new evaluation", weight = 8) { create() },
        TeacherAction("rename an evaluation", weight = 3) { rename() },
        TeacherAction("give an evaluation another rubric", weight = 4) { switchRubric() },
        TeacherAction("delete an evaluation", weight = 3) { delete() },
    )

    private suspend fun TeacherAtDevice.create(): String? {
        val classId = pick("school_class") ?: return null
        val rubric = pickUsableRubric() ?: return null
        val evaluation = choices.newId("e")
        save { daos.evaluationDao.upsertEvaluation(Evaluation(evaluation, rubric, "Exam $evaluation", classId)) }
        return "$evaluation $rubric $classId"
    }

    private suspend fun TeacherAtDevice.rename(): String? {
        val evaluation = pick("evaluation") ?: return null
        save { daos.evaluationDao.renameEvaluation(evaluation, choices.newId("Renamed")) }
        return evaluation
    }

    /** No screen of the app offers it yet; the DAO does. */
    private suspend fun TeacherAtDevice.switchRubric(): String? {
        val evaluation = pick("evaluation") ?: return null
        val stored = StoredTables.of(world).rubricOfEvaluation.getValue(evaluation)
        val rubric = pickUsableRubric(except = stored) ?: return null
        val classId = column("SELECT class_id FROM evaluation WHERE id = '$evaluation'").single()
        save(LossReason.RUBRIC_CHANGED) {
            daos.evaluationDao.upsertEvaluation(Evaluation(evaluation, rubric, choices.newId("Exam"), classId))
        }
        return "$evaluation $stored -> $rubric"
    }

    private suspend fun TeacherAtDevice.delete(): String? {
        val evaluation = pick("evaluation") ?: return null
        save { daos.evaluationDao.deleteEvaluation(evaluation) }
        return evaluation
    }

    /** As `EvaluationBlockerRule`: the app offers no rubric without levels. */
    private suspend fun TeacherAtDevice.pickUsableRubric(except: String? = null): String? =
        choices.pick((ids("rubric") - setOfNotNull(except)).filter { id -> rubric(id)?.let { levelKeys(it) }.orEmpty().isNotEmpty() })
}
