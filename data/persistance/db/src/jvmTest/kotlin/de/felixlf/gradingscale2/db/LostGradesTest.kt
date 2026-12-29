package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.GONE
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.PENDING
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.SET_ASIDE
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.alive
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.dead
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.discardedBy
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.entry
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.known
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.setAside
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.waits
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.leaves
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.store.SetAsideGrade
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A pulled rubric without a criterion that is graded here. As in [MergeTableTest] each test names all that a pull changed. */
class LostGradesTest {
    private val essay = SyncRowSamples.rubric
    private val talk = SyncItem.Rubric(SyncRowSamples.rubric2, sortKey = 1)
    private val content = essay.rubric.criteria.first()
    private val style = essay.rubric.criteria.last()

    /** Style is no criterion any more; Ada has a clean grade on it, and Facts and Order keep theirs. */
    private val withoutStyle = essay.with(content.copy(weight = 1.0))
    private val lost = SyncItem.CriterionGrade("e1", ADA, "c2", "l2")
    private val lostOfBen = SyncItem.CriterionGrade("e1", "ben", "c2", "l1", exactPercent = 0.55)

    private val talkWithoutVoice = talk.with(Criterion("d2", "New", 1.0))

    private fun SyncItem.Rubric.with(vararg criteria: Criterion): SyncItem.Rubric {
        val leaves = criteria.toList().leaves().map { it.id }
        val descriptors = rubric.descriptors.filter { it.criterionId in leaves }.toPersistentList()
        return copy(rubric = rubric.copy(criteria = persistentListOf(*criteria), descriptors = descriptors))
    }

    private fun stored(item: SyncItem) = row(item.key) to ContentHash.of(item)

    private fun PullTestDevice.taken(rubric: SyncItem, rev: Long = 4) =
        mapOf(stored(rubric), known(rubric.key) to alive(rubric, rev), "cursor" to "${account.now}")

    private fun wasSetAside(key: RowKey, entry: String? = PENDING) =
        mapOf(row(key) to GONE, setAside(key) to SET_ASIDE) + listOfNotNull(entry?.let { entry(key) to it })

    private suspend fun PullTestDevice.pullOf(vararg items: SyncItem, more: ServerAccount.() -> Unit = {}) = changesOf {
        account.batch {
            items.forEach { put(it, rev = 4) }
            more()
        }
        assertPull()
    }

    private suspend fun PullTestDevice.setAsideGrades(): List<SetAsideGrade> = world.inStore { setAsideGrades.all() }

    private fun fields(grade: SetAsideGrade) = with(grade) {
        listOf(this.grade, rubricId, rubricName, evaluationName, studentName, criterionName, levelName, percent)
    }

    private suspend fun PullTestDevice.assertSetAside(vararg expected: List<Any?>) =
        assertEquals(expected.toList(), setAsideGrades().map(::fields))

    // Which grades, and what the server gets

    @Test
    fun a_clean_grade_the_other_device_did_not_know_is_set_aside_and_deleted_there() = syncedTest {
        val changed = pullOf(withoutStyle)
        assertEquals(taken(withoutStyle) + wasSetAside(lost.key), changed)
        assertSetAside(listOf(lost, "r1", "Essay", "Exam", "Ada", "Style", "Basic", 0.245))
        assertEquals("Plain", setAsideGrades().single().levelText, "what the teacher wrote for the level of the grade")
        assertFalse("Ada" in setAsideGrades().toString())

        assertEquals(emptyMap(), changesOf { assertPull(isNews = false) }, "and only once")
    }

