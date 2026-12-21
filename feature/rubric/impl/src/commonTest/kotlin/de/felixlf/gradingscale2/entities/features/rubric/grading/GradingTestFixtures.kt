package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.features.rubric.students.EvaluationTestFixtures
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import de.felixlf.gradingscale2.entities.usecases.rubric.StudentEvaluationResult
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList

/**
 * The board's Oral exam (Vocabulary 0.3: Range 0.6, Word choice 0.4; Grammar 0.4: Accents 0.25, Conjugation 0.5,
 * Sentence structure 0.25 with blank descriptors for 5 and 6; Execution 0.3 graded directly) on #21's German 1–6 scale,
 * and class 9b with the board's grades: Anna 2,1,2,3,2,1 · Jonas 3,3,4,3,4,2 · Lena 1,2,2 (Accents exact 0.88).
 * Results go through the real RubricCalculator, as GetEvaluationResultsUseCase builds them.
 */
internal object GradingTestFixtures {
    const val EVALUATION_ID = "e1"
    const val ANNA = "s1"
    const val JONAS = "s2"
    const val LENA = "s3"
    const val PAUL = "s4"
    const val EMRE = "s6"

    val german: GradeScale = EvaluationTestFixtures.germanScale

    val kmk = GradeScale(
        id = "kmk",
        gradeScaleName = "KMK",
        totalPoints = 15.0,
        grades = listOf("15 (1+)" to 0.95, "14 (1)" to 0.9, "11 (2)" to 0.75, "8 (3)" to 0.6, "5 (4)" to 0.45, "0 (6)" to 0.0)
            .map { (name, start) ->
                Grade(namedGrade = name, percentage = start, idOfGradeScale = "kmk", nameOfScale = "kmk", uuid = "kmk-$name")
            }
            .toPersistentList(),
    )

    /** The shipped 16-grade KMK scale (grade_in_scale.json), with "0 (6)" at 0.01: board 08's "Points 0–15". */
    val kmk16Names = listOf(
        "15 (1+)", "14 (1)", "13 (1-)", "12 (2+)", "11 (2)", "10 (2-)", "9 (3+)", "8 (3)",
        "7 (3-)", "6 (4+)", "5 (4)", "4 (4-)", "3 (5+)", "2 (5)", "1 (5-)", "0 (6)",
    )
    val kmk16 = GradeScale(
        id = "kmk16",
        gradeScaleName = "KMK-Standard Oberstufe und Abiturprüfungen",
        totalPoints = 15.0,
        grades = kmk16Names.zip(listOf(0.95, 0.9, 0.85, 0.8, 0.75, 0.7, 0.65, 0.6, 0.55, 0.5, 0.45, 0.4, 0.33, 0.27, 0.2, 0.01))
            .map { (name, start) ->
                Grade(namedGrade = name, percentage = start, idOfGradeScale = "kmk16", nameOfScale = "kmk16", uuid = "kmk16-$name")
            }
            .toPersistentList(),
    )

    val leafIds = listOf("range", "wordchoice", "accents", "conj", "structure", "exec")

    private val descriptorTexts: Map<String, List<String>> = mapOf(
        "range" to listOf("Wide, precise, topic-specific vocabulary", "Broad vocabulary, few gaps", "", "", "", ""),
        "wordchoice" to listOf("Words always used correctly", "Rare wrong word choices", "", "", "", ""),
        "accents" to listOf("No accent errors", "Some slight errors", "Several errors, none change meaning", "", "", ""),
        "conj" to listOf(
            "All tenses and persons correct",
            "Slips in irregular verbs only",
            "Regular forms correct, irregular often wrong",
            "Errors in regular forms too",
            "Mostly infinitives or wrong person",
            "No correct conjugated forms",
        ),
        "structure" to listOf("Complex sentences, correct word order", "Some complex sentences, minor slips", "", "", "", ""),
        "exec" to listOf("Fluent, natural, task fully covered", "Fluent with short pauses, task covered", "", "", "", ""),
    )

    val rubric = Rubric(
        id = "r1",
        name = "Oral exam",
        gradeScaleId = "de",
        criteria = persistentListOf(
            Criterion(
                "vocab",
                "Vocabulary",
                0.3,
                persistentListOf(Criterion("range", "Range", 0.6), Criterion("wordchoice", "Word choice", 0.4)),
            ),
            Criterion(
                "grammar",
                "Grammar",
                0.4,
                persistentListOf(
                    Criterion("accents", "Accents", 0.25),
                    Criterion("conj", "Conjugation", 0.5),
                    Criterion("structure", "Sentence structure", 0.25),
                ),
            ),
            Criterion("exec", "Execution", 0.3),
        ),
        descriptors = descriptorTexts.flatMap { (criterionId, texts) ->
            texts.mapIndexed { index, text -> Descriptor("r1", criterionId, "de-${index + 1}", text) }
        }.toPersistentList(),
    )

    /** Levels.preset(FOUR) on the German scale. */
    val customLevels = persistentListOf(
        CustomLevel("L1", "Excellent", 0.81),
        CustomLevel("L2", "Good", 0.5),
        CustomLevel("L3", "Satisfactory", 0.3),
        CustomLevel("L4", "Needs work", 0.0),
    )
    val customRubric: Rubric = rubric.copy(
        levelMode = LevelMode.Custom(customLevels),
        descriptors = persistentListOf(Descriptor("r1", "exec", "L1", "Fluent, natural, task fully covered")),
    )

    val evaluation = Evaluation(
        id = EVALUATION_ID,
        rubricId = "r1",
        name = "Spanish oral exam",
        classId = "class-9b",
        className = "9b",
        students = listOf("Anna Becker", "Jonas Weber", "Lena Hoffmann", "Paul Schneider", "Mia Koch", "Emre Yilmaz")
            .mapIndexed { index, name -> RosterStudent(Student("s${index + 1}", name)) }
            .toPersistentList(),
    )

    fun grade(studentId: String, criterionId: String, levelKey: String, exact: Double? = null) =
        CriterionGrade(EVALUATION_ID, studentId, criterionId, levelKey, exact)

    private fun studentGrades(studentId: String, numbers: List<Int?>): List<CriterionGrade> =
        leafIds.zip(numbers).mapNotNull { (criterionId, number) -> number?.let { grade(studentId, criterionId, "de-$it") } }

    val annaGrades = studentGrades(ANNA, listOf(2, 1, 2, 3, 2, 1))
    val jonasGrades = studentGrades(JONAS, listOf(3, 3, 4, 3, 4, 2))
    val lenaGrades = studentGrades(LENA, listOf(1, 2, null, null, null, null)) + grade(LENA, "accents", "de-2", exact = 0.88)
    val boardGrades: List<CriterionGrade> = annaGrades + jonasGrades + lenaGrades

    fun results(
        grades: List<CriterionGrade> = boardGrades,
        rubric: Rubric = this.rubric,
        scale: GradeScale = german,
        evaluation: Evaluation = this.evaluation,
    ): EvaluationResults = EvaluationResults(
        evaluation = evaluation,
        rubric = rubric,
        gradeScale = scale,
        studentResults = evaluation.students.map { roster ->
            val student = roster.student
            val own = grades.filter { it.studentId == student.id && it.criterionId in rubric.leafCriterionIds }.toImmutableList()
            StudentEvaluationResult(student, own, RubricCalculator.calculate(rubric, scale, own))
        }.toImmutableList(),
    )
}
