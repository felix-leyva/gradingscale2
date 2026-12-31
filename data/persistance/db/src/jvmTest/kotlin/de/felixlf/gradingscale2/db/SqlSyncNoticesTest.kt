package de.felixlf.gradingscale2.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowSamples.takeOver
import de.felixlf.gradingscale2.db.SyncWorld.Companion.syncTest
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.rubric.RubricPart
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import de.felixlf.gradingscale2.entities.sync.device.DeviceKind
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.store.DeletedWhere
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.NewNotice
import de.felixlf.gradingscale2.entities.sync.store.NoticeBody
import de.felixlf.gradingscale2.entities.sync.store.SetAsideGrade
import de.felixlf.gradingscale2.entities.sync.store.StoredNotice
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What the teacher is told about sync, on real SQLite. */
class SqlSyncNoticesTest {
    private val ada = key(SyncCollectionType.Students, ADA)
    private val ben = key(SyncCollectionType.Students, "ben")
    private val essay = key(SyncCollectionType.Rubrics, "r1")
    private val schoolClass = key(SyncCollectionType.Classes, "k1")
    private val deletedAda = NewNotice.DeletedElsewhere(ada, "Ada", evaluationName = null)
    private val classIsBack = NewNotice.ClassIsBack(schoolClass, "9b", "Exam", wasDeletedHere = true)

    private fun combined(taken: Set<RubricPart>, overruled: Set<RubricPart> = emptySet(), rubric: RowKey = essay, name: String = "Essay") =
        NewNotice.RubricCombined(rubric, name, taken.toImmutableSet(), overruled.toImmutableSet())

    private fun gradeKey(evaluationId: String, studentId: String, criterionId: String) =
        key(SyncCollectionType.CriterionGrades, evaluationId, studentId, criterionId)

    private fun setAside(
        criterionId: String,
        studentId: String = ADA,
        rubricId: String = "r1",
        percent: Double? = 0.75,
        evaluationId: String = "e1",
    ) = SetAsideGrade(
        grade = SyncItem.CriterionGrade(evaluationId, studentId, criterionId, "l1", percent),
        rubricId = rubricId,
        rubricName = "Essay",
        evaluationName = "Exam",
        studentName = "Ada",
        criterionName = "Style",
        levelName = "Good",
        percent = percent,
        levelText = null,
    )

    private suspend fun SyncWorld.put(vararg notices: NewNotice, deviceId: String? = "laptop") =
        inStore { notices.forEach { this.notices.put(it, deviceId) } }

    private suspend fun SyncWorld.putAside(vararg grades: SetAsideGrade, rubric: RowKey = essay) = inStore {
        grades.forEach { setAsideGrades.put(it) }
        notices.put(NewNotice.GradesSetAside(rubric), "laptop")
    }

    private suspend fun SyncWorld.shown(): List<SyncNotice> = notices.observe().first()

    private suspend fun SyncWorld.settle(status: SyncableStatus, code: String?, vararg keys: RowKey) = inStore {
        keys.forEach {
            changes.mark(it)
            changes.settle(it, status, code)
        }
    }

    private suspend fun SyncWorld.lose(cause: RowKey, vararg keys: RowKey) =
        settle(SyncableStatus.DISCARDED, ServerAccount.encoded(cause), *keys)

    private suspend fun SyncWorld.refuse(vararg keys: RowKey) = settle(SyncableStatus.FAILED, "REFUSED", *keys)

    private suspend fun SyncWorld.deviceEntry(id: String, name: String?, kind: String? = "computer") = driver.sql(
        "INSERT OR REPLACE INTO sync_device VALUES ('$id', ${name?.let { "'$it'" } ?: "NULL"}, ${kind?.let { "'$it'" } ?: "NULL"}, 7)",
    )

    /** Everything a screen can read, so that two lists can be compared. */
    private fun fields(notice: SyncNotice): List<Any?> = listOf(notice.subject, notice.device) + when (notice) {
        is SyncNotice.DeletedElsewhere ->
            with(notice) { listOf("deleted", id, name, evaluationName, lostGrades, otherLostChanges) }
        is SyncNotice.GradesSetAside ->
            with(notice) { listOf("aside", id, rubricName, grades.map { it.grade to it.studentName }, isSeen) }
        is SyncNotice.ClassIsBack -> with(notice) { listOf("back", id, className, evaluationName, wasDeletedHere) }
        is SyncNotice.RubricIsBack -> with(notice) { listOf("rubric back", id, rubricName, evaluationName, deleted) }
        is SyncNotice.RubricCombined -> with(notice) { listOf("combined", id, rubricName, taken, overruled) }
        is SyncNotice.LevelsGone -> with(notice) { listOf("levels", id, rubricName, gradeCount) }
        is SyncNotice.ScaleGone -> with(notice) { listOf("scale", id, rubricName, isScaleLocked) }
        is SyncNotice.NotAccepted -> with(notice) { listOf("refused", name, evaluationName, isDeletion, code) }
    }

