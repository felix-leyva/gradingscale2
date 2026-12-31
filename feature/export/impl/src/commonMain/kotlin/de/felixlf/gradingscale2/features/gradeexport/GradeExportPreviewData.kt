package de.felixlf.gradingscale2.features.gradeexport

import de.felixlf.gradingscale2.entities.features.export.EvaluationGrades
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.features.export.GradedCriterion
import de.felixlf.gradingscale2.entities.features.export.SheetTable
import de.felixlf.gradingscale2.entities.features.export.StudentGrades
import de.felixlf.gradingscale2.entities.features.gradeexport.ClassExportItem
import de.felixlf.gradingscale2.entities.features.gradeexport.ClassExportStep
import de.felixlf.gradingscale2.entities.features.gradeexport.ClassExportUIState
import de.felixlf.gradingscale2.entities.features.gradeexport.EvaluationExportUIState
import de.felixlf.gradingscale2.entities.features.gradeexport.EvaluationTable
import de.felixlf.gradingscale2.entities.features.gradeexport.TableExportError
import de.felixlf.gradingscale2.entities.features.gradeexport.TableTexts
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList

/** The class and the evaluation of the boards. */
internal object GradeExportPreviewData {
    val texts = TableTexts(student = "Student", percent = "%", grade = "Grade", grades = "grades")

    private val grades = EvaluationGrades(
        evaluationId = "e",
        evaluationName = "Spanish oral exam",
        className = "9b",
        criteria = listOf("Range", "Word choice", "Accents", "Conjugation", "Sentence structure", "Execution")
            .map { GradedCriterion(name = it, mainName = null) }
            .toImmutableList(),
        students = persistentListOf(
            student("Anna Becker", persistentListOf("2", "1", "2", "3", "2", "1"), 0.877, "2"),
            student("Emre Yilmaz", persistentListOf("3", "3", "2", "3", "3", "2"), 0.764, "3"),
            student("Jonas Weber", persistentListOf(null, null, null, null, null, null)),
            student("Lena Hoffmann", persistentListOf("1", "2", "2", "1", "2", "1"), 0.91, "2"),
            student("Mia Koch", persistentListOf("2", null, null, null, null, null)),
            student("Paul Schneider", persistentListOf("4", "3", "4", "4", "3", "4"), 0.58, "4"),
        ),
        gradeScale = GradeScale(
            id = "de",
            gradeScaleName = "German grades 1–6",
            totalPoints = 100.0,
            grades = listOf("1" to 0.92, "2" to 0.81, "3" to 0.67, "4" to 0.5, "5" to 0.3, "6" to 0.0)
                .map { (name, start) -> Grade(namedGrade = name, percentage = start, nameOfScale = "de", uuid = name) }
                .toPersistentList(),
        ),
    )

    private fun student(name: String, levels: ImmutableList<String?>, percentage: Double? = null, grade: String? = null) =
        StudentGrades(RosterStudent(Student(id = name, name = name)), levels, percentage, grade)

    val evaluation = EvaluationExportUIState(grades = grades)
    val evaluationWithoutCriteria = evaluation.copy(showsCriteria = false)
    val evaluationNotSaved = evaluation.copy(
        error = TableExportError.NotSaved(ExportSaveResult.Stopped(ExportSaveStop.NoSpace, isOlderFileIncomplete = true)),
    )
    val evaluationNotRead = EvaluationExportUIState(hasReadFailed = true)
    val table: SheetTable = EvaluationTable.of(
        grades,
        showsCriteria = true,
        texts = texts,
        rounding = CalculationStrategies.defaultRounding,
    )

    private val names = listOf(
        "Spanish oral exam" to "Oral exam", "Vocabulary test 1" to "Vocabulary", "Reading comprehension" to "Reading",
        "Grammar test 1" to "Grammar", "Essay: my town" to "Essay", "Listening test 1" to "Listening",
        "Oral presentation" to "Presentation", "Vocabulary test 2" to "Vocabulary", "Grammar test 2" to "Grammar",
        "Listening test 2" to "Listening", "Project: a trip to Spain" to "Project", "Final essay" to null,
    )

    val chooseEvaluations = ClassExportUIState(
        className = "9b",
        evaluations = names.mapIndexed { index, (name, rubric) ->
            ClassExportItem(
                evaluationId = "e$index",
                name = name,
                rubricName = rubric,
                doneCount = if (rubric == null) null else (12 - index).coerceAtMost(6),
                studentCount = 6,
                isSelected = index < 8,
            )
        }.toImmutableList(),
        isLoading = false,
    )
    val nothingChosen = chooseEvaluations.copy(
        evaluations = chooseEvaluations.evaluations.map { it.copy(isSelected = false) }.toImmutableList(),
    )
    val deliverClass = chooseEvaluations.copy(step = ClassExportStep.Deliver, hasGrades = true)
    val classNotRead = deliverClass.copy(hasGrades = false, hasReadFailed = true)
    val classNotSaved = deliverClass.copy(error = TableExportError.NotSaved(ExportSaveResult.Stopped(ExportSaveStop.NoPermission)))
}
