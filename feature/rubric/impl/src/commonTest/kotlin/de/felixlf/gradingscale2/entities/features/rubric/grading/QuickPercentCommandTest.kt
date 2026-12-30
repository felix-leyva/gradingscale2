package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.rubric.QuickPercent
import kotlin.test.Test
import kotlin.test.assertEquals

class QuickPercentCommandTest {
    private fun commands(selected: QuickPercent?) = QuickPercent.entries.map { quickPercentCommand("conj", selected, tapped = it) }

    private val setFull = GradeStudentCommand.SetQuickPercent("conj", QuickPercent.Full)
    private val setZero = GradeStudentCommand.SetQuickPercent("conj", QuickPercent.Zero)
    private val clear = GradeStudentCommand.ClearGrade("conj")

    @Test
    fun noneSelected_setsTheTappedOne() = assertEquals(listOf(setFull, setZero), commands(selected = null))

    @Test
    fun selectedOne_isRemoved_theOtherReplacesIt() {
        assertEquals(listOf(clear, setZero), commands(selected = QuickPercent.Full))
        assertEquals(listOf(setFull, clear), commands(selected = QuickPercent.Zero))
    }
}