    @Test
    fun an_unsent_grade_is_set_aside_with_what_the_teacher_gave_last() = listOf(false, true).forEach { isFailed ->
        syncedTest {
            val edited = lost.copy(levelKey = "l1", exactPercent = 0.6)
            edit(edited, lostOfBen)
            if (isFailed) {
                world.inStore { listOf(edited, lostOfBen).forEach { changes.settle(it.key, SyncableStatus.FAILED, "REFUSED") } }
            }
            val changed = pullOf(withoutStyle)
            val ofAda = wasSetAside(lost.key, entry = PENDING.takeIf { isFailed })
            assertEquals(taken(withoutStyle) + ofAda + wasSetAside(lostOfBen.key, entry = GONE), changed)
            assertEquals(PENDING, snapshot()[entry(lost.key)], "the server has this one")
            assertSetAside(
                listOf(lostOfBen, "r1", "Essay", "Exam", "Ben", "Style", "Good", 0.55),
                listOf(edited, "r1", "Essay", "Exam", "Ada", "Style", "Good", 0.6),
            )
        }
    }

    @Test
    fun a_grade_the_other_device_deleted_itself_is_not_set_aside() = listOf(false, true).forEach { hasIdleEntry ->
        syncedTest {
            if (hasIdleEntry) mark(lost.key)
            val changed = pullOf(withoutStyle) { delete(lost.key, rev = 4) }
            val entry = if (hasIdleEntry) mapOf(entry(lost.key) to GONE) else emptyMap()
            assertEquals(taken(withoutStyle) + entry + mapOf(row(lost.key) to GONE, known(lost.key) to dead(4)), changed)
        }
    }

    @Test
    fun an_unsent_grade_is_set_aside_although_the_other_device_deleted_it() = syncedTest {
        edit(version(lost, 9))
        val changed = pullOf(withoutStyle) { delete(lost.key, rev = 4) }
        assertEquals(taken(withoutStyle) + wasSetAside(lost.key, entry = GONE) + (known(lost.key) to dead(4)), changed)
        assertEquals(listOf(0.09), setAsideGrades().map { it.percent })
    }

    /** The list has what the teacher gave last, on whatever device. */
    @Test
    fun a_clean_grade_with_a_newer_version_on_the_server_is_set_aside_with_that_version() = listOf(false, true).forEach { hasIdleEntry ->
        syncedTest {
            if (hasIdleEntry) mark(lost.key)
            val changed = pullOf(withoutStyle, version(lost, 5))
            val ofAda = wasSetAside(lost.key, entry = PENDING.takeIf { !hasIdleEntry })
            assertEquals(taken(withoutStyle) + ofAda + (known(lost.key) to UNKNOWN_CONTENT), changed)
            assertSetAside(listOf(version(lost, 5), "r1", "Essay", "Exam", "Ada", "Style", "Basic", 0.05))
            assertEquals(emptyMap(), changesOf { assertPull(isNews = false) })
        }
    }

    @Test
    fun a_newer_version_this_app_could_not_read_counts_too() = syncedTest {
        val unknownFormat = mapOf("c" to JsonPrimitive("criterionGrades"), "s" to JsonPrimitive(2))
        account.putRaw(ServerAccount.encoded(lost.key)) { JsonObject(ServerAccount.envelope(rev = 4, time = it) + unknownFormat) }
        assertPull()
        assertEquals(waits(ParkReason.UNDECODABLE, 4), snapshot()[parked(lost.key)])
        leaveOverlap()
        val changed = pullOf(withoutStyle)
        assertEquals(taken(withoutStyle) + (row(lost.key) to GONE) - "cursor", changed)
    }

    /** Both graded the same empty cell. The list has the grade of this device, and the server's one is deleted. */
    @Test
    fun the_grade_of_this_device_wins_over_the_one_of_the_server() = syncedTest {
        edit(lostOfBen)
        val changed = pullOf(withoutStyle, version(lostOfBen, 5)) { delete(lost.key, rev = 4) }
        val ofAda = mapOf(row(lost.key) to GONE, known(lost.key) to dead(4))
        assertEquals(
            taken(withoutStyle) + ofAda + wasSetAside(lostOfBen.key) + (known(lostOfBen.key) to UNKNOWN_CONTENT) - entry(lostOfBen.key),
            changed,
        )
        assertEquals(PENDING, snapshot()[entry(lostOfBen.key)])
        assertEquals(listOf(lostOfBen), setAsideGrades().map { it.grade })
        assertEquals(emptyMap(), changesOf { assertPull(isNews = false) })
    }

