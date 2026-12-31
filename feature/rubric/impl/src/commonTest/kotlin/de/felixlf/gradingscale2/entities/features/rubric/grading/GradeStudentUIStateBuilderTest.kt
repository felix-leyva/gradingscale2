package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.ANNA
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.EVALUATION_ID
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.JONAS
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.LENA
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.evaluation
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.grade
import de.felixlf.gradingscale2.entities.features.rubric.students.RosterTestFixtures
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.rubric.ExactPercentInput
import de.felixlf.gradingscale2.entities.rubric.QuickPercent
import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GradeStudentUIStateBuilderTest {
    private fun build(
        studentId: String? = LENA,
        results: GradingResults = GradingResults.Loaded(GradingTestFixtures.results()),
        stored: StoredEvaluation = StoredEvaluation.Found(evaluation),
        sheet: GradingSheet? = null,
        autoAdvance: Boolean = true,
        pending: List<PendingGrade> = emptyList(),
        axesSwapped: Boolean = false,
        goneLevelScales: List<GradeScale>? = null,
        decimals: ShownDecimals = ShownDecimals.Two,
    ) = GradeStudentUIStateBuilder.build(
        GradingStateInput(
            stored,
            results,
            studentId,
            sheet,
            autoAdvance,
            pending.toImmutableList(),
            CalculationStrategies.resultRounding(CalculationSettings(decimals = decimals)),
            axesSwapped = axesSwapped,
            goneLevelScales = goneLevelScales?.toImmutableList(),
        ),
    )

    private fun loaded(grades: List<CriterionGrade>, results: EvaluationResults = GradingTestFixtures.results(grades)) =
        GradingResults.Loaded(results)

    private fun GradeStudentUIState.leaf(criterionId: String) = criteria.flatMap { it.leaves }.first { it.criterionId == criterionId }

    @Test
    fun build_lena_headerAndPosition() {
        val lena = build(autoAdvance = false)
        assertFalse(lena.isLoading)
        assertEquals("Spanish oral exam", lena.evaluationName)
        assertEquals("9b", lena.className)
        assertEquals(LENA, lena.studentId)
        assertEquals("Lena Hoffmann", lena.studentName)
        // Anna, Emre and Jonas come before her, though Emre is stored last.
        assertEquals(4, lena.position)
        assertEquals(6, lena.studentCount)
        assertEquals(2, lena.doneCount)
        assertTrue(lena.canSwitchStudent)
        assertTrue(lena.canOpenStudentSheet)
        assertTrue(lena.showsGrading)
        assertFalse(lena.autoAdvance)
        assertEquals(GradingSaveStatus.Saved, lena.saveStatus)
        assertEquals(StudentGradingStatus.InProgress(3, 6), lena.students[3].status)
    }

    @Test
    fun build_graded_leaver_counts_and_ungraded_one_only_while_open() {
        fun build(studentId: String) = build(
            studentId = studentId,
            stored = StoredEvaluation.Found(RosterTestFixtures.evaluation),
            results = GradingResults.Loaded(
                GradingTestFixtures.results(RosterTestFixtures.boardGrades, evaluation = RosterTestFixtures.evaluation),
            ),
        )

        val mia = build(RosterTestFixtures.MIA)
        assertEquals(RosterTestFixtures.listedIds, mia.students.map { it.studentId })
        assertEquals(7, mia.position)
        assertEquals(7, mia.studentCount)
        assertEquals(2, mia.doneCount)
        assertEquals("9b", mia.className, "names the block of leavers")

        val ben = build(RosterTestFixtures.BEN)
        assertEquals(RosterTestFixtures.listedIdsWithBen, ben.students.map { it.studentId })
        assertEquals("Ben Wolf", ben.studentName)
        assertEquals(6, ben.position)
        assertTrue(ben.showsGrading)
    }

    @Test
    fun build_lena_criterionCards() {
        val criteria = build().criteria
        assertEquals(listOf("vocab", "grammar", "exec"), criteria.map { it.criterionId })
        assertEquals(listOf("Vocabulary", "Grammar", "Execution"), criteria.map { it.name })
        assertEquals(listOf("30", "40", "30"), criteria.map { it.weightText })
        assertEquals(listOf(false, false, true), criteria.map { it.isGradedDirectly })
        assertEquals(listOf(true, false, false), criteria.map { it.isComplete })
        assertEquals(listOf("92", null, null), criteria.map { it.subtotalPercentText })
        assertEquals(listOf("1", null, null), criteria.map { it.subtotalGradeName })
        assertEquals(listOf(true, false, false), criteria.map { it.showsSubtotal })
        assertEquals(
            listOf(listOf("range", "wordchoice"), listOf("accents", "conj", "structure"), listOf("exec")),
            criteria.map { criterion -> criterion.leaves.map { it.criterionId } },
        )
        assertEquals(listOf("18", "12", "10", "20", "10", "30"), criteria.flatMap { c -> c.leaves.map { it.shareText } })
    }

    @Test
    fun build_directMain_neverShowsASubtotal() {
        val exec = build(ANNA).criteria.last()
        assertTrue(exec.isComplete)
        assertNull(exec.subtotalPercentText)
        assertNull(exec.subtotalGradeName)
        assertEquals("Execution", exec.leaves.single().name)
    }

    @Test
    fun build_exactLeaf_showsItsDescriptorAndValue() {
        val accents = build().leaf("accents")
        assertEquals(
            GradingLeafChoice(
                levelKey = "de-2",
                badgeText = "2",
                rampIndex = null,
                text = "Some slight errors",
                isFallback = false,
                levelName = "2",
                isGradeLevel = true,
                exactPercentText = "88",
            ),
            accents.choice,
        )
        assertEquals(listOf(false, true, false, false, false, false), accents.options.map { it.isSelected })
        assertEquals(listOf(null, "88", null, null, null, null), accents.options.map { it.enteredPercentText })
    }

    @Test
    fun build_options_followTheLevelsWithFallbacks() {
        val structure = build().leaf("structure")
        assertNull(structure.choice)
        assertEquals(listOf("1", "2", "3", "4", "5", "6"), structure.options.map { it.badgeText })
        assertEquals(listOf("de-1", "de-2", "de-3", "de-4", "de-5", "de-6"), structure.options.map { it.levelKey })
        assertEquals(listOf(false, false, true, true, true, true), structure.options.map { it.isFallback })
        assertEquals("Complex sentences, correct word order", structure.options[0].text)
        assertEquals(listOf("3", "4", "5", "6"), structure.options.drop(2).map { it.text })
        assertEquals(listOf(92, 81, 67, 50, 30, 0), structure.options.map { it.startPercent })
        assertEquals(listOf(100, 91, 80, 66, 49, 29), structure.options.map { it.endPercent })
        assertTrue(structure.options.all { it.isGradeLevel && it.rampIndex == null && !it.isSelected && it.enteredPercentText == null })
        assertEquals(listOf("1", "2", "3", "4", "5", "6"), structure.options.map { it.levelName })
    }

    @Test
    fun build_ungradedLeaf_hasNoChoice() {
        val conj = build().leaf("conj")
        assertNull(conj.choice)
        assertEquals("Conjugation", conj.name)
        assertEquals("20", conj.shareText)
    }

    @Test
    fun build_unknownLevelWithoutExact_countsAsUngraded() {
        val state = build(results = loaded(GradingTestFixtures.lenaGrades + grade(LENA, "conj", "deleted-level")))
        assertNull(state.leaf("conj").choice)
        assertTrue(state.leaf("conj").options.none { it.isSelected })
        assertEquals(3, state.result?.gradedCount)
    }

    @Test
    fun build_unknownLevelWithExact_isGradedUnderItsLookedUpLevel() {
        val state = build(results = loaded(GradingTestFixtures.lenaGrades + grade(LENA, "conj", "deleted-level", exact = 0.725)))
        val conj = state.leaf("conj")
        assertEquals("de-3", conj.choice?.levelKey)
        assertEquals("72.5", conj.choice?.exactPercentText)
        assertEquals("72.5", conj.options[2].enteredPercentText)
        assertEquals(4, state.result?.gradedCount)
    }

    @Test
    fun build_numbersEqualTheCalculator() {
        val results = GradingTestFixtures.results()
        listOf(ANNA, JONAS, LENA).forEach { studentId ->
            val grades = results.resultForStudent(studentId)!!.grades
            val calculated = RubricCalculator.calculate(GradingTestFixtures.rubric, GradingTestFixtures.german, grades)
            val state = build(studentId, GradingResults.Loaded(results))
            assertEquals(
                calculated.finalPercentage?.let {
                    CalculationStrategies.defaultRounding.percentText(it, GradingTestFixtures.german)
                },
                state.result?.percentText,
            )
            assertEquals(calculated.finalGrade?.namedGrade, state.result?.gradeName)
            assertEquals(calculated.mainCriteria.map { it.weightedContribution?.pointsText() }, state.result?.rows?.map { it.pointsText })
            assertEquals(calculated.gradedLeafCount, state.result?.gradedCount)
        }
        assertEquals("87.7", build(ANNA).result?.percentText)
        assertEquals("74.15", build(JONAS).result?.percentText)
    }

    /** The result, the subtotals and the pickers follow; what was typed and where a level starts do not. */
    @Test
    fun build_chosenDecimals_changeTheResultsOnly() {
        val grades = GradingTestFixtures.annaGrades.map { if (it.criterionId == "accents") it.copy(exactPercent = 0.725) else it }
        val perOption = ShownDecimals.entries.map { decimals -> build(ANNA, loaded(grades), decimals = decimals) }
        val (whole, one, two) = perOption

        assertEquals(listOf("86", "86.4", "86.35"), perOption.map { it.result?.percentText })
        assertEquals(perOption.map { it.result?.percentText }, perOption.map { it.students.first().percentText })
        assertEquals(listOf("76", "76.4", "76.38"), perOption.map { it.criteria[1].subtotalPercentText })
        assertEquals(1, perOption.map { state -> state.leaf("accents") }.distinct().size)
        assertEquals("72.5", whole.leaf("accents").choice?.exactPercentText)
        assertEquals("72.5", whole.leaf("accents").options.single { it.isSelected }.enteredPercentText)
        assertEquals(
            two.leaf("range").options.map {
                it.startPercent to it.endPercent
            },
            whole.leaf("range").options.map { it.startPercent to it.endPercent },
        )
        assertEquals(two.result?.rows, whole.result?.rows)
        assertEquals(two.result?.calculationPercentText, one.result?.calculationPercentText)
        assertEquals(two.result?.gradeName, whole.result?.gradeName)
    }

    @Test
    fun build_groupRowOfTheGrid_readsLikeTheCard() {
        val state = build(ANNA, decimals = ShownDecimals.Whole)
        val groups = state.grid?.rows.orEmpty().filterIsInstance<GradingGridRow.Group>()
        assertEquals(listOf("90", "80"), state.criteria.dropLast(1).map { it.subtotalPercentText })
        assertEquals(listOf("90", "80"), groups.map { it.subtotalPercentText })
    }

    @Test
    fun build_customLevels_useTheRampAndLevelNumbers() {
        val grades = listOf(grade(LENA, "exec", "L1"), grade(LENA, "range", "L3"))
        val state = build(results = loaded(grades, GradingTestFixtures.results(grades, GradingTestFixtures.customRubric)))
        val exec = state.leaf("exec")
        assertEquals(listOf("1", "2", "3", "4"), exec.options.map { it.badgeText })
        assertEquals(listOf(0, 1, 2, 3), exec.options.map { it.rampIndex })
        assertEquals(listOf("Fluent, natural, task fully covered", "Good", "Satisfactory", "Needs work"), exec.options.map { it.text })
        assertEquals(listOf(false, true, true, true), exec.options.map { it.isFallback })
        assertTrue(exec.options.none { it.isGradeLevel })
        assertEquals(listOf(81, 50, 30, 0), exec.options.map { it.startPercent })
        assertEquals(listOf(100, 80, 49, 29), exec.options.map { it.endPercent })
        assertEquals("1", exec.choice?.badgeText)
        assertEquals(0, exec.choice?.rampIndex)
        assertEquals("Excellent", exec.choice?.levelName)
        assertFalse(exec.choice?.isGradeLevel ?: true)
        assertEquals("3", state.leaf("range").choice?.badgeText)
        // L1's midpoint 0.905 is still a German 2: the calculation row shows the scale grade, not the level number.
        val execRow = state.result!!.rows.last()
        assertEquals("2", execRow.subtotalGradeName)
        assertEquals("90.5", execRow.subtotalPercentText)
    }

    @Test
    fun build_kmk_badgeAndFullName() {
        val kmkRubric = GradingTestFixtures.rubric.copy(gradeScaleId = "kmk")
        val grades = GradingTestFixtures.annaGrades.map { it.copy(levelKey = "kmk-15 (1+)") }
        val state = build(ANNA, loaded(grades, GradingTestFixtures.results(grades, kmkRubric, GradingTestFixtures.kmk)))
        assertEquals("15", state.result?.gradeBadgeText)
        assertEquals("15 (1+)", state.result?.gradeName)
        assertEquals("15", state.leaf("range").choice?.badgeText)
        assertEquals("15 (1+)", state.leaf("range").choice?.levelName)
    }

    @Test
    fun build_levelSheet_validPercentPreviewsItsLevel() {
        val sheet = build(sheet = GradingSheet.Level("conj", "72,5")).levelSheet!!
        assertEquals("conj", sheet.leaf.criterionId)
        assertEquals("72,5", sheet.percentText)
        assertEquals(ExactPercentInput.Valid(0.725), sheet.percentInput)
        assertEquals("de-3", sheet.previewOption?.levelKey)
        assertEquals("de-3", sheet.dashedLevelKey)
        assertTrue(sheet.canApply)
        assertFalse(sheet.isInvalid)
        assertFalse(sheet.canClear)
    }

    @Test
    fun build_levelSheet_previewOfTheSelectedLevel_isNotDashed() {
        val sheet = build(sheet = GradingSheet.Level("accents", "88")).levelSheet!!
        assertEquals("de-2", sheet.previewOption?.levelKey)
        assertNull(sheet.dashedLevelKey)
        assertTrue(sheet.canClear)
    }

    @Test
    fun build_levelSheet_invalidOrEmpty_hasNoPreview() {
        val invalid = build(sheet = GradingSheet.Level("conj", "101")).levelSheet!!
        assertEquals(ExactPercentInput.Invalid, invalid.percentInput)
        assertNull(invalid.previewOption)
        assertFalse(invalid.canApply)
        assertTrue(invalid.isInvalid)
        val empty = build(sheet = GradingSheet.Level("conj", "")).levelSheet!!
        assertEquals(ExactPercentInput.Empty, empty.percentInput)
        assertNull(empty.previewOption)
        assertFalse(empty.isInvalid)
    }

    /** Without a level the write would be ignored silently, so "Set" stays off. */
    @Test
    fun canApply_withoutLevel_isFalse() {
        val noLevels = GradingTestFixtures.rubric.copy(levelMode = LevelMode.Custom(persistentListOf()))
        val results = loaded(emptyList(), GradingTestFixtures.results(emptyList(), noLevels))

        val sheet = build(results = results, sheet = GradingSheet.Level("conj", "85")).levelSheet!!

        assertTrue(sheet.leaf.options.isEmpty())
        assertEquals(ExactPercentInput.Valid(0.85), sheet.percentInput)
        assertNull(sheet.previewOption)
        assertFalse(sheet.canApply)
        assertFalse(sheet.isInvalid, "the number itself is right")
    }

    @Test
    fun build_levelSheet_onlyForAnOpenLevelSheetOfALeaf() {
        assertNull(build(sheet = GradingSheet.Students).levelSheet)
        assertEquals(GradingSheet.Students, build(sheet = GradingSheet.Students).sheet)
        assertNull(build(sheet = GradingSheet.Level("vocab", "")).levelSheet)
        assertNull(build(sheet = null).levelSheet)
    }

    @Test
    fun build_saveStatus_isTheCurrentStudents() {
        val annaFailed = PendingGrade(EVALUATION_ID, GradeTarget(ANNA, "range"), grade(ANNA, "range", "de-1"), PendingGradePhase.Failed, 1)
        val lenaSaving = PendingGrade(EVALUATION_ID, GradeTarget(LENA, "conj"), grade(LENA, "conj", "de-3"), PendingGradePhase.InFlight, 2)
        assertEquals(GradingSaveStatus.Saving, build(pending = listOf(annaFailed, lenaSaving)).saveStatus)
        assertEquals(GradingSaveStatus.Failed, build(ANNA, pending = listOf(annaFailed, lenaSaving)).saveStatus)
    }

    @Test
    fun build_storedMissing_isMissingEvenWhileResultsLoad() {
        val missing = build(stored = StoredEvaluation.Missing, results = GradingResults.Loading)
        assertEquals(GradeStudentUIState(isLoading = false, isMissing = true), missing)
        assertFalse(missing.canOpenStudentSheet)
        assertFalse(missing.showsGrading)
    }

    @Test
    fun build_anythingStillLoading_isLoading() {
        assertEquals(GradeStudentUIState.Loading, build(stored = StoredEvaluation.Loading))
        assertEquals(GradeStudentUIState.Loading, build(results = GradingResults.Loading))
        assertFalse(GradeStudentUIState.Loading.showsGrading)
    }

    @Test
    fun build_resultsUnavailable_keepsTheHeaderWithoutStatuses() {
        val state = build(results = GradingResults.Unavailable)
        assertTrue(state.isUnavailable)
        assertEquals("Lena Hoffmann", state.studentName)
        assertEquals(4, state.position)
        assertTrue(state.students.all { it.status == null })
        assertNull(state.doneCount)
        assertTrue(state.criteria.isEmpty())
        assertNull(state.result)
        assertFalse(state.canSwitchStudent)
        assertFalse(state.canOpenStudentSheet)
        assertFalse(state.showsGrading)
    }

    @Test
    fun build_unknownStudent_hasNoNameNorCards() {
        val state = build(studentId = "gone")
        assertNull(state.studentName)
        assertEquals(0, state.position)
        assertTrue(state.criteria.isEmpty())
        assertNull(state.result)
        assertFalse(state.showsGrading)
        assertTrue(state.canOpenStudentSheet)
    }

    @Test
    fun build_studentMissingFromLaggingResults_isNotStarted() {
        val added = evaluation.copy(students = evaluation.students.adding(RosterStudent(Student("s9", "New"))))
        val state = build(studentId = "s9", stored = StoredEvaluation.Found(added))
        assertEquals("New", state.studentName)
        assertEquals(6, state.position, "in A–Z place, before Paul")
        assertEquals(0, state.result?.gradedCount)
        assertEquals(6, state.result?.totalCount)
        assertTrue(state.criteria.flatMap { it.leaves }.all { it.choice == null })
    }

    @Test
    fun build_rubricWithoutCriteria_showsNoGrading() {
        val empty = GradingTestFixtures.rubric.copy(criteria = persistentListOf(), descriptors = persistentListOf())
        val state = build(results = loaded(emptyList(), GradingTestFixtures.results(emptyList(), empty)))
        assertEquals("Lena Hoffmann", state.studentName)
        assertFalse(state.isUnavailable)
        assertTrue(state.criteria.isEmpty())
        assertFalse(state.showsGrading)
        assertEquals(0, state.result?.totalCount)
    }

    @Test
    fun build_singleStudent_cannotSwitch() {
        val alone = evaluation.copy(students = persistentListOf(evaluation.students[2]))
        val aloneResults = GradingTestFixtures.results(GradingTestFixtures.lenaGrades, evaluation = alone)
        val state = build(stored = StoredEvaluation.Found(alone), results = loaded(GradingTestFixtures.lenaGrades, aloneResults))
        assertEquals(1, state.position)
        assertFalse(state.canSwitchStudent)
        assertTrue(state.canOpenStudentSheet)
    }

    @Test
    fun builder_desktopFields() {
        val lena = build()
        assertEquals("Oral exam", lena.rubricName)
        assertEquals("German grades 1–6", lena.gradeScaleName)
        assertFalse(lena.axesSwapped)
        assertEquals(false, lena.grid?.axesSwapped)
        val swapped = build(axesSwapped = true)
        assertTrue(swapped.axesSwapped)
        assertEquals(true, swapped.grid?.axesSwapped)
        assertEquals(listOf(2 to 2, 1 to 3, 0 to 1), lena.criteria.map { it.gradedCount to it.totalCount })
        assertEquals(listOf("60", "40", "25", "50", "25", "30"), lena.criteria.flatMap { c -> c.leaves.map { it.weightText } })
        // The unknown student still has the subtitle parts: only the grid needs a student.
        assertEquals("Oral exam", build(studentId = "gone").rubricName)
    }

    @Test
    fun builder_gridOnlyWhileGrading() {
        val empty = GradingTestFixtures.rubric.copy(criteria = persistentListOf(), descriptors = persistentListOf())
        assertNull(build(stored = StoredEvaluation.Loading).grid)
        assertNull(build(stored = StoredEvaluation.Missing).grid)
        assertNull(build(results = GradingResults.Unavailable).grid)
        assertEquals("", build(results = GradingResults.Unavailable).rubricName)
        assertNull(build(studentId = "gone").grid)
        assertNull(build(results = loaded(emptyList(), GradingTestFixtures.results(emptyList(), empty))).grid)
        assertEquals(8, build().grid?.rows?.size)
    }

    @Test
    fun uiState_hasPhoneOnlySheet() {
        assertTrue(build(sheet = GradingSheet.Level("conj", "")).hasPhoneOnlySheet)
        assertTrue(build(sheet = GradingSheet.Calculation).hasPhoneOnlySheet)
        assertFalse(build(sheet = GradingSheet.Students).hasPhoneOnlySheet)
        assertFalse(build(sheet = null).hasPhoneOnlySheet)
    }

    @Test
    fun build_quickPercent_isTheExactValueOnly() {
        // Range and Word choice have plain levels and Accents exactly 88, all before the targets.
        val state = build(
            results = loaded(
                GradingTestFixtures.lenaGrades +
                    grade(LENA, "conj", "de-1", exact = 1.0) +
                    grade(LENA, "structure", "de-6", exact = 0.0) +
                    grade(LENA, "exec", "de-1", exact = 1.5),
            ),
        )

        assertEquals(
            listOf(null, null, null, QuickPercent.Full, QuickPercent.Zero, null),
            GradingTestFixtures.leafIds.map { state.leaf(it).quickPercent },
        )
        // The level stays selected too, with its "entered 100%".
        assertEquals(listOf("100", null, null, null, null, null), state.leaf("conj").options.map { it.enteredPercentText })
        assertEquals("de-6", state.leaf("structure").choice?.levelKey)
        assertEquals("0", state.leaf("structure").choice?.exactPercentText)
    }

    /** The lowest level starts above 0, so an exact 0 lies below all of them. */
    @Test
    fun build_quickPercentZero_onCustomLevelsThatStartAboveZero() {
        val levels = persistentListOf(CustomLevel("L1", "Good", 0.6), CustomLevel("L2", "Weak", 0.2))
        val rubric = GradingTestFixtures.rubric.copy(levelMode = LevelMode.Custom(levels), descriptors = persistentListOf())
        val grades = listOf(grade(LENA, "range", "L1"), grade(LENA, "conj", "L2", exact = 0.0))
        val state = build(results = loaded(grades, GradingTestFixtures.results(grades, rubric)))

        assertNull(state.leaf("range").quickPercent)
        assertEquals(QuickPercent.Zero, state.leaf("conj").quickPercent)
        assertEquals(listOf(false, true), state.leaf("conj").options.map { it.isSelected })
    }

    /** Conjugation inside Grammar and the directly graded Execution; Accents next to them stays readable. */
    private fun damagedGrades() = GradingTestFixtures.boardGrades +
        grade(LENA, "conj", "de-2", exact = 1.5) +
        grade(LENA, "exec", "de-1", exact = -0.5)

    @Test
    fun build_damagedGrade_leafHasNoChoiceAndCountsAsUngraded() {
        val state = build(results = loaded(damagedGrades()))

        listOf("conj", "exec").forEach { criterionId ->
            val leaf = state.leaf(criterionId)
            assertTrue(leaf.isDamaged, criterionId)
            assertNull(leaf.choice, criterionId)
            assertTrue(leaf.options.none { it.isSelected || it.enteredPercentText != null }, criterionId)
        }
        assertFalse(state.leaf("accents").isDamaged)
        assertEquals("88", state.leaf("accents").choice?.exactPercentText)
        assertEquals(listOf(0, 1, 1), state.criteria.map { it.damagedCount })
        val result = checkNotNull(state.result)
        assertEquals(listOf(0, 1, 1), result.rows.map { it.damagedCount })
        assertEquals(3, result.gradedCount)
        assertFalse(result.isFinal)
        assertEquals(
            StudentGradingStatus.Unreadable(unreadableCount = 2, gradedCount = 3, totalCount = 6),
            state.students.first { it.studentId == LENA }.status,
        )
    }

    @Test
    fun build_levelSheetOfADamagedGrade_offersClearOnly() {
        val results = loaded(damagedGrades())

        val damaged = checkNotNull(build(results = results, sheet = GradingSheet.Level("conj", "")).levelSheet)
        val ungraded = checkNotNull(build(results = results, sheet = GradingSheet.Level("structure", "")).levelSheet)

        assertTrue(damaged.canClear)
        assertFalse(damaged.canApply)
        assertFalse(ungraded.canClear)
    }

    /** Another scale with the removed grade, after a scale that does not have it. */
    private val scaleWithRemovedLevel = GradeScale(
        id = "old",
        gradeScaleName = "Old",
        totalPoints = 100.0,
        grades = persistentListOf(Grade("Good +", 0.85, "old", "Old", "old-good")),
    )
    private val storedScales = listOf(GradingTestFixtures.german, scaleWithRemovedLevel)

    /** Lena with "Range" on a level that exists, before the gone ones. */
    private fun lenaWithGone(vararg gone: Pair<String, String>): List<CriterionGrade> =
        GradingTestFixtures.lenaGrades.filterNot { grade -> gone.any { it.first == grade.criterionId } } +
            gone.map { (criterionId, levelKey) -> grade(LENA, criterionId, levelKey) }

    private fun buildGone(
        grades: List<CriterionGrade>,
        scales: List<GradeScale>? = storedScales,
        sheet: GradingSheet? = null,
        rubric: Rubric = GradingTestFixtures.rubric,
    ) = build(
        results = loaded(grades, GradingTestFixtures.results(grades, rubric = rubric)),
        goneLevelScales = scales,
        sheet = sheet,
    )

    @Test
    fun build_goneLevel_marksCardGridAndRows_andNamesTheLevel() {
        val state = buildGone(lenaWithGone("wordchoice" to "old-good"))

        val gone = state.leaf("wordchoice")
        assertTrue(gone.isLevelGone)
        assertNull(gone.choice)
        assertTrue(gone.canClear)
        assertFalse(state.leaf("range").isLevelGone)
        assertFalse(state.leaf("conj").isLevelGone)
        assertFalse(state.leaf("conj").canClear)
        assertEquals(1, state.criteria[0].levelGoneCount)
        assertEquals(0, state.criteria[1].levelGoneCount)
        assertEquals(1, state.result?.rows?.first()?.levelGoneCount)
        assertEquals(2, state.result?.gradedCount)
        val headers = state.grid?.rows.orEmpty().filterIsInstance<GradingGridRow.Cells>().map { it.header as GradingGridHeader.Leaf }
        assertEquals(listOf("wordchoice"), headers.filter { it.isLevelGone }.map { it.key })
        assertTrue(headers.first { it.key == "wordchoice" }.canClear)
        assertEquals(1, state.grid?.rows.orEmpty().filterIsInstance<GradingGridRow.Group>().first().levelGoneCount)
        assertEquals(GradingLevelGoneNote("Good +", 1), state.levelGoneNote)
    }

    @Test
    fun build_goneLevel_levelSheetCanClear() {
        val state = buildGone(lenaWithGone("wordchoice" to "old-good"), sheet = GradingSheet.Level("wordchoice", ""))

        assertEquals(true, state.levelSheet?.canClear)
    }

    @Test
    fun build_goneLevelWithoutGoneGrades_hasNoNote() {
        assertNull(buildGone(GradingTestFixtures.lenaGrades).levelGoneNote)
    }

    @Test
    fun build_goneLevel_nameFromTheCopyOfADeletedScale() {
        val rubric = GradingTestFixtures.rubric.copy(
            deletedScaleLevels = persistentListOf(CustomLevel("other", "No", 0.9), CustomLevel("old-good", "Good +", 0.5)),
        )

        val state = buildGone(lenaWithGone("wordchoice" to "old-good"), scales = listOf(GradingTestFixtures.german), rubric = rubric)

        assertEquals(GradingLevelGoneNote("Good +", 1), state.levelGoneNote)
    }

    @Test
    fun build_goneLevel_unknownOrCustomKey_hasNoName() {
        // Level ids of custom levels repeat in every rubric, so "L5" is not looked up anywhere.
        val custom = buildGone(listOf(grade(LENA, "wordchoice", "L5")), rubric = GradingTestFixtures.customRubric)

        assertEquals(GradingLevelGoneNote(levelName = null, gradeCount = 1), custom.levelGoneNote)
        assertNull(buildGone(lenaWithGone("wordchoice" to "nowhere")).levelGoneNote?.levelName)
    }

    @Test
    fun build_goneLevels_twoLevels_areNotNamed_oneLevelTwiceIs() {
        val two = buildGone(lenaWithGone("wordchoice" to "old-good", "conj" to "nowhere"))
        val twice = buildGone(lenaWithGone("wordchoice" to "old-good", "conj" to "old-good"))

        assertEquals(GradingLevelGoneNote(levelName = null, gradeCount = 2), two.levelGoneNote)
        assertEquals(GradingLevelGoneNote("Good +", gradeCount = 2), twice.levelGoneNote)
    }

    /** The release switch (#225): the grading state is the one of a student without that grade. */
    @Test
    fun build_releaseSwitchOff_goneLevelReadsAsNotGraded() {
        val gone = lenaWithGone("wordchoice" to "old-good", "conj" to "nowhere")
        val without = gone.filterNot { it.criterionId == "wordchoice" || it.criterionId == "conj" }
        val sheet = GradingSheet.Level("conj", "")

        val state = buildGone(gone, scales = null, sheet = sheet)
        val today = buildGone(without, scales = null, sheet = sheet)

        assertEquals(today.criteria, state.criteria)
        assertEquals(today.grid, state.grid)
        assertEquals(today.result, state.result)
        assertEquals(today.levelSheet, state.levelSheet)
        assertNull(state.levelGoneNote)
    }
}
