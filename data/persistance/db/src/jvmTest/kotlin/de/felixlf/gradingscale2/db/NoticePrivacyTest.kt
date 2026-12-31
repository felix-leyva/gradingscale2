package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.PushSupport.refuseNothing
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.store.DeletedWhere
import de.felixlf.gradingscale2.entities.sync.store.NoticeBody
import de.felixlf.gradingscale2.entities.sync.store.NoticeBodyJson
import de.felixlf.gradingscale2.sync.RoundResult
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import de.felixlf.gradingscale2.sync.syncRound
import io.github.aakira.napier.Napier
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Names of pupils in notices never leave the device, seen from outside: a pupil gets a name offline that was never sent, and
 * another device has deleted the pupil. So only the notice knows the name, and it may turn up nowhere else.
 */
class NoticePrivacyTest {
    private val logs = RecordingAntilog()

    /** What left a device: the bodies of its requests, and its reports about parked rows. */
    private val outgoing = mutableListOf<String>()
    private var batchCount = 0

    @BeforeTest
    fun recordLogs() = Napier.base(logs)

    @AfterTest
    fun stopRecording() = Napier.takeLogarithm(logs)

    private suspend fun SyncWorld.round() {
        val transport = StoppableTransport(transport)
        val round = syncRound(
            uid = uid,
            deviceId = deviceId,
            store = store,
            transport = transport,
            accounts = accounts,
            appVersion = "7",
            onParked = { collection, reason -> outgoing += "$collection $reason" },
            rubricArrivals = {},
            ownEntry = ownDeviceEntry(),
            installationId = marker,
            newDeviceId = ::nextDeviceId,
            newId = { "$deviceId-${++batchCount}" },
        )
        assertEquals(RoundResult.Done, round.run(), deviceId)
        outgoing += (transport.sent + transport.burns).map { it.body }
    }

    private suspend fun SyncWorld.edit(vararg items: SyncItem) = inStore { items.forEach { check(rowWriter.write(it)) } }

    private suspend fun SyncWorld.shown(): List<SyncNotice> = notices.observe().first()

    /** Each edit makes one kind of notice on the phone, and the laptop has sent its part before. */
    private suspend fun makeEveryKind(phone: SyncWorld, laptop: SyncWorld) {
        val style = SyncRowSamples.rubric1.criteria.last()
        val halves = persistentListOf(Criterion("c2a", "Words", 0.5), Criterion("c2b", "Grammar", 0.5))
        laptop.edit(
            SyncRowSamples.rubric.copy(
                rubric = SyncRowSamples.rubric1.copy(
                    criteria = persistentListOf(SyncRowSamples.rubric1.criteria.first(), style.copy(subCriteria = halves)),
                    descriptors = persistentListOf(SyncRowSamples.rubric1.descriptors.first()),
                ),
            ),
        )
        // Talk gets levels of its own, so that the grade which the phone gives next has no level
        val talk = SyncRowSamples.rubric2.copy(levelMode = LevelMode.Custom(persistentListOf(CustomLevel("x", "Good", 0.0))))
        laptop.edit(SyncItem.Rubric(talk, sortKey = 1))
        laptop.inStore { listOf(SyncRowSamples.student.key, key(SyncCollectionType.Classes, "k0")).forEach { rowWriter.delete(it) } }
        // The scale of the poem only
        laptop.inStore { rowWriter.delete(key(SyncCollectionType.GradeScales, "g0")) }
        laptop.inStore { rowWriter.delete(SyncRowSamples.unusedRubric.key) }
        laptop.round()

        phone.edit(
            SyncRowSamples.student.copy(name = CANARY),
            SyncRowSamples.criterionGrade.copy(exactPercent = 0.6),
            SyncItem.CriterionGrade("e1", "ben", "c2", "l1", exactPercent = 0.8),
            SyncRowSamples.rubric.copy(rubric = SyncRowSamples.rubric1.copy(name = "Phone")),
            SyncItem.Evaluation("e9", "r2", "New", "k0", sortKey = 30),
            SyncItem.Evaluation("e8", SyncRowSamples.unusedRubric.rubric.id, "New", "k1", sortKey = 31),
            SyncItem.RosterRow("e9", "ben", position = 0, leftClass = false),
            SyncItem.CriterionGrade("e2", "ben", "d1", "g1a"),
            refused,
        )
        phone.server.refusesRow = { rowKey, _ -> rowKey == ServerAccount.encoded(refused.key) }
        phone.round()
    }