    @Test
    fun a_split_criterion_takes_no_grades_any_more() = syncedTest {
        val halves = persistentListOf(Criterion("c2a", "Words", 0.5), Criterion("c2b", "Grammar", 0.5))
        val split = essay.with(content, style.copy(subCriteria = halves))
        val changed = pullOf(split)
        assertEquals(taken(split) + wasSetAside(lost.key), changed)
    }

    @Test
    fun a_grade_of_another_evaluation_of_the_rubric_goes_too() = syncedTest {
        val withoutOrder = essay.with(content.copy(subCriteria = persistentListOf(content.subCriteria.first().copy(weight = 1.0))), style)
        val ofTerm2 = key(SyncCollectionType.CriterionGrades, "e3", ADA, "c1b")
        val changed = pullOf(withoutOrder)
        assertEquals(taken(withoutOrder) + wasSetAside(ofTerm2), changed)
        assertEquals(listOf("Term 2"), setAsideGrades().map { it.evaluationName })
    }

    // Names

    @Test
    fun a_level_comes_from_the_scale_or_from_its_copy_or_is_unknown() {
        val voice = SyncItem.CriterionGrade("e2", ADA, "d1", "g1a")
        syncedTest {
            pullOf(talkWithoutVoice)
            // From 0.81 to 1.
            assertSetAside(listOf(voice, "r2", "Talk", "Talk", "Ada", "Voice", "1+", 0.905))
        }
        syncedTest {
            val copies = persistentListOf(
                CustomLevel("g0a", "Other", 0.9),
                CustomLevel("g1a", "Copied", 0.4),
                CustomLevel("g1b", "Low", 0.0),
            )
            edit(talk.copy(rubric = talk.rubric.copy(deletedScaleLevels = copies)))
            delete(SyncRowSamples.scale.key)
            world.inStore { changes.drop(talk.key) }
            pullOf(talkWithoutVoice)
            assertEquals(listOf<Pair<String?, Double?>>("Copied" to 0.645), setAsideGrades().map { it.levelName to it.percent })
        }
        syncedTest {
            delete(SyncRowSamples.scale.key)
            pullOf(talkWithoutVoice)
            assertEquals(listOf<Pair<String?, Double?>>(null to null), setAsideGrades().map { it.levelName to it.percent })
        }
    }

    @Test
    fun a_damaged_rubric_loses_no_grade_without_a_word() = syncedTest {
        world.driver.sql("UPDATE rubric SET level_mode_type = 'WRONG' WHERE id = 'r1'")
        world.inStore { changes.drop(essay.key) }
        edit(lostOfBen)
        val changed = pullOf(withoutStyle)
        assertEquals(taken(withoutStyle) + wasSetAside(lost.key) + wasSetAside(lostOfBen.key, entry = GONE), changed)
        // The names come from the server's version.
        assertSetAside(
            listOf(lostOfBen, "r1", "Essay", "Exam", "Ben", "Style", "Good", 0.55),
            listOf(lost, "r1", "Essay", "Exam", "Ada", "Style", "Basic", 0.245),
        )
    }

    @Test
    fun without_any_readable_rubric_a_grade_is_kept_without_names() = syncedTest {
        world.driver.sql("UPDATE rubric SET level_mode_type = 'WRONG' WHERE id = 'r1'")
        world.driver.sql("UPDATE sync_row SET body = NULL WHERE collection = 'rubrics'")
        world.inStore { changes.drop(essay.key) }
        pullOf(withoutStyle)
        assertSetAside(listOf(lost, "r1", null, "Exam", "Ada", null, null, null))
    }

    @Test
    fun a_damaged_percentage_is_kept_and_stops_nothing() = syncedTest {
        val damaged = lost.copy(exactPercent = Double.POSITIVE_INFINITY)
        edit(damaged)
        pullOf(withoutStyle)
        assertSetAside(listOf(damaged, "r1", "Essay", "Exam", "Ada", "Style", "Basic", null))
    }

    // Together with other changes

