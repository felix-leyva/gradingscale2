package de.felixlf.gradingscale2.entities.daos.rubric

import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SchoolClassStructureValidatorTest {

    private fun schoolClass(vararg studentIds: String, id: String = "class-1") =
        SchoolClass(id = id, name = "9b", studentIds = persistentListOf(*studentIds))

    @Test
    fun accepts_unique_members_empty_class_and_new_students_that_are_members() {
        assertTrue(SchoolClassStructureValidator.isValid(schoolClass()))
        assertTrue(SchoolClassStructureValidator.isValid(schoolClass("s1", "s2", "s3")))
        assertTrue(SchoolClassStructureValidator.isValid(schoolClass("s1", "s2"), listOf(Student("s2", "Ben"))))
    }

    @Test
    fun rejects_blank_class_id_blank_or_duplicate_members() {
        assertFalse(SchoolClassStructureValidator.isValid(schoolClass("s1", id = " ")))
        assertFalse(SchoolClassStructureValidator.isValid(schoolClass("s1", "")))
        assertFalse(SchoolClassStructureValidator.isValid(schoolClass("s1", "s2", "s1")))
    }

    @Test
    fun rejects_new_students_outside_the_class_blank_or_duplicated() {
        assertFalse(SchoolClassStructureValidator.isValid(schoolClass("s1"), listOf(Student("s1", "A"), Student("s9", "Z"))))
        assertFalse(SchoolClassStructureValidator.isValid(schoolClass("s1", ""), listOf(Student("", "Blank"))))
        assertFalse(SchoolClassStructureValidator.isValid(schoolClass("s1"), listOf(Student("s1", "A"), Student("s1", "A"))))
    }

    @Test
    fun has_unique_non_blank_ids_boundaries() {
        assertTrue(SchoolClassStructureValidator.hasUniqueNonBlankIds(emptyList()))
        assertTrue(SchoolClassStructureValidator.hasUniqueNonBlankIds(listOf("a", "b")))
        assertFalse(SchoolClassStructureValidator.hasUniqueNonBlankIds(listOf("a", "\t")))
        assertFalse(SchoolClassStructureValidator.hasUniqueNonBlankIds(listOf("a", "b", "a")))
    }
}