    private fun assertNowhereOutside(server: FakeSyncServer, printed: List<String>) {
        val places = mapOf(
            "requests and reports" to outgoing,
            "server" to listOf("users", "accountState").map { "${server.read(it)}" },
            "logs" to logs.lines,
            "printed notices" to printed,
        )
        places.forEach { (place, texts) ->
            assertTrue(texts.any { it.isNotBlank() }, "$place: nothing was looked at")
            assertFalse(texts.any { CANARY in it }, place)
        }
    }

    @Test
    fun a_name_that_only_a_notice_knows_never_leaves_the_device() = runBlocking {
        val server = FakeSyncServer()
        SyncWorld.open(server, deviceId = "phone").use { phone ->
            SyncWorld.open(server, deviceId = "laptop").use { laptop ->
                phone.edit(*SyncRowSamples.all.toTypedArray(), poem, poemEvaluation, poemRosterRow, SyncRowSamples.unusedRubric)
                listOf(phone, laptop).forEach { it.round() }
                Napier.i { "The log is recorded" }

                makeEveryKind(phone, laptop)
                val shown = phone.shown()
                assertEquals(SyncNotice::class.sealedSubclasses.toSet(), shown.map { it::class }.toSet())
                assertEquals(listOf<String?>(CANARY), shown.filterIsInstance<SyncNotice.DeletedElsewhere>().map { it.name })
                assertNowhereOutside(server, shown.map { "$it" })
                val levels = shown.filterIsInstance<SyncNotice.LevelsGone>().single()
                assertEquals("LevelsGone(Rubrics)", "$levels")
                val body = phone.driver.value("SELECT body FROM sync_notice WHERE kind = 'LEVELS_GONE'")!!
                assertTrue(levels.rubricName in body)
                assertFalse(CANARY in body)
                assertFalse(logs.lines.any { levels.rubricName in it }, "the name of the rubric in a log")
                val scaleGone = shown.filterIsInstance<SyncNotice.ScaleGone>().single()
                assertEquals("ScaleGone(Rubrics)", "$scaleGone")
                val scaleBody = phone.driver.value("SELECT body FROM sync_notice WHERE kind = 'SCALE_GONE'")!!
                assertTrue(scaleGone.rubricName in scaleBody)
                assertFalse(CANARY in scaleBody)
                assertFalse(logs.lines.any { scaleGone.rubricName in it }, "the name of the rubric in a log")
                val backBody = phone.driver.value("SELECT body FROM sync_notice WHERE kind = 'RUBRIC_IS_BACK'")!!
                val rubricName = SyncRowSamples.unusedRubric.rubric.name
                assertEquals(NoticeBody.RubricIsBack(rubricName, DeletedWhere.ELSEWHERE), NoticeBodyJson.read(backBody))

                repeat(2) { listOf(phone, laptop).forEach { it.round() } }
                phone.refuseNothing()
                phone.notices.tryAgain(refused.key).assertWritten()
                phone.notices.markSeen(shown.mapNotNull(::idOf).toSet()).assertWritten()
                repeat(2) { listOf(phone, laptop).forEach { it.round() } }

                assertNowhereOutside(server, printed = phone.shown().map { "$it" })
                listOf(phone, laptop).forEach { world ->
                    world.assertInSync(world.deviceId)
                    assertFalse(CANARY in "${world.driver.dump()}", "after OK not even in the database of ${world.deviceId}")
                }
            }
        }
    }

    private fun idOf(notice: SyncNotice): Long? = when (notice) {
        is SyncNotice.DeletedElsewhere -> notice.id
        is SyncNotice.GradesSetAside -> notice.id
        is SyncNotice.ClassIsBack -> notice.id
        is SyncNotice.RubricIsBack -> notice.id
        is SyncNotice.RubricCombined -> notice.id
        is SyncNotice.LevelsGone -> notice.id
        is SyncNotice.ScaleGone -> notice.id
        is SyncNotice.NotAccepted -> null
    }

    private companion object {
        const val CANARY = "Canary Quillfeather"
        val refused = SyncItem.GradeScale("g9", "Refused", 10.0, sortKey = 40)

        /** On the scale that nothing else uses, with an evaluation of the class that only the pupil is in. */
        val poem = SyncItem.Rubric(
            SyncRowSamples.rubric2.copy(
                id = "r7",
                name = "Poem of the nightingale",
                gradeScaleId = "g0",
                criteria = persistentListOf(Criterion("p1", "All", 1.0)),
                descriptors = persistentListOf(),
            ),
            sortKey = 1,
        )
        val poemEvaluation = SyncItem.Evaluation("e7", "r7", "Recital", "k2", sortKey = 31)
        val poemRosterRow = SyncItem.RosterRow("e7", SyncRowSamples.ADA, position = 0, leftClass = false)
    }
}