    private suspend inline fun <reified T : SyncNotice> SyncWorld.only(): T = assertIs<T>(shown().single())

    private suspend fun SyncWorld.noticeIds(): List<String?> = driver.rows("SELECT id FROM sync_notice ORDER BY id").map { it["id"] }

    @Test
    fun every_kind_survives_a_restart_newest_first_and_refused_changes_last() = runBlocking {
        val file = Files.createTempFile("gradingscale-notices", ".db")
        fun connect() = JdbcSqliteDriver("jdbc:sqlite:$file", createJvmSqliteProperties())
        val laptop = AccountDevice("laptop", "Windows", DeviceKind.Computer, lastSeen = 7)
        try {
            SyncWorld.open(driver = connect()).use { world ->
                world.takeOver()
                world.deviceEntry("laptop", "Windows")
                world.refuse(ben, essay)
                world.put(deletedAda)
                world.lose(ada, gradeKey("e1", ADA, "c1a"), gradeKey("e1", ADA, "c2"), ada)
                world.putAside(setAside("c8"), setAside("c9"))
                world.put(classIsBack)
                world.put(combined(taken = setOf(RubricPart.Levels, RubricPart.Name), overruled = setOf(RubricPart.Criteria)))
            }
            connect().use { driver ->
                val shown = SyncWorld.reopen(driver).shown()
                assertEquals(
                    listOf(
                        listOf(
                            essay,
                            laptop,
                            "combined",
                            4L,
                            "Essay",
                            setOf(RubricPart.Name, RubricPart.Levels),
                            setOf(RubricPart.Criteria),
                        ),
                        listOf(schoolClass, laptop, "back", 3L, "9b", "Exam", true),
                        listOf(essay, laptop, "aside", 2L, "Essay", listOf("c8", "c9").map { setAside(it).grade to "Ada" }, false),
                        listOf(ada, laptop, "deleted", 1L, "Ada", null, 2, 1),
                        listOf(essay, null, "refused", "Essay", null, false, "REFUSED"),
                        listOf(ben, null, "refused", "Ben", null, false, "REFUSED"),
                    ),
                    shown.map(::fields),
                )
            }
        } finally {
            Files.deleteIfExists(file)
        }
        Unit
    }

    @Test
    fun a_new_notice_about_the_same_thing_replaces_the_old_one_and_the_old_id_does_nothing() = syncTest {
        put(NewNotice.DeletedElsewhere(ben, "Ben", null), deletedAda)
        put(NewNotice.DeletedElsewhere(ada, "Ada B.", null), deviceId = "tablet")

        assertEquals(listOf(3L to "Ada B.", 1L to "Ben"), shown().map { (it as SyncNotice.DeletedElsewhere).id to it.name })
        assertEquals("tablet", driver.value("SELECT device_id FROM sync_notice WHERE id = 3"))

        assertEquals(Some(Unit), notices.markSeen(setOf(2L, 99L)))
        assertEquals(listOf("1", "3"), noticeIds())
    }

    /** Else an OK that comes late could hide a notice that nobody has read. */
    @Test
    fun an_id_is_never_used_again() = syncTest {
        put(deletedAda)
        notices.markSeen(setOf(1L)).assertWritten()
        assertEquals(emptyList(), shown())
        put(deletedAda)
        assertEquals(2L, only<SyncNotice.DeletedElsewhere>().id)
    }

    @Test
    fun two_kinds_about_one_thing_stand_side_by_side() = syncTest {
        putAside(setAside("c9"))
        put(combined(setOf(RubricPart.Name)), NewNotice.DeletedElsewhere(essay, "Essay", null))
        assertEquals(3, shown().size)
    }

    /** The teacher has not read the first text yet. */
    @Test
    fun a_second_merge_adds_its_parts_until_the_first_is_seen() = syncTest {
        val talk = key(SyncCollectionType.Rubrics, "r2")
        put(combined(setOf(RubricPart.Descriptors), rubric = talk, name = "Talk"))
        put(combined(setOf(RubricPart.Name), setOf(RubricPart.Levels)))
        put(combined(setOf(RubricPart.Criteria), setOf(RubricPart.Subject), name = "Essay 2"))

        val both = shown().first() as SyncNotice.RubricCombined
        assertEquals(
            listOf<Any?>(3L, "Essay 2", setOf(RubricPart.Name, RubricPart.Criteria), setOf(RubricPart.Levels, RubricPart.Subject)),
            listOf(both.id, both.rubricName, both.taken, both.overruled),
        )

        notices.markSeen(setOf(both.id)).assertWritten()
        put(combined(setOf(RubricPart.Subject)))
        val next = shown().first() as SyncNotice.RubricCombined
        assertEquals(persistentSetOf(RubricPart.Subject), next.taken)
        assertEquals(persistentSetOf(), next.overruled)
    }

