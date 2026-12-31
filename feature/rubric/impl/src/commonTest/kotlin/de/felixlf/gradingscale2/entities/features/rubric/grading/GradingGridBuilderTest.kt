package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.ANNA
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.JONAS
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.LENA
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.PAUL
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.grade
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.QuickPercent
import de.felixlf.gradingscale2.entities.rubric.RubricCalculator
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GradingGridBuilderTest {
    /** The real path: results → GradeStudentUIStateBuilder items → grid (the builder runs GradingGridBuilder itself). */
    private fun grid(
        studentId: String = ANNA,
        results: EvaluationResults = GradingTestFixtures.results(),
        axesSwapped: Boolean = false,
    ): GradingGrid {
        val input = GradingStateInput(
            stored = StoredEvaluation.Found(results.evaluation),
            results = GradingResults.Loaded(results),
            studentId = studentId,
            sheet = null,
            autoAdvance = true,
            pending = persistentListOf(),
            rounding = CalculationStrategies.defaultRounding,
            axesSwapped = axesSwapped,
        )
        val state = GradeStudentUIStateBuilder.build(input)
        val built = GradingGridBuilder.build(state.criteria, axesSwapped)
        assertEquals(built, state.grid)
        return checkNotNull(built)
    }

    private val GradingGrid.cellRows get() = rows.filterIsInstance<GradingGridRow.Cells>()
    private val GradingGrid.groups get() = rows.filterIsInstance<GradingGridRow.Group>()

    private fun GradingGrid.row(key: String) = cellRows.first { it.key == key }
    private fun GradingGrid.group(key: String) = groups.first { it.key == key }
    private fun GradingGrid.leafHeader(key: String) = assertIs<GradingGridHeader.Leaf>(row(key).header)
    private fun GradingGrid.selectedKeys() = cellRows.map { row -> row.cells.filter { it.isSelected }.map { it.levelKey } }

    /** Swapped: the cell in level row [levelKey] under leaf column [criterionId]. */
    private fun GradingGrid.swappedCell(levelKey: String, criterionId: String): GradingGridCell {
        val columnIndex = columns.indexOfFirst { it.key == criterionId }
        return row(levelKey).cells[columnIndex]
    }

    @Test
    fun build_criteriaInRows_boardAnna() {
        val grid = grid()
        assertFalse(grid.axesSwapped)
        assertFalse(grid.isManyColumns)
        val levels = grid.columns.map { assertIs<GradingGridHeader.Level>(it) }
        assertEquals(listOf("de-1", "de-2", "de-3", "de-4", "de-5", "de-6"), levels.map { it.key })
        assertEquals(listOf("1", "2", "3", "4", "5", "6"), levels.map { it.badgeText })
        assertTrue(levels.all { it.fullName == null })
        assertEquals(listOf(92, 81, 67, 50, 30, 0), levels.map { it.startPercent })
        assertEquals(listOf(100, 91, 80, 66, 49, 29), levels.map { it.endPercent })

        // Execution is graded directly: no group row before it (not every main gets a header).
        assertEquals(
            listOf("vocab", "range", "wordchoice", "grammar", "accents", "conj", "structure", "exec"),
            grid.rows.map { it.key },
        )
        assertEquals(listOf(true, false, false, true, false, false, false, false), grid.rows.map { it is GradingGridRow.Group })

        assertEquals(GradingGridRow.Group("vocab", "Vocabulary", "30", 2, 2, "90", "2"), grid.group("vocab"))
        assertEquals(GradingGridRow.Group("grammar", "Grammar", "40", 3, 3, "79.75", "3"), grid.group("grammar"))
        assertEquals(GradingGridHeader.Leaf("range", "Range", "Vocabulary", "60", "18", canClear = true), grid.leafHeader("range"))
        assertEquals(
            GradingGridHeader.Leaf("structure", "Sentence structure", "Grammar", "25", "10", canClear = true),
            grid.leafHeader("structure"),
        )
        assertEquals(GradingGridHeader.Leaf("exec", "Execution", null, null, "30", canClear = true), grid.leafHeader("exec"))

        assertEquals(
            listOf(listOf("de-2"), listOf("de-1"), listOf("de-2"), listOf("de-3"), listOf("de-2"), listOf("de-1")),
            grid.selectedKeys(),
        )
        val range = grid.row("range").cells
        assertFalse(range[0].isSelected)
        assertEquals(listOf("range/de-1", "range/de-2"), range.take(2).map { it.key })
        assertTrue(grid.cellRows.all { row -> row.cells.all { it.criterionId == row.key } })
        assertEquals("Broad vocabulary, few gaps", range[1].text)

        val structure = grid.row("structure").cells
        assertEquals(listOf(false, false, true, true, true, true), structure.map { it.isFallback })
        assertTrue(structure.all { it.isGradeLevel && it.enteredPercentText == null })
        assertEquals("5", structure[4].text)
    }

    @Test
    fun build_partialAndNothingGraded() {
        val lena = grid(LENA)
        assertEquals(GradingGridRow.Group("grammar", "Grammar", "40", 1, 3, null, null), lena.group("grammar"))
        // 0.9199999999999999 is grade 1 only thanks to THRESHOLD_EPSILON.
        assertEquals(GradingGridRow.Group("vocab", "Vocabulary", "30", 2, 2, "92", "1"), lena.group("vocab"))
        assertEquals(listOf(null, "88", null, null, null, null), lena.row("accents").cells.map { it.enteredPercentText })
        assertEquals(listOf(false, true, false, false, false, false), lena.row("accents").cells.map { it.isSelected })
        assertEquals(
            listOf(true, true, true, false, false, false),
            lena.cellRows.map { assertIs<GradingGridHeader.Leaf>(it.header).canClear },
        )

        val paul = grid(PAUL)
        assertTrue(paul.cellRows.none { assertIs<GradingGridHeader.Leaf>(it.header).canClear })
        assertTrue(paul.cellRows.none { row -> row.cells.any { it.isSelected } })
        assertEquals(listOf(0 to 2, 0 to 3), paul.groups.map { it.gradedCount to it.totalCount })
        assertTrue(paul.groups.all { it.subtotalPercentText == null && it.subtotalGradeName == null })
    }

    @Test
    fun build_swapped_transposesCells() {
        val grid = grid(axesSwapped = true)
        assertTrue(grid.axesSwapped)
        assertFalse(grid.isManyColumns)
        val leaves = grid.columns.map { assertIs<GradingGridHeader.Leaf>(it) }
        assertEquals(GradingTestFixtures.leafIds, leaves.map { it.key })
        assertEquals(listOf("Vocabulary", "Vocabulary", "Grammar", "Grammar", "Grammar", null), leaves.map { it.parentName })
        assertEquals(listOf("18", "12", "10", "20", "10", "30"), leaves.map { it.shareText })
        assertTrue(grid.groups.isEmpty())
        assertEquals(listOf("de-1", "de-2", "de-3", "de-4", "de-5", "de-6"), grid.rows.map { it.key })
        assertTrue(grid.cellRows.all { it.header is GradingGridHeader.Level })
        assertEquals("1", assertIs<GradingGridHeader.Level>(grid.row("de-1").header).badgeText)

        assertTrue(grid.swappedCell("de-3", "conj").isSelected)
        assertFalse(grid.swappedCell("de-2", "conj").isSelected)
        assertFalse(grid.swappedCell("de-3", "accents").isSelected)
        assertEquals("conj/de-3", grid.swappedCell("de-3", "conj").key)
        assertTrue(grid.cellRows.all { row -> row.cells.map { it.criterionId } == GradingTestFixtures.leafIds })
        assertTrue(grid.cellRows.all { row -> row.cells.all { it.levelKey == row.key } })
    }

    @Test
    fun build_swapped_offDiagonal_jonas() {
        val grid = grid(JONAS, axesSwapped = true)
        assertTrue(grid.swappedCell("de-4", "accents").isSelected)
        assertTrue(grid.swappedCell("de-4", "structure").isSelected)
        assertTrue(grid.swappedCell("de-2", "exec").isSelected)
        assertFalse(grid.swappedCell("de-3", "accents").isSelected)
        assertFalse(grid.swappedCell("de-2", "structure").isSelected)
        val selectedPerColumn = grid.columns.indices.map { column -> grid.cellRows.count { it.cells[column].isSelected } }
        assertEquals(List(6) { 1 }, selectedPerColumn)
    }

    @Test
    fun build_kmk16_manyColumns_andCalculatorGrade() {
        val kmkRubric = GradingTestFixtures.rubric.copy(gradeScaleId = "kmk16", descriptors = persistentListOf())
        // Board 08's selections: the German indices 1,0,1,2,1,0 on the KMK levels.
        val grades = GradingTestFixtures.leafIds.zip(listOf(1, 0, 1, 2, 1, 0)) { leafId, index ->
            grade(ANNA, leafId, "kmk16-${GradingTestFixtures.kmk16Names[index]}")
        }
        val results = GradingTestFixtures.results(grades, kmkRubric, GradingTestFixtures.kmk16)
        val grid = grid(results = results)
        assertEquals(16, grid.columns.size)
        assertTrue(grid.isManyColumns)
        assertEquals(GradingGridHeader.Level("kmk16-15 (1+)", "15", "15 (1+)", 95, 100), grid.columns.first())
        assertEquals(GradingGridHeader.Level("kmk16-0 (6)", "0", "0 (6)", 0, 19), grid.columns.last())

        val calculated = RubricCalculator.calculate(kmkRubric, GradingTestFixtures.kmk16, results.resultForStudent(ANNA)!!.grades)
        // The board rounds 89.5 to 90 before grading (grade 14); the calculator grades the unrounded value.
        assertEquals("13 (1-)", calculated.mainCriteria[1].subtotalGrade?.namedGrade)
        assertEquals(GradingGridRow.Group("grammar", "Grammar", "40", 3, 3, "89.5", "13 (1-)"), grid.group("grammar"))
        assertEquals(GradingGridRow.Group("vocab", "Vocabulary", "30", 2, 2, "94.2", "14 (1)"), grid.group("vocab"))
        assertTrue(grid.row("structure").cells.all { it.isFallback && it.isGradeLevel })

        val swapped = grid(results = results, axesSwapped = true)
        assertEquals(6, swapped.columns.size)
        assertFalse(swapped.isManyColumns)
        assertEquals(16, swapped.rows.size)
    }

    @Test
    fun isManyColumns_boundary() {
        assertFalse(customGrid(levelCount = 7).isManyColumns)
        assertEquals(7, customGrid(levelCount = 7).columns.size)
        assertTrue(customGrid(levelCount = 8).isManyColumns)
        assertEquals(8, customGrid(levelCount = 8).columns.size)
    }

    private fun customGrid(levelCount: Int): GradingGrid {
        val levels = (0 until levelCount).map { index ->
            CustomLevel("L$index", "Level $index", (levelCount - 1 - index) / 10.0)
        }.toPersistentList()
        val rubric = GradingTestFixtures.rubric.copy(levelMode = LevelMode.Custom(levels), descriptors = persistentListOf())
        return grid(PAUL, GradingTestFixtures.results(emptyList(), rubric))
    }

    @Test
    fun build_customLevels_andNoLeaves() {
        val grades = listOf(grade(LENA, "exec", "L1"), grade(LENA, "range", "L3"))
        val grid = grid(LENA, GradingTestFixtures.results(grades, GradingTestFixtures.customRubric))
        assertEquals(GradingGridHeader.Level("L1", "1", "Excellent", 81, 100), grid.columns.first())
        assertEquals(
            listOf("Excellent", "Good", "Satisfactory", "Needs work"),
            grid.columns.map { (it as GradingGridHeader.Level).fullName },
        )
        val exec = grid.row("exec").cells
        assertEquals(listOf(false, true, true, true), exec.map { it.isFallback })
        assertTrue(exec.none { it.isGradeLevel })
        assertEquals("Good", exec[1].text)
        assertTrue(exec[0].isSelected)

        assertNull(GradingGridBuilder.build(persistentListOf(), axesSwapped = false))
        assertNull(GradingGridBuilder.build(persistentListOf(), axesSwapped = true))
    }

    @Test
    fun build_directNestedDirect_oneGroupOnly() {
        val rubric = Rubric(
            id = "r2",
            name = "Mixed",
            gradeScaleId = "de",
            criteria = persistentListOf(
                Criterion("a", "A", 0.3),
                Criterion("b", "B", 0.4, persistentListOf(Criterion("b1", "B1", 0.5), Criterion("b2", "B2", 0.5))),
                Criterion("c", "C", 0.3),
            ),
        )
        val grid = grid(PAUL, GradingTestFixtures.results(emptyList(), rubric))
        assertEquals(listOf("a", "b", "b1", "b2", "c"), grid.rows.map { it.key })
        assertEquals(listOf(false, true, false, false, false), grid.rows.map { it is GradingGridRow.Group })
        assertEquals(listOf("B", "B"), listOf("b1", "b2").map { grid.leafHeader(it).parentName })
        assertNull(grid.leafHeader("c").parentName)
    }

    @Test
    fun build_staleLevelKey_isUngraded() {
        val grades: List<CriterionGrade> = GradingTestFixtures.annaGrades.map { grade ->
            if (grade.criterionId == "range") grade.copy(levelKey = "deleted-level") else grade
        }
        val grid = grid(results = GradingTestFixtures.results(grades))
        assertTrue(grid.row("range").cells.none { it.isSelected })
        assertFalse(grid.leafHeader("range").canClear)
        assertEquals(GradingGridRow.Group("vocab", "Vocabulary", "30", 1, 2, null, null), grid.group("vocab"))
        assertEquals(
            listOf(emptyList(), listOf("de-1"), listOf("de-2"), listOf("de-3"), listOf("de-2"), listOf("de-1")),
            grid.selectedKeys(),
        )
        assertTrue(grid.leafHeader("wordchoice").canClear)
    }

    @Test
    fun build_quickPercent_isInTheLeafHeader_inBothOrientations() {
        val results = GradingTestFixtures.results(
            GradingTestFixtures.lenaGrades + grade(LENA, "conj", "de-1", exact = 1.0) + grade(LENA, "exec", "de-6", exact = 0.0),
        )
        val expected = listOf(null, null, null, QuickPercent.Full, null, QuickPercent.Zero)

        val grid = grid(LENA, results)
        assertEquals(expected, GradingTestFixtures.leafIds.map { grid.leafHeader(it).quickPercent })
        assertEquals("100", grid.row("conj").cells.first { it.isSelected }.enteredPercentText)

        val swapped = grid(LENA, results, axesSwapped = true)
        assertEquals(expected, swapped.columns.map { assertIs<GradingGridHeader.Leaf>(it).quickPercent })
    }

    @Test
    fun build_damagedGrade_leafHeaderOffersClearAndGroupCountsIt() {
        val grades = GradingTestFixtures.boardGrades + grade(LENA, "conj", "de-2", exact = 1.5)

        val grid = grid(studentId = LENA, results = GradingTestFixtures.results(grades))

        assertTrue(grid.leafHeader("conj").isDamaged)
        assertTrue(grid.leafHeader("conj").canClear)
        assertFalse(grid.leafHeader("structure").isDamaged)
        assertFalse(grid.leafHeader("structure").canClear)
        assertFalse(grid.leafHeader("accents").isDamaged)
        assertEquals(0, grid.group("vocab").damagedCount)
        assertEquals(1, grid.group("grammar").damagedCount)
        assertEquals(emptyList(), grid.row("conj").cells.filter { it.isSelected })
    }
}
