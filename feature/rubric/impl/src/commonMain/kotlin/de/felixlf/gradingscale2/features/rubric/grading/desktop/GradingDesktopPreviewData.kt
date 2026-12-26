package de.felixlf.gradingscale2.features.rubric.grading.desktop

import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingGrid
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingGridCell
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingGridRow
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingResults
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingSaveStatus
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.features.rubric.grading.GradingPreviewData
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList

/**
 * Desktop states of the board's class 9b, all through the real GradeStudentUIStateBuilder and RubricCalculator (via
 * GradingPreviewData): German (board 06), swapped, and the shipped 16-grade KMK scale with board 08's descriptor
 * mapping (Sentence structure blank from 5 down), where Anna's Grammar is graded 13 (1-) at 89.5 % (OQ-0).
 */
internal object GradingDesktopPreviewData {
    private val kmkNames = listOf(
        "15 (1+)", "14 (1)", "13 (1-)", "12 (2+)", "11 (2)", "10 (2-)", "9 (3+)", "8 (3)",
        "7 (3-)", "6 (4+)", "5 (4)", "4 (4-)", "3 (5+)", "2 (5)", "1 (5-)", "0 (6)",
    )
    private val kmkStarts = listOf(0.95, 0.9, 0.85, 0.8, 0.75, 0.7, 0.65, 0.6, 0.55, 0.5, 0.45, 0.4, 0.33, 0.27, 0.2, 0.01)

    /** Board 08's German descriptor for each KMK level (by the level's middle), as indices into the six descriptors. */
    private val kmkDescriptorIndex = listOf(0, 0, 1, 1, 2, 2, 2, 3, 3, 3, 4, 4, 4, 5, 5, 5)

    private val kmk16 = GradeScale(
        id = "kmk16",
        gradeScaleName = "KMK-Standard Oberstufe und Abiturprüfungen",
        totalPoints = 15.0,
        grades = kmkNames.zip(kmkStarts) { name, start ->
            Grade(namedGrade = name, percentage = start, idOfGradeScale = "kmk16", nameOfScale = "kmk16", uuid = "kmk16-$name")
        }.toPersistentList(),
    )

    private val kmkRubric = GradingPreviewData.rubric.copy(
        gradeScaleId = "kmk16",
        descriptors = GradingPreviewData.descriptorTexts.flatMap { (criterionId, texts) ->
            kmkNames.zip(kmkDescriptorIndex) { name, index -> Descriptor("r1", criterionId, "kmk16-$name", texts[index]) }
        }.toPersistentList(),
    )

    /** Board grades as German level indices (0 = grade 1) → the KMK level at the same index (board 08's `sel`). */
    private val kmkGrades: List<CriterionGrade> = GradingPreviewData.grades()
        .filter { it.studentId == "s1" }
        .map { grade -> grade.copy(levelKey = "kmk16-${kmkNames[grade.levelKey.removePrefix("de-").toInt() - 1]}") }

    private fun kmkState(axesSwapped: Boolean = false) = GradingPreviewData.state(
        studentId = "s1",
        results = GradingResults.Loaded(GradingPreviewData.results(rubric = kmkRubric, scale = kmk16, grades = kmkGrades)),
        axesSwapped = axesSwapped,
    )

    val anna: GradeStudentUIState = GradingPreviewData.anna
    val annaSwapped: GradeStudentUIState = GradingPreviewData.state("s1", axesSwapped = true)
    val annaKmk: GradeStudentUIState = kmkState()
    val annaKmkSwapped: GradeStudentUIState = kmkState(axesSwapped = true)
    val lena: GradeStudentUIState = GradingPreviewData.lena
    val paul: GradeStudentUIState = GradingPreviewData.paul
    val damaged: GradeStudentUIState = GradingPreviewData.damaged
    val annaSaving: GradeStudentUIState = anna.copy(saveStatus = GradingSaveStatus.Saving)
    val annaNotSaved: GradeStudentUIState = anna.copy(saveStatus = GradingSaveStatus.Failed)
    val singleStudent: GradeStudentUIState = anna.copy(position = 1, students = anna.students.take(1).toImmutableList())
    val longNames: GradeStudentUIState = anna.copy(
        evaluationName = "Spanish oral exam — end of term, second attempt",
        studentName = "Maximilian Alexander von Hohenstein-Liebenfels",
        rubricName = "Oral exam, year 9 (revised for the new curriculum)",
    )

    /** Results unknown for everyone not yet started: the menu header falls back to "6 students". */
    val unknownStatuses: GradeStudentUIState = anna.copy(
        students = anna.students.map { it.copy(status = it.status.takeUnless { status -> status is StudentGradingStatus.NotStarted }) }
            .toImmutableList(),
    )

    val germanGrid: GradingGrid = checkNotNull(anna.grid)
    val swappedGrid: GradingGrid = checkNotNull(annaSwapped.grid)
    val kmkGrid: GradingGrid = checkNotNull(annaKmk.grid)
    val kmkSwappedGrid: GradingGrid = checkNotNull(annaKmkSwapped.grid)
    val customGrid: GradingGrid = checkNotNull(GradingPreviewData.customLevels.grid)
    val lenaGrid: GradingGrid = checkNotNull(lena.grid)

    fun cellOf(grid: GradingGrid, criterionId: String, levelKey: String): GradingGridCell = grid.rows
        .filterIsInstance<GradingGridRow.Cells>()
        .flatMap { it.cells }
        .first { it.criterionId == criterionId && it.levelKey == levelKey }
}