    /** #372: the merge is an old one that nobody has read, and the rubric was renamed since. It is found by the name of now. */
    @Test
    fun a_notice_about_a_rubric_has_its_name_of_now_and_the_old_one_only_when_it_is_gone() = syncTest {
        suspend fun namesOf() = shown().map { notice ->
            when (notice) {
                is SyncNotice.RubricCombined -> notice.rubricName
                is SyncNotice.GradesSetAside -> notice.rubricName
                else -> error("Not put here: $notice")
            }
        }
        takeOver()
        put(combined(setOf(RubricPart.Name), name = "Draft"))
        daos.rubricDao.upsertRubric(CaptureWorld.rubric1.copy(name = "Essay, year 9")).assertWritten()
        putAside(setAside("c9"))

        assertEquals(listOf<String?>("Essay, year 9", "Essay, year 9"), namesOf())
        assertEquals(setOf(RubricPart.Name), shown().filterIsInstance<SyncNotice.RubricCombined>().single().taken)

        put(combined(setOf(RubricPart.Name), rubric = key(SyncCollectionType.Rubrics, "gone"), name = "Draft"))
        assertEquals("Draft", namesOf().first())
    }

    @Test
    fun merges_with_different_devices_name_none() = syncTest {
        suspend fun device() = driver.value("SELECT device_id FROM sync_notice")
        put(combined(setOf(RubricPart.Name)), deviceId = "laptop")
        put(combined(setOf(RubricPart.Levels)), deviceId = "laptop")
        assertEquals("laptop", device())
        put(combined(setOf(RubricPart.Levels)), deviceId = "tablet")
        assertNull(device())
        put(combined(setOf(RubricPart.Levels)), deviceId = "tablet")
        assertNull(device(), "the part of the laptop is still in it")
    }

    @Test
    fun ok_removes_the_notice_with_its_lost_changes_and_nothing_else() = syncTest {
        takeOver()
        put(deletedAda, NewNotice.DeletedElsewhere(essay, "Essay", null), combined(setOf(RubricPart.Name)), classIsBack)
        lose(ada, gradeKey("e1", ADA, "c1a"))
        lose(essay, gradeKey("e1", "ben", "c1a"))
        refuse(ben)
        saveStudent("cem", "Cem")
        val data = driver.dump() - "syncable" - "sync_notice"

        assertEquals(Some(Unit), notices.markSeen(emptySet()))
        assertEquals(5, shown().size)
        assertEquals(Some(Unit), notices.markSeen(setOf(1L, 3L)))

        assertEquals(listOf("2", "4"), noticeIds())
        assertEquals(
            listOf("DISCARDED" to "rubrics~r1", "FAILED" to "REFUSED", "PENDING" to null),
            driver.rows("SELECT status, last_error FROM syncable ORDER BY id").map { it["status"] to it["last_error"] },
        )
        assertEquals(data, driver.dump() - "syncable" - "sync_notice")
    }

    @Test
    fun a_failed_ok_changes_nothing() = syncTest {
        put(deletedAda, classIsBack)
        lose(ada, ben)
        val before = driver.dump()
        driver.failOn = "DELETE FROM sync_notice"
        assertEquals(None, notices.markSeen(setOf(1L, 2L)))
        assertEquals(before, driver.dump())
    }

    @Test
    fun lost_changes_count_each_row_once_and_no_roster_rows() = syncTest {
        put(NewNotice.DeletedElsewhere(ben, "Ben", null), deletedAda)
        repeat(2) { lose(ada, gradeKey("e1", ADA, "c1a")) }
        lose(ada, key(SyncCollectionType.RosterRows, "e1", ADA), key(SyncCollectionType.ClassMembers, "k1", ADA))
        lose(essay, gradeKey("e1", ADA, "c2"))
        refuse(gradeKey("e2", ADA, "d1"))

        val (adasNotice, bensNotice) = shown().filterIsInstance<SyncNotice.DeletedElsewhere>()
        assertEquals(listOf(1, 1), listOf(adasNotice.lostGrades, adasNotice.otherLostChanges))
        assertEquals(listOf(0, 0), listOf(bensNotice.lostGrades, bensNotice.otherLostChanges))
    }