    @Test
    fun a_grade_set_aside_again_replaces_the_earlier_one() = syncedTest {
        edit(lostOfBen)
        pullOf(withoutStyle)
        account.put(essay, rev = 5)
        assertPull()
        edit(version(lost, 7))
        account.put(withoutStyle, rev = 6)
        assertPull()
        assertEquals(listOf(0.55, 0.07), setAsideGrades().map { it.percent })
    }

    /** As without the rubric: what is unsent goes with a notice that names the deleted row, and nobody is left to be listed. */
    @Test
    fun the_grades_of_a_pupil_or_evaluation_deleted_in_the_same_pull_go_with_it() =
        listOf(key(SyncCollectionType.Students, "ben"), SyncRowSamples.evaluation.key).forEach { owner ->
            syncedTest {
                val clean = SyncItem.CriterionGrade("e1", "ben", "c1a", "l2", exactPercent = 0.1)
                edit(lostOfBen)
                val onlyOrder = content.copy(weight = 1.0, subCriteria = persistentListOf(content.subCriteria.last().copy(weight = 1.0)))
                pullOf(essay.with(onlyOrder)) { delete(owner, rev = 4) }
                val after = snapshot()
                assertFalse(row(owner) in after)
                assertEquals(discardedBy(owner), after[entry(lostOfBen.key)], "the server never had it")
                assertEquals(PENDING, after[entry(clean.key)], "like every clean child of a deleted row")
                assertEquals(alive(clean, 3), after[known(clean.key)])
                assertFalse(setAsideGrades().any { it.grade.key in setOf(clean.key, lostOfBen.key) })
            }
        }

    @Test
    fun an_unsent_grade_that_was_deleted_with_its_pupil_names_the_pupil() = syncedTest {
        val facts = SyncItem.CriterionGrade("e1", "ben", "c1a", "l1", exactPercent = 0.2)
        val order = content.subCriteria.last().copy(weight = 1.0)
        edit(facts)
        pullOf(essay.with(content.copy(subCriteria = persistentListOf(order)), style)) {
            delete(facts.key, rev = 4)
            delete(key(SyncCollectionType.Students, "ben"), rev = 4)
        }
        assertEquals(discardedBy(key(SyncCollectionType.Students, "ben")), snapshot()[entry(facts.key)])
        // Nobody deleted Ada's grade on the same criterion
        assertEquals(setOf("deleted students~ben (Ben, null): 1 grades, 0 other", "aside rubrics~r1: [0.75]"), notices().toSet())
        assertEquals(dead(4), snapshot()[known(facts.key)])
    }

    @Test
    fun a_pupil_who_leaves_the_class_in_the_same_pull_is_listed() = syncedTest {
        edit(lostOfBen)
        pullOf(withoutStyle) { delete(key(SyncCollectionType.RosterRows, "e1", "ben"), rev = 4) }
        assertEquals(listOf(lostOfBen, lost), setAsideGrades().map { it.grade })
    }

    @Test
    fun a_grade_that_was_set_aside_goes_with_its_pupil_or_evaluation() =
        listOf(SyncRowSamples.student.key, SyncRowSamples.evaluation.key).forEach { owner ->
            syncedTest {
                val other = SyncItem.CriterionGrade("e2", "ben", "d1", "g1b")
                val bensRow = SyncItem.RosterRow("e2", "ben", position = 1, leftClass = false)
                edit(bensRow, other)
                pullOf(withoutStyle, talkWithoutVoice)
                assertTrue(lost in setAsideGrades().map { it.grade })
                account.delete(owner, rev = 4)
                assertPull()
                val left = setAsideGrades().map { it.grade }
                assertFalse(lost in left)
                assertTrue(other in left, "of Ben in the other evaluation: $left")
            }
        }

