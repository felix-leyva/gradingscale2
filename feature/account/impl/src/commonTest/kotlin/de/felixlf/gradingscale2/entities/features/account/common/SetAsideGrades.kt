package de.felixlf.gradingscale2.entities.features.account.common

import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.SetAsideGrade

/** A set-aside grade with made-up names; [exactPercent] is what the teacher typed. */
internal fun setAsideGrade(
    studentId: String = "ada",
    studentName: String = "Ada",
    criterionId: String = "c1",
    criterionName: String? = "Style",
    evaluationId: String = "e1",
    evaluationName: String = "Exam",
    levelName: String? = "Good",
    percent: Double? = 0.75,
    exactPercent: Double? = null,
    levelText: String? = null,
) = SetAsideGrade(
    grade = SyncItem.CriterionGrade(evaluationId, studentId, criterionId, "l1", exactPercent),
    rubricId = "r",
    rubricName = "Oral exam",
    evaluationName = evaluationName,
    studentName = studentName,
    criterionName = criterionName,
    levelName = levelName,
    percent = percent,
    levelText = levelText,
)