    @Test
    fun what_cannot_be_read_is_left_out() = syncTest {
        put(deletedAda, NewNotice.DeletedElsewhere(ben, "Ben", null), classIsBack, combined(setOf(RubricPart.Name)))
        driver.sql("UPDATE sync_notice SET body = '{' WHERE id = 1")
        driver.sql("UPDATE sync_notice SET body = replace(body, 'Name\"]', 'Colour\"]') WHERE id = 4")
        driver.sql("UPDATE sync_notice SET subject = 'k1' WHERE id = 3")
        assertEquals(ben, only<SyncNotice.DeletedElsewhere>().subject)

        put(combined(setOf(RubricPart.Levels)))
        assertEquals(persistentSetOf(RubricPart.Levels), (shown().first() as SyncNotice.RubricCombined).taken)
    }

    @Test
    fun a_notice_goes_with_the_savepoint_of_its_row() = syncTest {
        put(classIsBack)
        inStore {
            savepoint {
                notices.put(deletedAda, "laptop")
                error("refused")
            }
            savepoint { notices.put(NewNotice.DeletedElsewhere(key(SyncCollectionType.Students, "x".repeat(700)), "X", null), "laptop") }
        }
        only<SyncNotice.ClassIsBack>()
    }

    @Test
    fun grades_set_aside_stay_as_seen_until_a_new_one_comes() = syncTest {
        putAside(setAside("c8"), setAside("c9", rubricId = "r2"))
        notices.markSeen(setOf(1L)).assertWritten()
        val seen = only<SyncNotice.GradesSetAside>()
        assertEquals(listOf<Any?>(1L, true, listOf(setAside("c8").grade)), listOf(seen.id, seen.isSeen, seen.grades.map { it.grade }))

        putAside(setAside("c7"))
        val changed = only<SyncNotice.GradesSetAside>()
        assertEquals(listOf<Any?>(2L, false, 2), listOf(changed.id, changed.isSeen, changed.grades.size))
    }

    @Test
    fun the_name_of_the_rubric_comes_from_any_grade_that_has_it() = syncTest {
        val unnamed = with(setAside("c1")) { SetAsideGrade(grade, rubricId, null, evaluationName, studentName, null, null, null, null) }
        putAside(unnamed, setAside("c9"))
        assertEquals("Essay", only<SyncNotice.GradesSetAside>().rubricName)
    }

    @Test
    fun only_the_listed_grades_are_deleted_and_the_notice_with_the_last_one() = syncTest {
        val talk = key(SyncCollectionType.Rubrics, "r2")
        putAside(setAside("d9", rubricId = "r2"), rubric = talk)
        putAside(setAside("c8"), setAside("c9"))

        assertEquals(Some(Unit), notices.deleteSetAsideGrades(2, setOf(gradeKey("e1", ADA, "c8"), gradeKey("e1", ADA, "d9"))))
        assertEquals(
            listOf(2L to listOf("c9"), 1L to listOf("d9")),
            shown().map { (it as SyncNotice.GradesSetAside).id to it.grades.map { grade -> grade.grade.criterionId } },
        )
        assertEquals(Some(Unit), notices.deleteSetAsideGrades(2, emptySet()))
        assertEquals(2, shown().size)

        assertEquals(Some(Unit), notices.deleteSetAsideGrades(2, setOf(gradeKey("e1", ADA, "c9"))))
        assertEquals(listOf("1"), noticeIds())
        assertEquals("1", driver.value("SELECT COUNT(*) FROM sync_parked"))
    }

    /** A newer grade of the same cell comes between drawing and tapping. */
    @Test
    fun an_old_list_deletes_nothing() = syncTest {
        putAside(setAside("c8", percent = 0.2))
        val drawn = only<SyncNotice.GradesSetAside>()
        putAside(setAside("c8", percent = 0.9))
        put(classIsBack)

        assertEquals(None, notices.deleteSetAsideGrades(drawn.id, drawn.grades.map { it.grade.key }.toSet()))
        assertEquals(None, notices.deleteSetAsideGrades(3, setOf(gradeKey("e1", ADA, "c8"))), "another kind")
        assertEquals(0.9, shown().filterIsInstance<SyncNotice.GradesSetAside>().single().grades.single().percent)
    }

    private fun refused(notice: SyncNotice) = with(notice as SyncNotice.NotAccepted) { listOf(name, evaluationName, isDeletion) }

    @Test
    fun a_refused_change_has_the_names_of_now() = syncTest {
        takeOver()
        val expected = listOf(
            ada to listOf("Ada", null, false),
            schoolClass to listOf("9b", null, false),
            essay to listOf("Essay", null, false),
            key(SyncCollectionType.Evaluations, "e1") to listOf("Exam", null, false),
            key(SyncCollectionType.GradeScales, "g1") to listOf("Scale", null, false),
            key(SyncCollectionType.Grades, "g1a") to listOf("Scale", null, false),
            key(SyncCollectionType.ClassMembers, "k1", ADA) to listOf("Ada", null, false),
            key(SyncCollectionType.RosterRows, "e2", "ben") to listOf("Ben", "Talk", false),
            gradeKey("e1", ADA, "c1a") to listOf("Ada", "Exam", false),
            gradeKey("e1", ADA, "gone") to listOf("Ada", "Exam", true),
        )
        refuse(*expected.map { it.first }.toTypedArray())
        assertEquals(expected.reversed(), shown().map { it.subject to refused(it) })
    }