    @Test
    fun a_refused_write_leaves_grades_entries_and_list_as_they_were() {
        val writes = listOf("UPDATE rubric", "INTO sync_parked", "DELETE FROM syncable", "INTO sync_mark", "SET capture")
        writes.forEach { failing ->
            syncedTest {
                edit(lostOfBen)
                account.put(withoutStyle, rev = 4)
                val before = snapshot()
                // Only once, in the savepoint of the rubric: parking it and capture of the page have to work.
                var isInRow = false
                var hasFailed = false
                world.driver.onWrite = { _, sql ->
                    if (sql.startsWith("SAVEPOINT")) isInRow = true
                    if (isInRow && !hasFailed && failing in sql) {
                        hasFailed = true
                        error("disk full")
                    }
                }
                assertPull()
                world.driver.onWrite = { _, _ -> }
                assertTrue(hasFailed, failing)
                val waiting = mapOf(parked(essay.key) to waits(ParkReason.REFUSED, 4), "cursor" to "${account.now}")
                assertEquals(before + waiting, snapshot(), failing)

                assertPull()
                val gone = listOf(row(lost.key), row(lostOfBen.key), entry(lostOfBen.key))
                val listed = mapOf(setAside(lost.key) to SET_ASIDE, setAside(lostOfBen.key) to SET_ASIDE, entry(lost.key) to PENDING)
                assertEquals(before - gone + taken(withoutStyle) + listed, snapshot())
            }
        }
    }

    /** The worker of #115 wakes on new entries, so a pull that repairs nothing must not even use up an id. */
    @Test
    fun pulls_without_a_repair_write_nothing() = syncedTest {
        val refused = SyncItem.Rubric(SyncRowSamples.rubric1.copy(id = "r9"), sortKey = 1)
        val stray = SyncItem.CriterionGrade("e1", "ben", "c9", "l1")
        edit(lostOfBen)
        pullOf(withoutStyle, refused, stray)
        // d1 is taken by the other rubric: refused with every pull, after its lost grades were settled.
        account.put(essay.with(Criterion("d1", "Taken", 1.0)), rev = 5)
        assertPull()
        assertEquals(waits(ParkReason.REFUSED, 5), snapshot()[parked(essay.key)])
        val before = world.driver.dump()
        val lastId = world.driver.rows("SELECT * FROM sqlite_sequence")
        repeat(2) { assertPull(isNews = false) }
        assertEquals(before, world.driver.dump())
        assertEquals(lastId, world.driver.rows("SELECT * FROM sqlite_sequence"))
    }

    @Test
    fun the_teachers_own_removal_of_a_criterion_deletes_as_before() = syncedTest {
        val changed = changesOf { world.daos.rubricDao.upsertRubric(withoutStyle.rubric) }
        assertEquals(mapOf(stored(withoutStyle), row(lost.key) to GONE, entry(lost.key) to PENDING, entry(essay.key) to PENDING), changed)
    }

    // The notice: one per rubric, whichever way the grades went

    private val asideOfEssay = "aside rubrics~r1"

    @Test
    fun two_rubrics_give_two_notices() = syncedTest {
        edit(lostOfBen)
        pullOf(withoutStyle, talkWithoutVoice)
        assertEquals(setOf("$asideOfEssay: [0.55, 0.245]", "aside rubrics~r2: [0.905]"), notices().toSet())
        assertEquals(listOf("1 laptop", "2 laptop"), storedNotices())
        assertPull(isNews = false)
        assertEquals(listOf("1 laptop", "2 laptop"), storedNotices(), "the same pull again tells nothing new")
    }

    @Test
    fun a_merge_that_loses_a_grade_gives_one_too() = syncedTest {
        edit(essay.copy(rubric = essay.rubric.copy(name = "Renamed here")))
        pullOf(withoutStyle)
        val merge = "combined rubrics~r1 (Renamed here): took [Criteria], overruled []"
        assertEquals(listOf(merge, "$asideOfEssay: [0.245]"), notices(), "two notices about one rubric")
        assertEquals(listOf("1 laptop", "2 laptop"), storedNotices())
    }

    @Test
    fun a_newer_grade_of_a_criterion_that_was_removed_here_gives_one_too() = syncedTest {
        edit(withoutStyle)
        pullOf(version(lost, 8))
        assertEquals(listOf("$asideOfEssay: [0.08]"), notices())
        assertEquals(listOf("1 laptop"), storedNotices())
    }

