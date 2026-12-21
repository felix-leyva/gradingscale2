package de.felixlf.gradingscale2.entities.features.classes.addstudents

import de.felixlf.gradingscale2.entities.models.rubric.ClassRef
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

class StudentClassesLineBuilderTest {
    private val open = ClassRef("9b", "9b", archived = false)
    private val nineA = ClassRef("9a", "9a", archived = false)
    private val club = ClassRef("club", "Spanish club", archived = false)
    private val eightB = ClassRef("8b", "8b · 2025/26", archived = true)
    private val sevenA = ClassRef("7a", "7a · 2024/25", archived = true)

    private fun line(vararg classes: ClassRef) =
        StudentClassesLineBuilder.of(StudentWithClasses(Student("s", "Sofia Wolf"), persistentListOf(*classes)), openClassId = "9b")

    @Test
    fun studentClassesLine_openClassListedFirst_isExcluded() {
        assertEquals(StudentClassesLine.Active(persistentListOf("9a", "Spanish club")), line(open, nineA, club))
    }

    @Test
    fun studentClassesLine_archivedBeforeActive_activeNamesOnly() {
        assertEquals(StudentClassesLine.Active(persistentListOf("Spanish club")), line(eightB, club))
    }

    @Test
    fun studentClassesLine_onlyArchived_keepsEveryNameIntact() {
        assertEquals(StudentClassesLine.OnlyArchived(persistentListOf("8b · 2025/26")), line(open, eightB))
        assertEquals(StudentClassesLine.OnlyArchived(persistentListOf("8b · 2025/26", "7a · 2024/25")), line(eightB, sevenA))
    }

    @Test
    fun studentClassesLine_noClassOrOnlyTheOpenOne_none() {
        assertEquals(StudentClassesLine.None, line())
        assertEquals(StudentClassesLine.None, line(open))
    }

    @Test
    fun studentClassesLine_archivedOpenClass_neverCounts() {
        val archivedOpen = ClassRef("9b", "9b", archived = true)
        assertEquals(StudentClassesLine.None, line(archivedOpen))
    }
}
