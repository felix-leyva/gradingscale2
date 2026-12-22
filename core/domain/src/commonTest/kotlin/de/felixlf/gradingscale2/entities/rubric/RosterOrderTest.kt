package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** Fixture in storage order, unsorted, with members and leavers mixed; "emre" is lower case, "Max 2" / "Max 10" numeric. */
class RosterOrderTest {

    private fun member(id: String, name: String) = RosterStudent(Student(id, name))

    private fun leaver(id: String, name: String) = RosterStudent(Student(id, name), leftClass = true)

    private val paul = member("paul", "Paul Schneider")
    private val mia = leaver("mia", "Mia Koch")
    private val emre = member("emre", "emre Yilmaz")
    private val ben = leaver("ben", "Ben Wolf")
    private val anna = member("anna", "Anna Becker")
    private val max10 = member("max10", "Max 10")
    private val max2 = member("max2", "Max 2")
    private val lena = leaver("lena", "Lena Hoffmann")
    private val roster = persistentListOf(paul, mia, emre, ben, anna, max10, max2, lena)
    private val members = listOf(anna, emre, max2, max10, paul)

    private fun order(graded: ImmutableSet<String>?, keep: String? = null) = RosterOrder.of(roster, graded, keep).toList()

    @Test
    fun members_az_then_leavers_az() {
        assertEquals(members + listOf(lena, mia), order(graded = persistentSetOf("mia", "lena")))
    }

    @Test
    fun ungraded_leaver_hidden_unless_kept_or_unknown() {
        assertEquals(members, order(graded = persistentSetOf()))
        assertEquals(members + listOf(mia), order(graded = persistentSetOf("mia")))
        assertEquals(members + listOf(ben, lena, mia), order(graded = null), "grades unknown: every row")
        assertEquals(members + listOf(ben, mia), order(graded = persistentSetOf("mia"), keep = "ben"), "open in grading")
        assertEquals(members + listOf(lena), order(graded = persistentSetOf("lena"), keep = "lena"), "kept and graded: once")
        assertEquals(members + listOf(mia), order(graded = persistentSetOf("mia", "paul", "ghost"), keep = "gone"))
    }

    @Test
    fun hidden_leaver_who_rejoins_is_back_in_their_place() {
        val rejoined = roster.set(roster.indexOf(ben), ben.copy(leftClass = false))
        assertEquals(
            listOf("anna", "ben", "emre", "max2", "max10", "paul"),
            RosterOrder.of(rejoined, persistentSetOf()).map { it.student.id },
        )
    }

    @Test
    fun umlauts_and_case_follow_NameOrder() {
        val names = listOf("Zoe", "Özil", "olaf", "Ärger", "Azur", "Arger", "Olaf")
        val sorted = RosterOrder.of(persistentListOf(*names.map { member(it, it) }.toTypedArray()), gradedStudentIds = null)
        assertEquals(listOf("Arger", "Ärger", "Azur", "Olaf", "olaf", "Özil", "Zoe"), sorted.map { it.student.name })
    }

    @Test
    fun equal_names_keep_input_order() {
        val annas = persistentListOf(leaver("l2", "Anna"), member("a2", "Anna"), leaver("l1", "Anna"), member("a1", "Anna"))
        assertEquals(listOf("a2", "a1", "l2", "l1"), RosterOrder.of(annas, gradedStudentIds = null).map { it.student.id })
    }

    @Test
    fun empty_roster_or_only_hidden_leavers_is_empty() {
        assertEquals(emptyList(), RosterOrder.of(persistentListOf(), persistentSetOf()).toList())
        assertEquals(emptyList(), RosterOrder.of(persistentListOf(ben), persistentSetOf()).toList())
    }
}