    /** The teacher looks at the old list and has seen it; the newer grade of the same cell must not go with it. */
    @Test
    fun a_grade_set_aside_again_makes_the_notice_new() = syncedTest {
        pullOf(withoutStyle)
        assertTrue(world.notices.markSeen(setOf(1)).isSome())
        account.put(essay, rev = 5)
        assertPull()
        edit(version(lost, 7))
        account.put(withoutStyle, rev = 6)
        assertPull()
        assertEquals(listOf("2 laptop"), storedNotices())
        assertFalse((world.notices.observe().first().single() as SyncNotice.GradesSetAside).isSeen)
        assertTrue(world.notices.deleteSetAsideGrades(noticeId = 1, grades = setOf(lost.key)).isNone())
        assertEquals(listOf("$asideOfEssay: [0.07]"), notices())
    }

    /** The rubric waits for the last page, and an interrupted pull ends before it. */
    @Test
    fun a_rubric_that_waits_or_is_refused_gives_none() {
        syncedTest {
            leaveOverlap()
            account.put(withoutStyle, rev = 4)
            fillLastPage()
            pullFirstPageOnly()
            assertEquals(emptyList(), storedNotices())
            assertPull()
            assertEquals(listOf("$asideOfEssay: [0.245]"), notices())
        }
        syncedTest {
            account.put(withoutStyle, rev = 4)
            world.driver.failOn = "UPDATE rubric"
            assertPull()
            assertEquals(emptyList(), storedNotices())
            world.driver.failOn = null
            assertPull()
            assertEquals(listOf("$asideOfEssay: [0.245]"), notices())
        }
    }

    // The tombstone comes before the rubric

    /** The other device removed the criterion with its grade, but this one cannot take over the rubric yet. */
    @Test
    fun the_deletion_of_an_unsent_grade_waits_for_the_version_of_the_rubric_that_is_parked() {
        val edited = version(lost, 9)
        listOf<ServerAccount.() -> Unit>({ put(withoutStyle, rev = 4) }, { putUnreadable(essay.key, rev = 4) }).forEach { putRubric ->
            syncedTest {
                edit(edited)
                world.driver.failOn = "UPDATE rubric"
                account.batch {
                    putRubric()
                    delete(lost.key, rev = 4)
                }
                assertPull()
                assertEquals(waits(ParkReason.IN_USE, 4), snapshot()[parked(lost.key)])
                assertEquals(PENDING, snapshot()[entry(lost.key)])
                assertEquals(1, reports.size, "of the rubric only: $reports")
                val before = world.driver.dump()
                assertPull(isNews = false)
                assertEquals(before, world.driver.dump())

                world.driver.failOn = null
                account.put(withoutStyle, rev = 5)
                assertPull()
                assertEquals(listOf(edited), setAsideGrades().map { it.grade })
                assertEquals(dead(4), snapshot()[known(lost.key)])
                assertFalse(entry(lost.key) in snapshot())
                assertEquals(emptyList(), world.inStore { parkedRows.all() })
            }
        }
    }

    @Test
    fun it_ends_as_a_notice_if_the_rubric_still_has_the_criterion() = syncedTest {
        edit(version(lost, 9))
        account.batch {
            putUnreadable(essay.key, rev = 4)
            delete(lost.key, rev = 4)
        }
        assertPull()
        account.put(essay, rev = 5)
        assertPull()
        assertEquals(discardedBy(lost.key), snapshot()[entry(lost.key)])
        assertEquals(emptyList(), setAsideGrades())
    }

    /** A grade that the server has goes as always, and so does one whose pupil or evaluation goes, or whose rubric is only held. */
    @Test
    fun no_other_deletion_of_a_grade_waits_for_the_rubric() {
        syncedTest {
            account.batch {
                putUnreadable(essay.key, rev = 4)
                delete(lost.key, rev = 4)
            }
            assertPull()
            assertFalse(row(lost.key) in snapshot())
        }
        listOf(SyncRowSamples.student.key, SyncRowSamples.evaluation.key).forEach { owner ->
            syncedTest {
                edit(version(lost, 9))
                account.batch {
                    putUnreadable(essay.key, rev = 4)
                    delete(lost.key, rev = 4)
                    delete(owner, rev = 4)
                }
                assertPull()
                assertEquals(discardedBy(owner), snapshot()[entry(lost.key)])
                assertFalse(parked(lost.key) in snapshot())
            }
        }
        syncedTest {
            edit(version(lost, 9))
            account.put(version(essay, 1), rev = 4, schema = 2)
            account.delete(lost.key, rev = 4)
            assertPull()
            assertEquals(discardedBy(lost.key), snapshot()[entry(lost.key)])
        }
    }

