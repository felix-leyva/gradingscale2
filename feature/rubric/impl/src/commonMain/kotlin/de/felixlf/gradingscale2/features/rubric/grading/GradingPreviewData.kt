package de.felixlf.gradingscale2.features.rubric.grading

import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIStateBuilder
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingResults
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingSaveStatus
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingSheet
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingStateInput
import de.felixlf.gradingscale2.entities.features.rubric.grading.StoredEvaluation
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
import de.felixlf.gradingscale2.entities.rubric.QuickPercent
import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import de.felixlf.gradingscale2.entities.usecases.rubric.StudentEvaluationResult
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList

/**
 * The board's class 9b (Oral exam, German grades 1–6) for previews, built through the real GradeStudentUIStateBuilder
 * and RubricCalculator so every preview shows calculator numbers: Lena 3 of 6 (91 % · 2), Anna final (87.7 % · 2).
 */
internal object GradingPreviewData {
    val german = GradeScale(
        id = "de",
        gradeScaleName = "German grades 1–6",
        totalPoints = 100.0,
        grades = listOf("1" to 0.92, "2" to 0.81, "3" to 0.67, "4" to 0.5, "5" to 0.3, "6" to 0.0).map { (name, start) ->
            Grade(namedGrade = name, percentage = start, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-$name")
        }.toPersistentList(),
    )

    private val kmk = GradeScale(
        id = "kmk",
        gradeScaleName = "KMK",
        totalPoints = 15.0,
        grades = listOf("15 (1+)" to 0.95, "14 (1)" to 0.9, "11 (2)" to 0.75, "8 (3)" to 0.6, "5 (4)" to 0.45, "0 (6)" to 0.0)
            .map { (name, start) ->
                Grade(namedGrade = name, percentage = start, idOfGradeScale = "kmk", nameOfScale = "kmk", uuid = "kmk-$name")
            }
            .toPersistentList(),
    )

    /** The board's descriptors per leaf, best first; GradingDesktopPreviewData maps them onto the 16 KMK levels. */
    val descriptorTexts: Map<String, List<String>> = mapOf(
        "range" to listOf(
            "Wide, precise, topic-specific vocabulary",
            "Broad vocabulary, few gaps",
            "Adequate vocabulary, some repetition",
            "Basic vocabulary, noticeable gaps",
            "Very limited, frequent word searching",
            "Vocabulary insufficient to communicate",
        ),
        "wordchoice" to listOf(
            "Words always used correctly",
            "Rare wrong word choices",
            "Some wrong choices, meaning clear",
            "Frequent wrong choices, meaning mostly clear",
            "Wrong choices often obscure meaning",
            "Meaning cannot be understood",
        ),
        "accents" to listOf(
            "No accent errors",
            "Some slight errors",
            "Several errors, none change meaning",
            "Many errors, a few change meaning",
            "Accents mostly missing or wrong",
            "Accents not used",
        ),
        "conj" to listOf(
            "All tenses and persons correct",
            "Slips in irregular verbs only",
            "Regular forms correct, irregular often wrong",
            "Errors in regular forms too",
            "Mostly infinitives or wrong person",
            "No correct conjugated forms",
        ),
        "structure" to listOf(
            "Complex sentences, correct word order",
            "Some complex sentences, minor slips",
            "Simple sentences, mostly correct",
            "Simple sentences with frequent errors",
            "",
            "",
        ),
        "exec" to listOf(
            "Fluent, natural, task fully covered",
            "Fluent with short pauses, task covered",
            "Some hesitation, task mostly covered",
            "Halting, task partly covered",
            "Long pauses, task barely addressed",
            "Task not addressed",
        ),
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

    private val evaluation = Evaluation(
        id = "e1",
        rubricId = "r1",
        name = "Spanish oral exam",
        classId = "class-9b",
        className = "9b",
        students = listOf("Anna Becker", "Jonas Weber", "Lena Hoffmann", "Paul Schneider", "Mia Koch", "Emre Yilmaz")
            .mapIndexed { index, name -> RosterStudent(Student("s${index + 1}", name)) }
            .toPersistentList(),
    )

    val leafIds = listOf("range", "wordchoice", "accents", "conj", "structure", "exec")

    /** Board grades per student as German grade numbers in leaf order; null = not graded. */
    private val boardGrades: Map<String, List<Int?>> = mapOf(
        "s1" to listOf(2, 1, 2, 3, 2, 1),
        "s2" to listOf(3, 3, 4, 3, 4, 2),
        "s3" to listOf(1, 2, 2, null, null, null),
    )

    fun grades(): List<CriterionGrade> = boardGrades.flatMap { (studentId, numbers) ->
        leafIds.zip(numbers).mapNotNull { (criterionId, number) ->
            number?.let {
                val exact = 0.88.takeIf { studentId == "s3" && criterionId == "accents" }
                CriterionGrade("e1", studentId, criterionId, "de-$it", exact)
            }
        }
    }

    fun results(
        rubric: Rubric = this.rubric,
        scale: GradeScale = german,
        grades: List<CriterionGrade> = grades(),
        evaluation: Evaluation = this.evaluation,
    ) = EvaluationResults(
        evaluation = evaluation,
        rubric = rubric,
        gradeScale = scale,
        studentResults = evaluation.students.map { rosterStudent ->
            val student = rosterStudent.student
            val own = grades.filter { it.studentId == student.id }.toImmutableList()
            StudentEvaluationResult(student, own, RubricCalculator.calculate(rubric, scale, own))
        }.toImmutableList(),
    )

    /** Shared with GradingDesktopPreviewData, so the desktop states go through the same builder. */
    fun state(
        studentId: String,
        sheet: GradingSheet? = null,
        results: GradingResults = GradingResults.Loaded(results()),
        stored: StoredEvaluation = StoredEvaluation.Found(evaluation),
        axesSwapped: Boolean = false,
        goneLevelScales: ImmutableList<GradeScale>? = null,
    ): GradeStudentUIState = GradeStudentUIStateBuilder.build(
        GradingStateInput(
            stored,
            results,
            studentId,
            sheet,
            autoAdvance = true,
            pending = persistentListOf(),
            rounding = CalculationStrategies.defaultRounding,
            axesSwapped = axesSwapped,
            goneLevelScales = goneLevelScales,
        ),
    )

    val lena: GradeStudentUIState = state("s3")
    val anna: GradeStudentUIState = state("s1")
    val paul: GradeStudentUIState = state("s4")

    /** Lena open, who left the class like Jonas: the four members come first, then "No longer in 9b". */
    val withLeavers: GradeStudentUIState = run {
        val left = evaluation.copy(
            students = evaluation.students.map { it.copy(leftClass = it.student.id == "s2" || it.student.id == "s3") }.toPersistentList(),
        )
        state("s3", results = GradingResults.Loaded(results(evaluation = left)), stored = StoredEvaluation.Found(left))
    }
    val unavailable: GradeStudentUIState = state("s3", results = GradingResults.Unavailable)
    val studentMissing: GradeStudentUIState = state("gone")
    val noCriteria: GradeStudentUIState =
        state("s3", results = GradingResults.Loaded(results(rubric = rubric.copy(criteria = persistentListOf()))))
    val lenaSaving: GradeStudentUIState = lena.copy(saveStatus = GradingSaveStatus.Saving)
    val lenaNotSaved: GradeStudentUIState = lena.copy(saveStatus = GradingSaveStatus.Failed)

    /** Lena with stored values that cannot be read: Conjugation inside Grammar, and Execution, which is graded directly. */
    val damaged: GradeStudentUIState = state("s3", results = GradingResults.Loaded(results(grades = grades() + damagedGrades())))

    private fun damagedGrades() = listOf(
        CriterionGrade("e1", "s3", "conj", "de-2", exactPercent = 1.5),
        CriterionGrade("e1", "s3", "exec", "de-1", exactPercent = -0.5),
    )

    fun damagedLevelSheet() =
        state("s3", GradingSheet.Level("conj", ""), GradingResults.Loaded(results(grades = grades() + damagedGrades())))

    /** Anna on the KMK scale: final "15" with the full name "15 (1+)" (OQ-2). */
    val annaKmk: GradeStudentUIState = state(
        "s1",
        results = GradingResults.Loaded(
            results(
                rubric = rubric.copy(gradeScaleId = "kmk", descriptors = persistentListOf()),
                scale = kmk,
                grades = grades().map { it.copy(levelKey = "kmk-15 (1+)", exactPercent = null) },
            ),
        ),
    )

    /** Lena whose "Word choice" grade has a level that the rubric no longer has; another stored scale still names it. */
    val levelGone: GradeStudentUIState = levelGoneState()

    fun levelGoneSheet() = levelGoneState(GradingSheet.Level("wordchoice", ""))

    private fun levelGoneState(sheet: GradingSheet? = null): GradeStudentUIState {
        val removed = Grade(namedGrade = "Good +", percentage = 0.85, idOfGradeScale = "old", nameOfScale = "old", uuid = "old-good")
        val gone = grades().map {
            if (it.studentId == "s3" && it.criterionId == "wordchoice") it.copy(levelKey = removed.uuid) else it
        }
        val oldScale = GradeScale(id = "old", gradeScaleName = "Old", totalPoints = 100.0, grades = persistentListOf(removed))
        return state("s3", sheet, GradingResults.Loaded(results(grades = gone)), goneLevelScales = persistentListOf(german, oldScale))
    }

    fun levelSheet(criterionId: String, percentText: String = "") = state("s3", GradingSheet.Level(criterionId, percentText))

    /** Lena with "Accents" at exactly 100% or 0%, as one of the quick buttons stores it. */
    fun quickPercent(percent: QuickPercent, sheet: GradingSheet? = null): GradeStudentUIState {
        val levelKey = if (percent == QuickPercent.Full) "de-1" else "de-6"
        val exactGrades = grades().map {
            if (it.studentId == "s3" && it.criterionId == "accents") it.copy(levelKey = levelKey, exactPercent = percent.fraction) else it
        }
        return state("s3", sheet, GradingResults.Loaded(results(grades = exactGrades)))
    }

    fun quickPercentSheet(percent: QuickPercent) =
        quickPercent(percent, GradingSheet.Level("accents", if (percent == QuickPercent.Full) "100" else "0"))

    /** Custom levels (Levels.preset FOUR on German); Lena has Range on L1 and Execution on L2. */
    val customLevels: GradeStudentUIState = run {
        val levels = persistentListOf(
            CustomLevel("L1", "Excellent", 0.81),
            CustomLevel("L2", "Good", 0.5),
            CustomLevel("L3", "Satisfactory", 0.3),
            CustomLevel("L4", "Needs work", 0.0),
        )
        val customRubric = rubric.copy(
            levelMode = LevelMode.Custom(levels),
            descriptors = persistentListOf(Descriptor("r1", "conj", "L1", "All tenses and persons correct")),
        )
        val customGrades = listOf(CriterionGrade("e1", "s3", "range", "L1"), CriterionGrade("e1", "s3", "exec", "L2"))
        state("s3", GradingSheet.Level("conj", ""), GradingResults.Loaded(results(customRubric, german, customGrades)))
    }
}
