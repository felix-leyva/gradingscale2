package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.toPersistentList

internal object ClassActions {
    val all = listOf(
        TeacherAction("add a new pupil to a class", weight = 5) { addNewPupil() },
        TeacherAction("add a known pupil to a class", weight = 5) { addKnownPupil() },
        TeacherAction("take a pupil out of a class", weight = 7) { takeOut() },
        TeacherAction("new class", weight = 2) { create() },
        TeacherAction("rename a class", weight = 3) { rename() },
        TeacherAction("archive a class", weight = 3) { archive() },
        TeacherAction("delete a class with its evaluations", weight = 3) { deleteWithEvaluations() },
        TeacherAction("delete a class without evaluations", weight = 4) { deleteUnused() },
    )

    private suspend fun TeacherAtDevice.addNewPupil(): String? {
        val classId = pick("school_class") ?: return null
        val pupil = choices.newId("s")
        save { daos.classDao.addMembers(classId, listOf(pupil), listOf(Student(pupil, "Name $pupil"))) }
        return "$classId $pupil"
    }

    private suspend fun TeacherAtDevice.addKnownPupil(): String? {
        val classId = pick("school_class") ?: return null
        val others = ids("student", "id NOT IN (SELECT student_id FROM class_student WHERE class_id = '$classId')")
        val pupil = choices.pick(others) ?: return null
        save { daos.classDao.addMembers(classId, listOf(pupil), emptyList()) }
        return "$classId $pupil"
    }

    private suspend fun TeacherAtDevice.takeOut(): String? {
        val classId = pick("school_class") ?: return null
        val members = column("SELECT student_id FROM class_student WHERE class_id = '$classId' ORDER BY student_id")
        val pupil = choices.pick(members) ?: return null
        save(LossReason.PUPIL_TAKEN_OUT) { daos.classDao.removeMembers(classId, listOf(pupil)) }
        return "$classId $pupil"
    }

    private suspend fun TeacherAtDevice.create(): String {
        val classId = choices.newId("k")
        val members = ids("student").filter { choices.isChance(oneIn = 3) }
        save { daos.classDao.upsertClass(SchoolClass(classId, "Class $classId", studentIds = members.toPersistentList())) }
        return "$classId $members"
    }

    private suspend fun TeacherAtDevice.rename(): String? {
        val classId = pick("school_class") ?: return null
        save { daos.classDao.renameClass(classId, choices.newId("Renamed")) }
        return classId
    }

    private suspend fun TeacherAtDevice.archive(): String? {
        val classId = pick("school_class") ?: return null
        val isArchived = classId in ids("school_class", "archived = 1")
        save { daos.classDao.setClassArchived(classId, !isArchived) }
        return "$classId ${!isArchived}"
    }

    private suspend fun TeacherAtDevice.deleteWithEvaluations(): String? {
        val classId = pick("school_class") ?: return null
        val evaluations = ids("evaluation", "class_id = '$classId'")
        evaluations.forEach { save { daos.evaluationDao.deleteEvaluation(it) } }
        save { daos.classDao.deleteClass(classId) }
        return "$classId $evaluations"
    }

    private suspend fun TeacherAtDevice.deleteUnused(): String? {
        val classId = choices.pick(ids("school_class", "id NOT IN (SELECT class_id FROM evaluation)")) ?: return null
        save { daos.classDao.deleteClass(classId) }
        return classId
    }
}
