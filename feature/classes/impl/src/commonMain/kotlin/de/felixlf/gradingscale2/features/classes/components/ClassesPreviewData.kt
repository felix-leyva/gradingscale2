package de.felixlf.gradingscale2.features.classes.components

import de.felixlf.gradingscale2.entities.features.classes.common.CopySourceOption
import de.felixlf.gradingscale2.entities.features.classes.common.NameSaveStatus
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassEvaluationItem
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassMemberItem
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.entities.features.classes.detail.QuickAddHint
import de.felixlf.gradingscale2.entities.features.classes.detail.QuickAddState
import de.felixlf.gradingscale2.entities.features.classes.detail.SuggestionItem
import de.felixlf.gradingscale2.entities.features.classes.list.ClassCardItem
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesSelection
import de.felixlf.gradingscale2.entities.features.classes.list.ClassesUIState
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

/** The canvas fixture (boards 50–69): 9a, 9b, Spanish club, archived "8b · 2025/26", 14 students. Previews only. */
internal object ClassesPreviewData {
    val copySources = persistentListOf(
        CopySourceOption(classId = "9a", name = "9a", studentCount = 7, isArchived = false),
        CopySourceOption(classId = "9b", name = "9b", studentCount = 6, isArchived = false),
        CopySourceOption(classId = "club", name = "Spanish club", studentCount = 5, isArchived = false),
        CopySourceOption(classId = "8b", name = "8b · 2025/26", studentCount = 6, isArchived = true),
    )

    val classes = ClassesUIState(
        isLoading = false,
        activeClasses = persistentListOf(
            ClassCardItem(
                "9a",
                "9a",
                7,
                1,
                "Clara Neumann, David Fischer, Ella Wagner, Finn Schulz, Hannah Braun, Luca Richter, Sofia Wolf",
                false,
            ),
            ClassCardItem("9b", "9b", 6, 2, "Anna Becker, Emre Yilmaz, Jonas Weber, Lena Hoffmann, Mia Koch, Paul Schneider", false),
            ClassCardItem("club", "Spanish club", 5, 0, "Anna Becker, Clara Neumann, Lena Hoffmann, Sofia Wolf, Tim Krüger", false),
        ),
        archivedClasses = persistentListOf(
            ClassCardItem(
                "8b",
                "8b · 2025/26",
                6,
                1,
                "Anna Becker, Emre Yilmaz, Jonas Weber, Lena Hoffmann, Mia Koch, Paul Schneider",
                true,
            ),
        ),
        studentCount = 14,
        selection = ClassesSelection.Class("9b"),
        copySources = copySources,
    )

    val classesWithBlankName = classes.copy(
        activeClasses = (classes.activeClasses + ClassCardItem("blank", "", 0, 0, "", false)).toPersistentList(),
    )

    val noClasses = ClassesUIState(isLoading = false)

    private val members = persistentListOf(
        ClassMemberItem("anna", "Anna Becker", "AB", "Spanish club"),
        ClassMemberItem("emre", "Emre Yilmaz", "EY", null),
        ClassMemberItem("jonas", "Jonas Weber", "JW", null),
        ClassMemberItem("lena", "Lena Hoffmann", "LH", "Spanish club"),
        ClassMemberItem("mia", "Mia Koch", "MK", null),
        ClassMemberItem("paul", "Paul Schneider", "PS", null),
    )

    val classNineB = ClassUIState(
        isLoading = false,
        classId = "9b",
        name = "9b",
        saveStatus = NameSaveStatus.Saved,
        members = members,
        evaluations = persistentListOf(
            ClassEvaluationItem("e1", "Spanish oral exam", "Oral exam, year 9", completedCount = 4, rosterCount = 6),
            ClassEvaluationItem("e2", "Vocabulary test", "Vocabulary, year 9", completedCount = 0, rosterCount = 6),
        ),
        copySources = copySources,
    )

    /** Board 53: "So" typed, Sofia Wolf suggested, Enter adds a new student. */
    val quickAddSo = classNineB.copy(
        quickAdd = QuickAddState(
            query = "So",
            suggestions = persistentListOf(SuggestionItem("sofia", "Sofia Wolf", "SW", "9a · Spanish club")),
            hint = QuickAddHint.AddsNew,
        ),
    )

    val quickAddAlreadyIn = classNineB.copy(
        quickAdd = QuickAddState(query = "jonas weber", suggestions = persistentListOf(), hint = QuickAddHint.AlreadyInClass("9b")),
    )

    /** Board 56: Mia Koch removed. */
    val miaRemoved = classNineB.copy(members = members.filterNot { it.studentId == "mia" }.toPersistentList())

    val unusedClass = classNineB.copy(classId = "club", name = "Spanish club", evaluations = persistentListOf())

    val noMembers = unusedClass.copy(classId = "10b", name = "10b", members = persistentListOf())

    val blankName = classNineB.copy(name = "", saveStatus = NameSaveStatus.Pending)

    val archived = classNineB.copy(classId = "8b", name = "8b · 2025/26", isArchived = true)

    val missing = ClassUIState(isLoading = false, isMissing = true, classId = "gone")
}
