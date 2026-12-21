package de.felixlf.gradingscale2.features.classes.addstudents

import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsDraft
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsState
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsStateBuilder
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsTab
import de.felixlf.gradingscale2.entities.features.classes.addstudents.CandidateItem
import de.felixlf.gradingscale2.entities.features.classes.addstudents.PasteRowItem
import de.felixlf.gradingscale2.entities.features.classes.addstudents.StudentClassesLine
import de.felixlf.gradingscale2.entities.models.rubric.ClassRef
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import de.felixlf.gradingscale2.entities.usecases.classes.ClassSummary
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList

/**
 * The canvas fixture (boards 54, 55, 62, 63, 68): 14 students; 9b (open, 6), 9a (7), Spanish club (5) and the archived
 * "8b · 2025/26". The states run through the real builders, so previews and renders show what the app would.
 */
internal object AddStudentsPreviewData {
    const val BOARD_PASTE = "Nina Hartmann\nOle Peters\nSofia Wolf\nJonas Weber"

    private val roster = listOf(
        Student("anna", "Anna Becker"),
        Student("clara", "Clara Neumann"),
        Student("david", "David Fischer"),
        Student("ella", "Ella Wagner"),
        Student("emre", "Emre Yilmaz"),
        Student("finn", "Finn Schulz"),
        Student("hannah", "Hannah Braun"),
        Student("jonas", "Jonas Weber"),
        Student("lena", "Lena Hoffmann"),
        Student("luca", "Luca Richter"),
        Student("mia", "Mia Koch"),
        Student("paul", "Paul Schneider"),
        Student("sofia", "Sofia Wolf"),
        Student("tim", "Tim Krüger"),
    )

    private fun schoolClass(id: String, name: String, vararg ids: String, archived: Boolean = false) =
        SchoolClass(id, name, archived = archived, studentIds = ids.toList().toPersistentList())

    private val nineB = schoolClass("9b", "9b", "anna", "emre", "jonas", "lena", "mia", "paul")
    private val nineA = schoolClass("9a", "9a", "clara", "david", "ella", "finn", "hannah", "luca", "sofia")
    private val club = schoolClass("club", "Spanish club", "anna", "clara", "lena", "sofia", "tim")
    private val eightB = schoolClass("8b", "8b · 2025/26", "emre", "mia", archived = true)
    private val schoolClasses = listOf(eightB, nineA, nineB, club)

    /** Only in the "no members" state, so the board states keep the canvas filters. */
    private val tenB = schoolClass("10b", "10b")

    private fun studentsOf(classes: List<SchoolClass>): ImmutableList<StudentWithClasses> = roster.map { student ->
        val refs = classes.filter { student.id in it.studentIds }.sortedBy { it.name }.map { ClassRef(it.id, it.name, it.archived) }
        StudentWithClasses(student, refs.toImmutableList())
    }.toImmutableList()

    private fun summaries(classes: List<SchoolClass>): ImmutableList<ClassSummary> = classes.sortedBy { it.name }.map { schoolClass ->
        ClassSummary(schoolClass, roster.filter { it.id in schoolClass.studentIds }.toImmutableList(), evaluationCount = 0)
    }.toImmutableList()

    private fun state(draft: AddStudentsDraft, open: SchoolClass = nineB, extraClasses: List<SchoolClass> = emptyList()): AddStudentsState {
        val classes = (if (open in schoolClasses) schoolClasses else schoolClasses + open) + extraClasses
        return checkNotNull(AddStudentsStateBuilder.of(open, studentsOf(classes), summaries(classes), open.name, draft.copy(isOpen = true)))
    }

    /** 14 more active classes ("10a" … "7b"), so the desktop class list must scroll. */
    private val manyExtraClasses = listOf("10a", "10c", "10d", "5a", "5b", "5c", "6a", "6b", "6c", "6d", "7a", "7b", "7c", "7d")
        .mapIndexed { index, name -> schoolClass("x$index", name, "clara", "david", if (index % 2 == 0) "ella" else "finn") }

    private val pickedSofiaTim = persistentSetOf("sofia", "tim")

    /** Boards 54 / 62 / 68: Nina + Ole new, Sofia existing, Jonas skipped; "Add 3 students". */
    val board54 = state(AddStudentsDraft(pasteText = BOARD_PASTE))
    val emptyPaste = state(AddStudentsDraft())

    /** Sofia marked "Different person?": a new student with the same name, "Same person" offered. */
    val overridden = state(AddStudentsDraft(pasteText = BOARD_PASTE, differentPersonRows = persistentMapOf(2 to "Sofia Wolf")))
    val failed = board54.copy(hasFailed = true)

    /** 28 names: the desktop field is taller than the window leaves, so its hint must still show under it. */
    val longPaste = state(
        AddStudentsDraft(
            pasteText = (BOARD_PASTE.lines() + (1..24).map { "New Student ${it.toString().padStart(2, '0')}" }).joinToString("\n"),
        ),
    )

    /** The write is running: the button is disabled and the text fields are read-only. */
    val adding = board54.copy(isAdding = true)

    /** Board 55: All classes, Sofia + Tim picked; "Add 2 students". */
    val board55 = state(AddStudentsDraft(tab = AddStudentsTab.OtherClasses, pickedIds = pickedSofiaTim))

    /** Board 63: Spanish club with the select-all row, Clara unchecked, Sofia + Tim checked. */
    val board63 = state(AddStudentsDraft(tab = AddStudentsTab.OtherClasses, filterClassId = "club", pickedIds = pickedSofiaTim))
    val noMatch = state(AddStudentsDraft(tab = AddStudentsTab.OtherClasses, query = "Max"))
    val addingOther = board63.copy(isAdding = true)
    val everyoneIn = state(AddStudentsDraft(tab = AddStudentsTab.OtherClasses, filterClassId = "8b"))

    /** 17 other classes with Spanish club chosen: it sits below the fold of the desktop class list. */
    val manyClasses = state(
        AddStudentsDraft(tab = AddStudentsTab.OtherClasses, filterClassId = "club", pickedIds = pickedSofiaTim),
        extraClasses = manyExtraClasses,
    )

    /** An empty class: no hidden-members note. */
    val noMembers = state(AddStudentsDraft(tab = AddStudentsTab.OtherClasses), open = tenB)

    /** New, New with a namesake, Existing, Skipped. */
    val allRowStatuses: ImmutableList<PasteRowItem> = persistentListOf(
        board54.paste.rows[0],
        overridden.paste.rows[2],
        board54.paste.rows[2],
        board54.paste.rows[3],
    )

    /** Selected and unselected for each classes line. */
    val allCandidates: ImmutableList<CandidateItem> = persistentListOf(
        CandidateItem("sofia", "Sofia Wolf", StudentClassesLine.Active(persistentListOf("9a", "Spanish club")), isSelected = true),
        CandidateItem("clara", "Clara Neumann", StudentClassesLine.Active(persistentListOf("9a", "Spanish club")), isSelected = false),
        CandidateItem("max", "Max Schwarz", StudentClassesLine.OnlyArchived(persistentListOf("8b · 2025/26")), isSelected = true),
        CandidateItem(
            "ole",
            "Ole Peters",
            StudentClassesLine.OnlyArchived(persistentListOf("8b · 2025/26", "7a · 2024/25")),
            isSelected = false,
        ),
        CandidateItem("nina", "Nina Lang", StudentClassesLine.None, isSelected = true),
        CandidateItem("tim", "Tim Krüger", StudentClassesLine.None, isSelected = false),
    )
}