    @Test
    fun a_refused_deletion_has_the_name_of_a_class_or_a_rubric_and_no_other() = syncTest {
        takeOver()
        val oldClass = SyncItem.SchoolClass("k9", "7b", archived = false, sortKey = 1)
        val oldRubric = SyncItem.Rubric(SyncRowSamples.rubric1.copy(id = "r9", name = "Old"), sortKey = 1)
        inStore {
            listOf(oldClass, oldRubric).forEach {
                knownRows.put(KnownRow(it.key, rev = 1, isDeleted = false, hash = "h", base = SyncBase.of(it)))
            }
            knownRows.put(KnownRow(key(SyncCollectionType.Classes, "k8"), rev = 1, isDeleted = false, hash = "h", base = "{"))
        }
        refuse(key(SyncCollectionType.Students, "gone"), key(SyncCollectionType.Classes, "k8"), oldRubric.key, oldClass.key)
        assertEquals(
            listOf(listOf("7b", null, true), listOf("Old", null, true), listOf(null, null, true), listOf(null, null, true)),
            shown().map(::refused),
        )
    }

    @Test
    fun a_damaged_rubric_has_no_name_and_is_no_deletion() = syncTest {
        takeOver()
        driver.sql("UPDATE rubric SET level_mode_type = 'NO_SUCH_MODE' WHERE id = 'r1'")
        refuse(essay)
        assertEquals(listOf(null, null, false), refused(shown().single()))
    }

    @Test
    fun a_refused_change_ends_with_an_edit_and_a_waiting_one_is_no_notice() = syncTest {
        saveStudent("ana", "Ana")
        saveStudent("ben", "Ben")
        assertEquals(emptyList(), shown())
        refuse(ben)
        assertEquals("Ben", only<SyncNotice.NotAccepted>().name)
        saveStudent("ben", "Benno")
        assertEquals(emptyList(), shown())
    }

    @Test
    fun try_again_makes_a_refused_change_wait_as_a_new_one() = syncTest {
        saveStudent("ana", "Ana")
        saveStudent("ben", "Ben")
        refuse(ben)
        val newest = driver.value("SELECT MAX(id) FROM syncable")!!.toLong()

        assertEquals(Some(Unit), notices.tryAgain(ben))

        assertEquals(emptyList(), shown())
        assertEquals(newest + 1, driver.value("SELECT MAX(id) FROM syncable WHERE status = 'PENDING' AND k1 = 'ben'")!!.toLong())
        val before = driver.dump()
        listOf(ben, key(SyncCollectionType.Students, "ana"), ada).forEach { assertEquals(None, notices.tryAgain(it), "$it") }
        assertEquals(before, driver.dump())
    }

    @Test
    fun try_again_says_so_when_nothing_is_recorded() = syncTest {
        refuse(ben)
        driver.sql("UPDATE sync_state SET capture = 0")
        assertEquals(None, notices.tryAgain(ben))
        assertEquals("FAILED", driver.value("SELECT status FROM syncable"))
    }

    /** "On another device" is the text for null. */
    @Test
    fun a_device_is_named_only_if_it_has_a_name_and_is_not_this_one() = syncTest {
        suspend fun device() = shown().single().device
        put(deletedAda)
        assertNull(device(), "no entry")
        deviceEntry("tablet", "iPad")
        deviceEntry("laptop", null)
        assertNull(device(), "no name")
        deviceEntry("laptop", "Linux", kind = "watch")
        assertEquals(AccountDevice("laptop", "Linux", kind = null, lastSeen = 7), device())
        driver.sql("DELETE FROM sync_device WHERE id = 'laptop'")
        assertNull(device(), "its name goes from older notices too")

        put(deletedAda, deviceId = "device-1")
        deviceEntry("device-1", "Pixel 8")
        assertNull(device(), "this device")
        put(deletedAda, deviceId = null)
        assertNull(device(), "unknown")
    }

