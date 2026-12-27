package de.felixlf.gradingscale2.network.sync

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.persistentListOf

const val PUPIL_NAME = "Zoe Pupilname"

/** One row per collection which belong together, parents first. The student id has the `/` of migrated ids. */
object SyncContractItems {
    val scale = SyncItem.GradeScale(id = "scale", name = "Scale", totalPoints = 100.0, sortKey = 1)
    val grade = SyncItem.Grade(id = "grade", name = "A", percentage = 0.875, scaleId = "scale", sortKey = 2)
    val rubric = SyncItem.Rubric(
        Rubric(
            id = "rubric",
            name = "Oral exam",
            subject = null,
            gradeScaleId = "scale",
            levelMode = LevelMode.OnePerGrade,
            criteria = persistentListOf(Criterion("criterion", "Range", 1.0)),
            descriptors = persistentListOf(Descriptor("rubric", "criterion", "grade", "Wide")),
        ),
        sortKey = 3,
    )
    val schoolClass = SyncItem.SchoolClass(id = "class", name = "9b", archived = false, sortKey = 4)
    val student = SyncItem.Student(id = "e1/s0", name = PUPIL_NAME, sortKey = 5)
    val classMember = SyncItem.ClassMember(classId = "class", studentId = "e1/s0", position = 0)
    val evaluation = SyncItem.Evaluation(id = "evaluation", rubricId = "rubric", name = "May", classId = "class", sortKey = 6)
    val rosterRow = SyncItem.RosterRow(evaluationId = "evaluation", studentId = "e1/s0", position = 0, leftClass = false)
    val criterionGrade = SyncItem.CriterionGrade("evaluation", "e1/s0", "criterion", levelKey = "grade", exactPercent = null)

    val all: List<SyncItem> =
        listOf(scale, grade, rubric, schoolClass, student, classMember, evaluation, rosterRow, criterionGrade)

    fun students(prefix: String, count: Int): List<SyncItem.Student> =
        (1..count).map { SyncItem.Student(id = "$prefix$it", name = PUPIL_NAME, sortKey = it.toLong()) }
}
