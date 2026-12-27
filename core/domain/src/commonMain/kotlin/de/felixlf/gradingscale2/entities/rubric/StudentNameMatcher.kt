package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.StudentWithClasses
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Pure name matching for the class screens (spec §5.3). Names compare trimmed and case-insensitively (OQ-1), so
 * "JONAS WEBER" is the stored "Jonas Weber". Pure so the paste preview can re-run on every keystroke and be tested
 * without fakes. [students] is every stored student, class members included (Skipped needs their names); namesakes are
 * taken in NameOrder, exact ties in the order of [students].
 */
object StudentNameMatcher {
    const val MAX_SUGGESTIONS: Int = 4

    private val byName: Comparator<StudentWithClasses> = compareBy(NameOrder) { it.student.name }

    /**
     * Rows in paste order. Per row: Skipped if a class member has the name; else Existing with the first stored student
     * who has the name, is not a member and is not used by an earlier row, unless the row's index is in
     * [differentPersonRows]; else New. An overridden row does not use its student, so a later row with the same name
     * can take it (OQ-2). Indices of Skipped rows or out of range are ignored.
     */
    fun matchPaste(
        text: String,
        schoolClass: SchoolClass,
        students: ImmutableList<StudentWithClasses>,
        differentPersonRows: ImmutableSet<Int>,
    ): PasteMatch {
        val names = StudentNameParser.parse(text)
        val keys = names.map(::matchKey)
        val memberKeys = members(schoolClass, students).map { matchKey(it.student.name) }.toSet()
        val namesakesByKey = nonMembers(schoolClass, students).groupBy { matchKey(it.student.name) }
        val rows = names.mapIndexed { index, name ->
            if (keys[index] in memberKeys) {
                PastedName.Skipped(index, name)
            } else {
                val namesake = namesakesByKey[keys[index]].orEmpty().getOrNull(earlierClaimingRows(index, keys, differentPersonRows))
                when {
                    index in differentPersonRows -> PastedName.New(index, name, hasSameNameStudent = namesake != null)
                    namesake != null -> PastedName.Existing(index, name, namesake)
                    else -> PastedName.New(index, name, hasSameNameStudent = false)
                }
            }
        }
        return PasteMatch(rows.toImmutableList())
    }

    /** Quick-add suggestions: non-members whose name contains the query, A–Z, at most [MAX_SUGGESTIONS]; blank → none. */
    fun suggestions(
        query: String,
        schoolClass: SchoolClass,
        students: ImmutableList<StudentWithClasses>,
    ): ImmutableList<StudentWithClasses> {
        val queryKey = matchKey(query)
        if (queryKey.isEmpty()) return persistentListOf()
        return nonMembers(schoolClass, students)
            .filter { matchKey(it.student.name).contains(queryKey) }
            .take(MAX_SUGGESTIONS)
            .toImmutableList()
    }

    /** The Enter rule (§5.3.1): a member with the exact name wins over a free namesake (OQ-4). */
    fun enterAction(
        query: String,
        schoolClass: SchoolClass,
        students: ImmutableList<StudentWithClasses>,
    ): QuickAddAction {
        val queryKey = matchKey(query)
        if (queryKey.isEmpty()) return QuickAddAction.Blank
        val member = members(schoolClass, students).firstOrNull { matchKey(it.student.name) == queryKey }
        if (member != null) return QuickAddAction.AlreadyInClass(member.student)
        val namesake = nonMembers(schoolClass, students).firstOrNull { matchKey(it.student.name) == queryKey }
        return if (namesake != null) QuickAddAction.AddExisting(namesake) else QuickAddAction.AddNew(query.trim())
    }

    /** Names with equal keys are the same name. Normalised like SchoolClassNames: Unicode-aware trim and lowercase. */
    fun matchKey(name: String): String = name.trim().lowercase()

    /** Earlier rows with the same name that take a namesake: the k-th claiming row gets the k-th namesake. */
    private fun earlierClaimingRows(index: Int, keys: List<String>, differentPersonRows: Set<Int>): Int =
        (0 until index).count { earlier -> earlier !in differentPersonRows && keys[earlier] == keys[index] }

    private fun members(schoolClass: SchoolClass, students: List<StudentWithClasses>): List<StudentWithClasses> {
        val memberIds = schoolClass.studentIds.toSet()
        return students.filter { it.student.id in memberIds }.sortedWith(byName)
    }

    private fun nonMembers(schoolClass: SchoolClass, students: List<StudentWithClasses>): List<StudentWithClasses> {
        val memberIds = schoolClass.studentIds.toSet()
        return students.filterNot { it.student.id in memberIds }.sortedWith(byName)
    }
}