    @Test
    fun the_list_is_sent_again_only_when_it_differs() = runTest {
        val dispatcher = OneDispatcher(StandardTestDispatcher(testScheduler))
        SyncWorld.open(dispatcherProvider = dispatcher).use { world ->
            val lists = mutableListOf<List<SyncNotice>>()
            suspend fun listsAfter(write: suspend SyncWorld.() -> Unit): List<List<SyncNotice>> {
                lists.clear()
                world.write()
                runCurrent()
                return lists.toList()
            }
            world.takeOver()
            backgroundScope.launch { world.notices.observe().collect { lists += it } }
            runCurrent()
            assertEquals(listOf(emptyList()), lists)

            assertEquals(1, listsAfter { put(deletedAda, combined(setOf(RubricPart.Name))) }.size)
            assertEquals(1, listsAfter { putAside(setAside("c9", percent = Double.NaN)) }.size)
            assertEquals(1, listsAfter { refuse(ben) }.size)
            assertEquals(
                emptyList(),
                listsAfter { daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "ben", "c2", "l1")).assertWritten() },
                "grading a pupil",
            )
            assertEquals(emptyList(), listsAfter { inStore { state.setCursor(5) } }, "a pull without news")
            assertEquals(1, listsAfter { lose(ada, gradeKey("e1", ADA, "c1a")) }.size, "one more lost grade")
            assertEquals(1, listsAfter { notices.markSeen(setOf(3L)).assertWritten() }.size, "seen")
            assertEquals(emptyList(), listsAfter { notices.markSeen(setOf(3L)).assertWritten() }, "seen twice")
            assertEquals(1, listsAfter { notices.tryAgain(ben).assertWritten() }.size, "tried again")
        }
    }

    /** Talk has one grade per scale grade: Ada's is on g1a, which the notice says a pull took away. */
    @Test
    fun a_lost_level_leaves_the_list_as_soon_as_no_grade_is_without_it() = runTest {
        val dispatcher = OneDispatcher(StandardTestDispatcher(testScheduler))
        SyncWorld.open(dispatcherProvider = dispatcher).use { world ->
            val talk = key(SyncCollectionType.Rubrics, "r2")
            val lists = mutableListOf<List<SyncNotice>>()
            suspend fun countsAfter(write: suspend SyncWorld.() -> Unit): List<List<Int>> {
                lists.clear()
                world.write()
                runCurrent()
                return lists.map { list -> list.map { (it as SyncNotice.LevelsGone).gradeCount } }
            }
            val chosen = SyncItem.CriterionGrade("e2", ADA, "d1", "old")
            world.takeOver()
            world.inStore { check(rowWriter.write(chosen)) }
            world.put(NewNotice.LevelsGone(talk, "Talk", persistentSetOf("old")))
            world.driver.sql("UPDATE sync_state SET capture = 0")
            backgroundScope.launch { world.notices.observe().collect { lists += it } }
            runCurrent()
            assertEquals(1, lists.size)

            val again = CriterionGrade("e2", ADA, "d1", "g1b")
            assertEquals(listOf(emptyList()), countsAfter { daos.gradeDao.upsertCriterionGrade(again).assertWritten() }, "here")
            assertEquals(listOf(listOf(1)), countsAfter { inStore { check(rowWriter.write(chosen)) } }, "pulled")
            assertEquals(listOf(emptyList()), countsAfter { inStore { check(rowWriter.write(chosen.copy(levelKey = "g1a"))) } })
        }
    }

    /** Talk has one grade per scale grade, and its scale is not stored. */
    @Test
    fun a_deleted_scale_is_listed_again_when_it_is_locked_and_goes_with_another_scale() = runTest {
        val dispatcher = OneDispatcher(StandardTestDispatcher(testScheduler))
        SyncWorld.open(dispatcherProvider = dispatcher).use { world ->
            val talk = SyncItem.Rubric(SyncRowSamples.rubric2.copy(gradeScaleId = "gone", descriptors = persistentListOf()), sortKey = 1)
            val lists = mutableListOf<List<SyncNotice>>()
            suspend fun locksAfter(write: suspend SyncWorld.() -> Unit): List<List<Boolean>> {
                lists.clear()
                world.write()
                runCurrent()
                return lists.map { list -> list.map { (it as SyncNotice.ScaleGone).isScaleLocked } }
            }
            world.takeOver()
            world.takeOver(listOf(talk))
            world.driver.sql("DELETE FROM criterion_grade WHERE evaluation_id = 'e2'")
            world.put(NewNotice.ScaleGone(talk.key, "Talk", "gone"))
            backgroundScope.launch { world.notices.observe().collect { lists += it } }
            runCurrent()
            assertEquals(listOf(listOf(false)), lists.map { list -> list.map { (it as SyncNotice.ScaleGone).isScaleLocked } })

            val grade = CriterionGrade("e2", ADA, "d1", "g1a")
            assertEquals(listOf(listOf(true)), locksAfter { daos.gradeDao.upsertCriterionGrade(grade).assertWritten() }, "first grade")
            assertEquals(listOf(emptyList()), locksAfter { takeOver(listOf(talk.copy(rubric = talk.rubric.copy(gradeScaleId = "g0")))) })
        }
    }

    /** It names the first evaluation of the list, and the rubric as it is called now. */
    @Test
    fun a_rubric_that_is_back_names_the_first_evaluation_that_uses_it() = syncTest {
        takeOver()
        val talk = key(SyncCollectionType.Rubrics, "r2")
        listOf("e7" to 7, "e5" to 5, "e6" to 5).forEach { (id, sortKey) ->
            inStore { check(rowWriter.write(SyncItem.Evaluation(id, "r2", "Exam $id", "k1", sortKey.toLong() - 100))) }
        }
        DeletedWhere.entries.forEach { deleted ->
            put(NewNotice.RubricIsBack(talk, "Old name", deleted))
            val shown = only<SyncNotice.RubricIsBack>()
            assertEquals(SyncRowSamples.rubric2.name to "Exam e5", shown.rubricName to shown.evaluationName)
            assertEquals(deleted, shown.deleted)
        }
        notices.markSeen(setOf(only<SyncNotice.RubricIsBack>().id)).assertWritten()
        assertEquals(emptyList(), noticeIds())
    }

    /** The evaluation can come with a later page. After the last one the notice goes, or a new evaluation would be named. */
    @Test
    fun a_rubric_that_is_back_is_listed_only_with_an_evaluation() = syncTest {
        takeOver()
        val unused = SyncRowSamples.unusedRubric
        inStore { check(rowWriter.write(unused)) }
        val notice = NewNotice.RubricIsBack(unused.key, unused.rubric.name, DeletedWhere.UNKNOWN)
        put(NewNotice.RubricIsBack(essay, "Essay", DeletedWhere.UNKNOWN), notice)
        assertEquals(essay, only<SyncNotice.RubricIsBack>().subject)

        inStore { check(rowWriter.write(SyncItem.Evaluation("e9", unused.rubric.id, "New", "k1", sortKey = 9))) }
        inStore { notices.settle() }
        assertEquals(listOf(unused.key, essay), shown().map { it.subject })

        daos.evaluationDao.deleteEvaluation("e9").assertWritten()
        inStore { notices.settle() }
        assertEquals(listOf<String?>("1"), noticeIds(), "no evaluation")

        put(NewNotice.RubricIsBack(key(SyncCollectionType.Rubrics, "r99"), "Never here", DeletedWhere.UNKNOWN))
        assertEquals(1, shown().size)
        inStore { notices.settle() }
        assertEquals(listOf<String?>("1"), noticeIds(), "no rubric")
    }

    @Test
    fun ok_removes_a_lost_level_and_leaves_the_grades() = syncTest {
        takeOver()
        inStore { check(rowWriter.write(SyncItem.CriterionGrade("e2", ADA, "d1", "old"))) }
        put(NewNotice.LevelsGone(key(SyncCollectionType.Rubrics, "r2"), "Talk", persistentSetOf("old")))
        val data = driver.dump() - "sync_notice"

        notices.markSeen(setOf(only<SyncNotice.LevelsGone>().id)).assertWritten()

        assertEquals(emptyList(), shown())
        assertEquals(emptyList(), noticeIds())
        assertEquals(data, driver.dump() - "sync_notice")
    }

    @Test
    fun a_lost_level_is_listed_only_while_its_evaluation_and_scale_are_there() = syncTest {
        val talk = key(SyncCollectionType.Rubrics, "r2")
        takeOver()
        inStore { check(rowWriter.write(SyncItem.CriterionGrade("e2", ADA, "d1", "old"))) }
        put(NewNotice.LevelsGone(talk, "Talk", persistentSetOf("old")))
        assertEquals(1, only<SyncNotice.LevelsGone>().gradeCount)

        inStore { rowWriter.delete(key(SyncCollectionType.GradeScales, "g1")) }
        assertEquals(emptyList(), shown(), "the scale is missing")
        takeOver()
        inStore { check(rowWriter.write(SyncItem.CriterionGrade("e2", ADA, "d1", "old"))) }
        assertEquals(1, shown().size)

        daos.evaluationDao.deleteEvaluation("e2").assertWritten()
        assertEquals(emptyList(), shown(), "the evaluation is gone")
    }

    /** The other pupil's stay, and so does what names no pupil. */
    @Test
    fun deleting_a_pupil_here_removes_every_notice_about_the_pupil() = syncTest {
        takeOver()
        val aboutAda = listOf(
            ada,
            key(SyncCollectionType.ClassMembers, "k1", ADA),
            key(SyncCollectionType.RosterRows, "e1", ADA),
            gradeKey("e1", ADA, "c2"),
        )
        val aboutOthers = listOf(ben, gradeKey("e1", "ben", "c2"), key(SyncCollectionType.Evaluations, ADA), schoolClass)
        (aboutOthers + aboutAda).forEach { put(NewNotice.DeletedElsewhere(it, "x", null)) }
        lose(ada, gradeKey("e3", ADA, "c1b"))
        lose(ben, gradeKey("e3", "ben", "c1b"))
        putAside(setAside("c8"), setAside("c9", studentId = "ben"))
        val deleted = daos.studentDao.deleteStudent(ADA).getOrNull()

        val left = shown()
        assertEquals(aboutOthers.toSet(), left.filterIsInstance<SyncNotice.DeletedElsewhere>().map { it.subject }.toSet())
        assertEquals(listOf("ben"), left.filterIsInstance<SyncNotice.GradesSetAside>().single().grades.map { it.grade.studentId })
        assertEquals("students~ben", driver.value("SELECT last_error FROM syncable WHERE status = 'DISCARDED'"))

        daos.studentDao.restoreStudent(deleted!!).assertWritten()
        assertEquals(left.map(::fields), shown().map(::fields), "Undo brings none back")
    }

    /** Its evaluations go first. The notice names no evaluation: it is no longer shown once its last grade is gone. */
    @Test
    fun deleting_a_rubric_here_removes_its_grades_set_aside_and_their_notice() = syncTest {
        takeOver()
        val talk = key(SyncCollectionType.Rubrics, "r2")
        val ofTalk = setAside("d1", rubricId = "r2", evaluationId = "e2")
        putAside(ofTalk, rubric = talk)
        putAside(setAside("c2"), setAside("c1b", evaluationId = "e3"))

        daos.deleteRubricWithEvaluations("r1").assertWritten()

        assertEquals(talk, only<SyncNotice.GradesSetAside>().subject)
        assertEquals(listOf(ofTalk.grade), inStore { setAsideGrades.all() }.map { it.grade })
    }

    @Test
    fun a_failure_while_tidying_up_keeps_the_pupil() = syncTest {
        takeOver()
        put(deletedAda)
        val before = driver.dump()
        driver.failOn = "DELETE FROM sync_notice"
        assertEquals(None, daos.studentDao.deleteStudent(ADA))
        assertEquals(before, driver.dump())
    }

    /** As in every build without accounts: a deletion must not write what it did not write before. */
    @Test
    fun without_notices_a_deletion_writes_nothing_more() = syncTest {
        takeOver()
        driver.writes.clear()
        daos.studentDao.deleteStudent(ADA).assertWritten()
        daos.evaluationDao.deleteEvaluation("e1").assertWritten()
        daos.deleteRubricWithEvaluations("r1").assertWritten()
        assertTrue(driver.writes.none { sql -> listOf("sync_parked", "sync_notice", "syncable").any { it in sql } }, "${driver.writes}")
    }

    /** Else a name could become a row of the server. */
    @Test
    fun the_new_tables_mark_nothing_to_send() = syncTest {
        put(deletedAda, classIsBack)
        putAside(setAside("c8"))
        deviceEntry("laptop", "Windows")
        notices.markSeen(setOf(1L, 2L, 3L)).assertWritten()
        notices.deleteSetAsideGrades(3, setOf(gradeKey("e1", ADA, "c8"))).assertWritten()
        assertEquals("0", driver.value("SELECT COUNT(*) FROM syncable"))
    }

    @Test
    fun no_name_is_printed() = syncTest {
        takeOver()
        deviceEntry("laptop", "Windows")
        put(deletedAda, classIsBack, combined(setOf(RubricPart.Name)), NewNotice.RubricIsBack(essay, "Essay", DeletedWhere.HERE))
        putAside(setAside("c8"))
        refuse(ada)
        val names = listOf("Ada", "9b", "Essay", "Exam", "Windows", "ada")
        val printed = shown().map { it.toString() }
        assertEquals(
            listOf(
                "GradesSetAside(Rubrics)",
                "RubricIsBack(Rubrics)",
                "RubricCombined(Rubrics)",
                "ClassIsBack(Classes)",
                "DeletedElsewhere(Students)",
                "NotAccepted(Students)",
            ),
            printed,
        )
        assertFalse(printed.any { text -> names.any { it in text } })
        val body = NoticeBody.ClassIsBack("9b", "Exam", wasDeletedHere = true)
        val windows = AccountDevice("laptop", "Windows", DeviceKind.Computer, lastSeen = 7)
        val stored = StoredNotice(1, essay, body, false, windows, "Essay", persistentListOf(), 0, 0, 0, null, "Exam")
        assertEquals("StoredNotice(1, CLASS_IS_BACK)", stored.toString())
        assertEquals("RUBRIC_IS_BACK", "${NoticeBody.RubricIsBack("Essay", DeletedWhere.HERE)}")
    }
}