    private fun ServerAccount.putUnreadable(key: RowKey, rev: Long) =
        putRaw(ServerAccount.encoded(key)) { JsonObject(ServerAccount.envelope(rev, time = it)) }

    // The criterion was removed here

    /** The other device graded once more before it knew. The deletion stays, and the teacher can still see that grade. */
    @Test
    fun a_newer_version_of_a_grade_that_went_with_its_criterion_here_is_listed() = syncedTest {
        edit(withoutStyle)
        val changed = pullOf(version(lost, 8))
        val expected = mapOf(
            known(lost.key) to alive(version(lost, 8), 4),
            setAside(lost.key) to SET_ASIDE,
            "cursor" to "${account.now}",
        )
        assertEquals(expected, changed)
        assertEquals(PENDING, snapshot()[entry(lost.key)])
        assertSetAside(listOf(version(lost, 8), "r1", "Essay", "Exam", "Ada", "Style", "Basic", 0.08))
        assertEquals(emptyMap(), changesOf { assertPull(isNews = false) })
    }

    /** Cleared by the teacher, or deleted with the pupil or the evaluation: that was meant for whatever grade there is. */
    @Test
    fun a_newer_version_of_a_grade_that_was_deleted_itself_is_not_listed() {
        val deletions = listOf(lost.key, SyncRowSamples.student.key, SyncRowSamples.evaluation.key)
        deletions.forEach { deleted ->
            syncedTest {
                if (deleted != lost.key) edit(withoutStyle)
                delete(deleted)
                pullOf(version(lost, 8))
                assertEquals(emptyList(), setAsideGrades(), "$deleted")
                assertEquals(PENDING, snapshot()[entry(lost.key)])
                assertEquals(alive(version(lost, 8), 4), snapshot()[known(lost.key)], "taken over, not refused: $deleted")
                assertFalse(parked(lost.key) in snapshot(), "$deleted")
            }
        }
    }

    /** The unsent grade of this device is listed first; the server's newer one of the same cell must not replace it. */
    @Test
    fun an_unsent_grade_of_this_device_stays_in_the_list_beside_a_newer_one_of_the_server() = syncedTest {
        edit(version(lost, 9))
        pullOf(withoutStyle, version(lost, 5))
        assertEquals(listOf(0.09), setAsideGrades().map { it.percent })
        assertEquals(PENDING, snapshot()[entry(lost.key)])
        assertEquals(alive(version(lost, 5), 4), snapshot()[known(lost.key)])
    }

    /**
     * Known limit: the merge keeps a criterion that was edited here, but the tombstones of the device that removed it still
     * delete the grades on it. A clean one goes without a word, an unsent one with a notice.
     */
    @Test
    fun a_criterion_that_a_merge_keeps_loses_the_grades_that_the_other_device_deleted() = syncedTest {
        val heavier = essay.with(content.copy(weight = 0.1), style.copy(weight = 0.9))
        edit(heavier, lostOfBen)
        pullOf(withoutStyle) { delete(lost.key, rev = 4) }
        val after = snapshot()
        assertEquals(ContentHash.of(heavier), after[row(essay.key)])
        assertFalse(row(lost.key) in after)
        assertFalse(entry(lost.key) in after)
        assertTrue(row(lostOfBen.key) in after, "nobody deleted this one")
        assertEquals(emptyList(), setAsideGrades())
    }

    private companion object {
        /** `sync_row` of a living row at `rev` 4 that this device is going to delete. */
        const val UNKNOWN_CONTENT = "4 alive null null"
    }
}
