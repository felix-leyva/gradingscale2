package de.felixlf.gradingscale2.db

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.turbineScope
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.PENDING
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.entry
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.waits
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.sync.PushResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A list that has lost an item never shows it again, whatever other devices still say about it (§8). */
class DeletedStaysDeletedTest {
    private val club = SyncItem.SchoolClass("k0", "Club", archived = false, sortKey = 1)
    private val exam = SyncRowSamples.evaluation
    private val ada = SyncRowSamples.student

    /** Everything a screen saw until the list satisfies [isLast]. */
    private suspend fun <L> ReceiveTurbine<L>.seenUntil(isLast: (L) -> Boolean): List<L> {
        val seen = mutableListOf(awaitItem())
        while (!isLast(seen.last())) seen += awaitItem()
        return seen
    }

    @Test
    fun no_list_shows_a_deleted_item_again() = syncedTest {
        turbineScope {
            val classes = world.daos.classDao.getAllClasses().testIn(this)
            val students = world.daos.studentDao.getAllStudents().testIn(this)
            val exams = world.daos.evaluationDao.getAllEvaluations().testIn(this)
            classes.seenUntil { list -> list.any { it.id == club.id } }
            students.seenUntil { list -> list.any { it.id == ADA } }
            exams.seenUntil { list -> list.any { it.id == exam.id } }

            world.daos.evaluationDao.deleteEvaluation(exam.id).assertWritten()
            world.daos.studentDao.deleteStudent(ADA)
            world.daos.classDao.deleteClass(club.id).assertWritten()
            classes.seenUntil { list -> list.none { it.id == club.id } }
            students.seenUntil { list -> list.none { it.id == ADA } }
            exams.seenUntil { list -> list.none { it.id == exam.id } }

            // The other device does not know of the deletions yet: it renames the items and adds children.
            account.batch {
                listOf(club, exam, ada).forEach { put(version(it, 1), rev = 4) }
                put(SyncItem.ClassMember("k0", "ben", position = 5), rev = 4)
                put(SyncItem.RosterRow(exam.id, "ben", position = 5, leftClass = false), rev = 4)
                put(SyncItem.ClassMember("k2", "ben", position = 5), rev = 1)
                put(SyncItem.ClassMember("k0", "cem", position = 6), rev = 1)
            }
            assertPull()
            listOf(club, exam, ada).forEach { assertEquals(PENDING, snapshot()[entry(it.key)], "${it.key}: still to be sent") }
            val newChild = key(SyncCollectionType.ClassMembers, "k0", "cem")
            assertEquals(waits(ParkReason.MISSING_PARENT, 1), snapshot()[parked(newChild)])

            // Sent and confirmed; an answer that is older than the tombstones still brings the old copies.
            assertEquals(PushResult.Done, world.worker().push())
            account.batch { listOf(club, exam, ada).forEach { put(version(it, 1), rev = 4) } }
            assertPull(isNews = false)

            // Something to wait for: the lists are up to date when they show it.
            account.batch {
                put(SyncItem.SchoolClass("k9", "Last", archived = false, sortKey = 90), rev = 1)
                put(SyncItem.Student("last", "Last", sortKey = 90), rev = 1)
                put(SyncItem.Evaluation("last", "r1", "Last", "k9", sortKey = 90), rev = 1)
            }
            assertPull()
            val seenClasses = classes.seenUntil { list -> list.any { it.id == "k9" } }
            val seenStudents = students.seenUntil { list -> list.any { it.id == "last" } }
            val seenExams = exams.seenUntil { list -> list.any { it.id == "last" } }
            assertTrue(seenClasses.flatten().none { it.id == club.id })
            assertTrue(seenStudents.flatten().none { it.id == ADA })
            assertTrue(seenExams.flatten().none { it.id == exam.id })
            listOf(classes, students, exams).forEach { it.cancelAndIgnoreRemainingEvents() }
        }
    }

    /** One page is one transaction: a class never shows up without its members. */
    @Test
    fun no_list_sees_a_half_applied_page() = syncedTest {
        turbineScope {
            val classes = world.daos.classDao.getAllClasses().testIn(this)
            classes.awaitItem()
            account.batch {
                put(SyncItem.ClassMember("k9", "ben", position = 0), rev = 1)
                put(SyncItem.ClassMember("k9", ADA, position = 1), rev = 1)
                put(SyncItem.SchoolClass("k9", "New", archived = false, sortKey = 90), rev = 1)
            }
            assertPull()
            val seen = classes.seenUntil { list -> list.any { it.id == "k9" } }
            assertEquals(listOf(2), seen.flatten().filter { it.id == "k9" }.map { it.studentIds.size })
            classes.cancelAndIgnoreRemainingEvents()
        }
    }
}
