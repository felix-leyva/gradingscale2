package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.entities.daos.RestoreGradeScaleResult
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.rubric.Levels
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.sync.PushResult
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Two devices of one teacher on one server with its rules, each of which edits while it is offline. */
class TwoDevicesTest {
    private suspend fun PullTestDevice.sync() {
        assertTrue(pull().isRight())
        assertEquals(PushResult.Done, world.worker().push())
    }

    /** All entity tables, without the internal row numbers. */
    private suspend fun PullTestDevice.content(): Map<String, Set<Map<String, String?>>> {
        val tables = world.driver.dump()
        return SyncedTable.entries.associate { synced ->
            synced.table to tables.getValue(synced.table).map { it - "stored_rowid" }.toSet()
        }
    }

    private fun twoDevices(block: suspend (phone: PullTestDevice, laptop: PullTestDevice) -> Unit) = runBlocking {
        val server = FakeSyncServer()
        // Only its clock is used: the devices write through the rules.
        val account = ServerAccount(server).apply { setEpoch(null) }
        SyncWorld.open(server, deviceId = "phone").use { phone ->
            SyncWorld.open(server, deviceId = "laptop").use { laptop ->
                val devices = listOf(PullTestDevice(phone, account), PullTestDevice(laptop, account))
                devices.first().edit(*SyncRowSamples.all.toTypedArray())
                devices.forEach { it.sync() }
                assertEquals(devices.first().content(), devices.last().content())
                block(devices.first(), devices.last())
                devices.forEach { it.sync() }
                devices.forEach { it.sync() }
                assertEquals(devices.first().content(), devices.last().content())
                devices.forEach { device ->
                    assertEquals(emptyList(), device.world.inStore { changes.pending() })
                    assertEquals(emptyList(), device.world.inStore { parkedRows.all() })
                    assertEquals(0, device.world.daos.foreignKeyViolations())
                }
            }
        }
    }

    /** The example of §7.1: the later sync wins, and both show the same. */
    @Test
    fun the_same_grade_on_two_devices_ends_equal() = twoDevices { phone, laptop ->
        phone.edit(version(SyncRowSamples.criterionGrade, 3))
        laptop.edit(version(SyncRowSamples.criterionGrade, 2))
        laptop.sync()
        phone.sync()
        laptop.sync()
        val expected = PullTestDevice.row(SyncRowSamples.criterionGrade.key) to
            ContentHash.of(version(SyncRowSamples.criterionGrade, 3))
        listOf(phone, laptop).forEach { assertEquals(expected.second, it.snapshot()[expected.first]) }
    }

    @Test
    fun other_edits_and_deletions_on_both_ends_equal() = twoDevices { phone, laptop ->
        phone.edit(version(SyncRowSamples.rubric, 1), version(SyncRowSamples.student, 1), SyncItem.Student("new", "New", sortKey = 50))
        phone.edit(SyncItem.ClassMember("k2", "new", position = 4))
        phone.delete(key(SyncCollectionType.Grades, "g0a"))
        laptop.edit(version(SyncRowSamples.schoolClass, 1), version(SyncRowSamples.rosterRow, 1))
        laptop.delete(key(SyncCollectionType.Evaluations, "e2"), key(SyncCollectionType.Classes, "k0"))
    }

    /** Graded offline on the phone, deleted on the laptop: delete wins, and the phone keeps the notice. */
    @Test
    fun a_grade_for_a_student_who_was_deleted_elsewhere_is_discarded() = twoDevices { phone, laptop ->
        laptop.delete(key(SyncCollectionType.Students, ADA))
        laptop.sync()
        phone.edit(version(SyncRowSamples.criterionGrade, 1))
        phone.sync()
        val after = phone.snapshot()
        assertFalse(PullTestDevice.row(SyncRowSamples.student.key) in after)
        // The laptop sent a tombstone for the grade too, but the teacher deleted the student.
        val entry = after[PullTestDevice.entry(SyncRowSamples.criterionGrade.key)]
        assertEquals(PullTestDevice.discardedBy(SyncRowSamples.student.key), entry)
        assertEquals(listOf("deleted ${ServerAccount.encoded(SyncRowSamples.student.key)} (Ada, null): 1 grades, 0 other"), phone.notices())
        assertEquals(listOf("1 ${laptop.world.deviceId}"), phone.storedNotices())
    }

    /**
     * The app deletes only a rubric without evaluations (#399), but the laptop cannot see the one that the phone made offline.
     * The rubric then comes back whole on both, like the class of an evaluation (#407). The rounds are in both orders.
     */
    @Test
    fun a_rubric_deleted_as_unused_comes_back_for_the_evaluation_of_the_other_device() =
        listOf(true, false).forEach { isSentBefore ->
            listOf(true, false).forEach { isLaptopFirst ->
                twoDevices { phone, laptop ->
                    val debate = SyncRowSamples.debate
                    phone.edit(debate)
                    phone.sync()
                    laptop.sync()

                    val grades = listOf(
                        SyncItem.CriterionGrade("e9", ADA, "n1a", "m1", exactPercent = 0.725),
                        SyncItem.CriterionGrade("e9", "ben", "n2", "m2"),
                    )
                    phone.addExam(rubricId = "r9")
                    phone.edit(*grades.toTypedArray())
                    if (isSentBefore) phone.sync()
                    assertTrue(laptop.world.daos.rubricDao.deleteRubric("r9").isRight())
                    val rounds = if (isLaptopFirst) listOf(laptop, phone) else listOf(phone, laptop)
                    repeat(2) { rounds.forEach { it.sync() } }

                    val case = "sent $isSentBefore, laptop first $isLaptopFirst"
                    val told = when {
                        // The laptop sees the evaluation before it sends the deletion
                        isSentBefore || !isLaptopFirst -> listOf(null, "HERE")
                        else -> listOf("ELSEWHERE", "UNKNOWN")
                    }
                    listOf(phone, laptop).zip(told).forEach { (device, deleted) ->
                        val rows = device.snapshot()
                        (grades + debate + SyncRowSamples.evaluation).forEach {
                            assertEquals(ContentHash.of(it), rows[PullTestDevice.row(it.key)], "${device.world.deviceId}, $case, ${it.key}")
                        }
                        assertEquals(listOf("ben", ADA), device.roster("e9"), case)
                        assertEquals(emptyList(), device.world.inStore { changes.pending() }, case)
                        val notice = deleted?.let { "back rubrics~r9 (${debate.rubric.name}, New), deleted: $it" }
                        assertEquals(listOfNotNull(notice), device.notices(), case)
                        val other = if (device == phone) laptop else phone
                        if (deleted != null) assertEquals(listOf("1 ${other.world.deviceId}"), device.storedNotices(), case)
                        assertTrue(rows.values.none { it.startsWith("DISCARDED") }, case)
                        assertEquals(false, device.pull().getOrNull(), case)
                    }
                    assertEquals(phone.content(), laptop.content(), case)
                }
            }
        }

    /** Its levels are the grades of the scale, so the device that keeps the rubric copies them before the scale goes. */
    @Test
    fun a_rubric_deleted_with_its_scale_comes_back_with_the_levels() = listOf(true, false).forEach { isSentBefore ->
        twoDevices { phone, laptop ->
            val oral = SyncItem.Rubric(
                SyncRowSamples.unusedRubric.rubric.copy(gradeScaleId = "g0", levelMode = LevelMode.OnePerGrade),
                sortKey = 60,
            )
            phone.edit(oral)
            phone.sync()
            laptop.sync()

            val grade = SyncItem.CriterionGrade("e9", ADA, "n1", "g0a")
            phone.addExam(rubricId = "r9")
            phone.edit(grade)
            if (isSentBefore) phone.sync()
            laptop.delete(oral.key, key(SyncCollectionType.GradeScales, "g0"))
            repeat(2) { listOf(laptop, phone).forEach { it.sync() } }
            laptop.sync()

            listOf(phone, laptop).forEach { device ->
                val rows = device.snapshot()
                assertFalse(PullTestDevice.row(key(SyncCollectionType.GradeScales, "g0")) in rows)
                assertEquals(ContentHash.of(grade), rows[PullTestDevice.row(grade.key)])
                val levels = device.world.driver.rows("SELECT id, name FROM custom_level WHERE rubric_id = 'r9'")
                assertEquals(listOf<Any?>("g0a" to "A"), levels.map { it["id"] to it["name"] }, "$isSentBefore ${device.world.deviceId}")
            }
            assertEquals(phone.content(), laptop.content())
        }
    }

    // A rubric that both edited (§7.3)

    private suspend fun PullTestDevice.essay(): Rubric = world.inStore {
        assertIs<SyncItem.Rubric>(assertIs<LocalRow.Present>(localRows.read(SyncRowSamples.rubric.key)).item).rubric
    }

    private suspend fun PullTestDevice.editEssay(change: Rubric.() -> Rubric) =
        edit(SyncRowSamples.rubric.copy(rubric = essay().change()))

    private fun Rubric.withText(text: String) = copy(
        descriptors = persistentListOf(descriptors.first().copy(text = text), descriptors.last()),
    )

    /**
     * [edits] gets the devices in both orders and leaves some of its changes unsent. Then both sync until they are equal, and
     * after that nobody has anything to send: no merge may start an endless exchange.
     */
    private fun bothOrders(edits: suspend (first: PullTestDevice, second: PullTestDevice) -> Unit, expected: Rubric.() -> Rubric) =
        listOf(false, true).forEach { isSwapped ->
            twoDevices { phone, laptop ->
                val devices = if (isSwapped) listOf(laptop, phone) else listOf(phone, laptop)
                edits(devices.first(), devices.last())
                repeat(2) { devices.forEach { it.sync() } }
                val onServer = phone.world.server.read("users/${phone.world.uid}")

                devices.forEach { it.sync() }
                assertEquals(onServer, phone.world.server.read("users/${phone.world.uid}"), "nobody sent anything")
                devices.forEach { device ->
                    assertEquals(SyncRowSamples.rubric1.expected(), device.essay())
                    assertEquals(emptyList(), device.world.driver.rows("SELECT * FROM syncable"), "no entry of any status")
                }
            }
        }

    @Test
    fun two_devices_edit_other_parts_of_one_rubric() = bothOrders(
        edits = { first, second ->
            first.editEssay { copy(name = "First") }
            second.editEssay { copy(subject = null).withText("Second") }
        },
        expected = { copy(name = "First", subject = null).withText("Second") },
    )

    /** The later sync wins with its whole tree, so that the weights still sum to 1. */
    @Test
    fun two_devices_edit_the_criteria_on_both() {
        val content = SyncRowSamples.rubric1.criteria.first()
        val style = SyncRowSamples.rubric1.criteria.last()
        val thirds = persistentListOf(style.copy(weight = 1.0 / 3), Criterion("c3", "New", 1.0 / 3), content.copy(weight = 1.0 / 3))
        bothOrders(
            edits = { first, second ->
                first.editEssay { copy(isDraft = true, criteria = persistentListOf(content.copy(weight = 0.1), style.copy(weight = 0.9))) }
                second.editEssay { copy(criteria = thirds) }
            },
            expected = { copy(isDraft = true, criteria = thirds) },
        )
    }

    @Test
    fun two_devices_edit_one_rubric_in_three_rounds() = bothOrders(
        edits = { first, second ->
            (1..3).forEach { round ->
                first.editEssay { copy(name = "Round $round") }
                second.editEssay { withText("Round $round") }
                first.sync()
                second.sync()
            }
        },
        expected = { copy(name = "Round 3").withText("Round 3") },
    )

    /**
     * The laptop splits a criterion, the phone grades it offline. The grades are on the phone's list only, in no result and
     * not on the server. The other order: [grades_sent_just_before_the_split_arrives_are_listed].
     */
    @Test
    fun a_criterion_split_while_graded_sets_the_grades_aside() = listOf(false, true).forEach { isRubricEdited ->
        twoDevices { phone, laptop ->
            val halves = persistentListOf(Criterion("c2a", "Words", 0.5), Criterion("c2b", "Grammar", 0.5))
            val edited = SyncItem.CriterionGrade("e1", ADA, "c2", "l1")
            val added = SyncItem.CriterionGrade("e1", "ben", "c2", "l1", exactPercent = 0.8)
            laptop.editEssay {
                copy(
                    criteria = persistentListOf(criteria.first(), criteria.last().copy(subCriteria = halves)),
                    descriptors = persistentListOf(descriptors.first()),
                )
            }
            laptop.sync()
            phone.edit(edited, added)
            if (isRubricEdited) phone.editEssay { copy(name = "Phone") }
            phone.sync()
            laptop.sync()

            val listed = phone.world.inStore { setAsideGrades.all() }
            assertEquals(listOf(added, edited), listed.map { it.grade })
            assertEquals(listOf<String?>("Style", "Style"), listed.map { it.criterionName })
            assertEquals(emptyList(), laptop.world.inStore { setAsideGrades.all() }, "it knew only the grade that it deleted")
            val onServer = checkNotNull(phone.world.server.read("users/${phone.world.uid}/rows")).toString()
            assertFalse(ServerAccount.encoded(added.key) in onServer)
            if (isRubricEdited) assertEquals("Phone", laptop.essay().name)
        }
    }

    // Deleted on one device and still used on the other (#113)

    /** [edits] stay unsent on both devices; then they sync, once with each of them first. */
    private fun inBothSyncOrders(
        prepare: suspend (phone: PullTestDevice, laptop: PullTestDevice) -> Unit = { _, _ -> },
        edits: suspend (phone: PullTestDevice, laptop: PullTestDevice) -> Unit,
        check: suspend (device: PullTestDevice) -> Unit,
    ) = listOf(false, true).forEach { isLaptopFirst ->
        twoDevices { phone, laptop ->
            prepare(phone, laptop)
            edits(phone, laptop)
            val devices = if (isLaptopFirst) listOf(laptop, phone) else listOf(phone, laptop)
            repeat(2) { devices.forEach { it.sync() } }
            val onServer = phone.world.server.read("users/${phone.world.uid}")
            devices.forEach { it.sync() }
            assertEquals(onServer, phone.world.server.read("users/${phone.world.uid}"), "nobody sent anything")
            devices.forEach { device ->
                assertEquals(emptyList(), device.world.driver.rows("SELECT * FROM syncable"), "no entry of any status")
                check(device)
            }
        }
    }

    private val club = key(SyncCollectionType.Classes, "k0")
    private val exam = SyncItem.Evaluation("e9", "r1", "New", "k0", sortKey = 30)
    private val examRoster = SyncItem.RosterRow("e9", "ben", position = 0, leftClass = false)

    @Test
    fun a_class_deleted_while_an_evaluation_is_created_comes_back() = inBothSyncOrders(
        edits = { phone, laptop ->
            phone.edit(exam, examRoster)
            laptop.delete(club)
        },
        check = { device ->
            val rows = device.snapshot()
            listOf(club, key(SyncCollectionType.ClassMembers, "k0", "ben"), exam.key, examRoster.key)
                .forEach { assertTrue(PullTestDevice.row(it) in rows, "$it") }
        },
    )

    /** Both know an evaluation of the class, which the laptop deletes with it; the new one still keeps the class. */
    @Test
    fun a_class_deleted_with_its_other_evaluations_comes_back_for_the_new_one() = inBothSyncOrders(
        prepare = { phone, laptop ->
            phone.edit(SyncItem.Evaluation("e8", "r2", "Known", "k0", sortKey = 29))
            phone.sync()
            laptop.sync()
        },
        edits = { phone, laptop ->
            phone.edit(exam, examRoster, SyncItem.CriterionGrade("e9", "ben", "c2", "l1"))
            laptop.delete(key(SyncCollectionType.Evaluations, "e8"), club)
        },
        check = { device ->
            val rows = device.snapshot()
            assertFalse(PullTestDevice.row(key(SyncCollectionType.Evaluations, "e8")) in rows)
            listOf(club, exam.key, key(SyncCollectionType.CriterionGrades, "e9", "ben", "c2"))
                .forEach { assertTrue(PullTestDevice.row(it) in rows, "$it") }
        },
    )

    /** The laptop takes Ben out of the class, where his roster row has no grade; the phone grades him. */
    @Test
    fun a_pupil_taken_out_of_the_class_while_graded_keeps_the_grade() = inBothSyncOrders(
        edits = { phone, laptop ->
            phone.edit(SyncItem.CriterionGrade("e2", "ben", "d1", "g1a"))
            laptop.delete(SyncRowSamples.ungradedRosterRow.key, key(SyncCollectionType.ClassMembers, "k1", "ben"))
        },
        check = { device ->
            val rows = device.snapshot()
            assertTrue(PullTestDevice.row(key(SyncCollectionType.CriterionGrades, "e2", "ben", "d1")) in rows)
            assertTrue(PullTestDevice.row(SyncRowSamples.ungradedRosterRow.key) in rows)
            assertFalse(PullTestDevice.row(key(SyncCollectionType.ClassMembers, "k1", "ben")) in rows)
        },
    )

    private val scaleLevels = persistentListOf(CustomLevel("g1a", "1+", 0.8099999999999999), CustomLevel("g1b", "2", 0.4))

    private suspend fun PullTestDevice.levelsOf(rubricId: String) = world.inStore {
        assertIs<SyncItem.Rubric>(assertIs<LocalRow.Present>(localRows.read(key(SyncCollectionType.Rubrics, rubricId))).item)
    }.rubric.deletedScaleLevels

    @Test
    fun a_scale_deleted_while_a_rubric_is_made_leaves_its_levels() = inBothSyncOrders(
        edits = { phone, laptop ->
            val made = SyncRowSamples.rubric2.copy(
                id = "r9",
                criteria = persistentListOf(Criterion("n1", "New", 1.0)),
                descriptors = persistentListOf(Descriptor("r9", "n1", "g1b", "Quiet")),
            )
            phone.edit(SyncItem.Rubric(made, sortKey = 60))
            // As the app does it: the laptop copies the levels into the rubric it knows.
            laptop.edit(SyncItem.Rubric(SyncRowSamples.rubric2.copy(deletedScaleLevels = scaleLevels), sortKey = 1))
            laptop.delete(SyncRowSamples.scale.key)
        },
        check = { device ->
            assertFalse(PullTestDevice.row(SyncRowSamples.scale.key) in device.snapshot())
            listOf("r9", "r2").forEach { assertEquals(scaleLevels, device.levelsOf(it), it) }
        },
    )

    /** The laptop deletes the scale and later restores it (#328). The phone had the tombstones and has to take the rows back. */
    @Test
    fun a_restored_scale_comes_back_on_the_other_device() = listOf(false, true).forEach { isPhoneLate ->
        twoDevices { phone, laptop ->
            suspend fun scales(device: PullTestDevice) = device.world.scaleDao.getGradeScales().first().associateBy { it.id }
            val deleted = scales(laptop).getValue("g1")
            val copy = Levels.copyOf(deleted)
            laptop.edit(SyncItem.Rubric(SyncRowSamples.rubric2.copy(deletedScaleLevels = copy), sortKey = 1))
            assertTrue(laptop.world.scaleDao.deleteGradeScale("g1").isSome())
            laptop.sync()
            if (!isPhoneLate) phone.sync()
            assertEquals(isPhoneLate, "g1" in scales(phone))

            assertEquals(RestoreGradeScaleResult.Restored, laptop.world.scaleDao.restoreGradeScale(deleted))
            laptop.sync()
            phone.sync()

            assertEquals(deleted.sortedGrades, scales(phone).getValue("g1").sortedGrades)
            listOf(phone, laptop).forEach { device ->
                assertEquals(emptyList(), device.levelsOf("r2"), "the scale is stored, so there is no copy")
                assertTrue(PullTestDevice.row(key(SyncCollectionType.CriterionGrades, "e2", ADA, "d1")) in device.snapshot())
            }
        }
    }

    /** A third device deletes. Phone and laptop both make the repair before one of them sees that of the other. */
    private fun bothRepair(
        prepare: suspend (phone: PullTestDevice) -> Unit = {},
        onTablet: suspend (tablet: PullTestDevice) -> Unit,
        check: suspend (device: PullTestDevice) -> Unit,
    ) = twoDevices { phone, laptop ->
        SyncWorld.open(phone.world.server, deviceId = "tablet").use { world ->
            val tablet = PullTestDevice(world, phone.account)
            assertTrue(tablet.pull().isRight())
            prepare(phone)
            phone.sync()
            laptop.sync()
            onTablet(tablet)
            // Without a pull, which would show it what the phone has.
            assertEquals(PushResult.Done, tablet.world.worker().push())

            listOf(phone, laptop).forEach { device ->
                assertTrue(device.pull().isRight())
                assertTrue(device.world.inStore { changes.pending() }.isNotEmpty(), "repaired")
            }
            listOf(phone, laptop, tablet, phone, laptop).forEach { it.sync() }
            assertEquals(phone.content(), tablet.content())
            listOf(phone, laptop).forEach { device ->
                assertEquals(emptyList(), device.world.driver.rows("SELECT * FROM syncable"))
                check(device)
            }
        }
    }

    @Test
    fun both_devices_bring_the_same_class_back() = bothRepair(
        prepare = { it.edit(exam, examRoster) },
        onTablet = { it.delete(club) },
        check = { assertTrue(PullTestDevice.row(club) in it.snapshot()) },
    )

    @Test
    fun both_devices_copy_the_same_levels() = bothRepair(
        onTablet = { it.delete(SyncRowSamples.scale.key) },
        check = { assertEquals(scaleLevels, it.levelsOf("r2")) },
    )

    /** A child of the deleted pupil that the tablet did not know. */
    @Test
    fun both_devices_delete_the_same_orphan() {
        val member = SyncItem.ClassMember("k0", ADA, position = 5)
        bothRepair(
            prepare = { it.edit(member) },
            onTablet = { it.delete(key(SyncCollectionType.Students, ADA)) },
            check = {
                assertFalse(PullTestDevice.row(member.key) in it.snapshot())
                val sent = it.world.server.read("users/${it.world.uid}/rows/${ServerAccount.encoded(member.key)}")
                assertTrue("deletedAt" in checkNotNull(sent).toString())
            },
        )
    }

    /**
     * The tablet adds Ada and an evaluation, the laptop deletes the class, and the phone has pulled both. The phone finds the
     * membership as an orphan; it must not take Ada out of the class that the tablet brings back. [isPhoneLate]: only its
     * second pull, which marks the orphan, comes before the class is back; its push comes after.
     */
    @Test
    fun a_third_device_takes_no_member_out_of_a_class_that_comes_back() = listOf(false, true).forEach { isPhoneLate ->
        twoDevices { phone, laptop ->
            SyncWorld.open(phone.world.server, deviceId = "tablet").use { world ->
                val tablet = PullTestDevice(world, phone.account)
                assertTrue(tablet.pull().isRight())
                val member = SyncItem.ClassMember("k0", ADA, position = 5)
                tablet.edit(member)
                tablet.sync()
                phone.sync()
                laptop.delete(club)
                assertEquals(PushResult.Done, laptop.world.worker().push())
                tablet.edit(exam, examRoster)

                assertTrue(phone.pull().isRight())
                assertEquals(emptyList(), phone.world.inStore { changes.pending() })
                if (isPhoneLate) {
                    assertTrue(phone.pull().isRight())
                    assertEquals(listOf(member.key), phone.world.inStore { changes.pending() })
                }
                tablet.sync()

                repeat(2) { listOf(phone, laptop, tablet).forEach { it.sync() } }
                listOf(phone, laptop, tablet).forEach { device ->
                    assertTrue(PullTestDevice.row(member.key) in device.snapshot(), "${device.world.deviceId} $isPhoneLate")
                    assertEquals(emptyList(), device.world.driver.rows("SELECT * FROM syncable"))
                }
                assertEquals(tablet.content(), phone.content())
            }
        }
    }

    /** The laptop has sent the deletion before the phone's evaluation and member arrive. */
    @Test
    fun a_member_added_with_the_evaluation_of_a_deleted_class_stays_a_member() = inBothSyncOrders(
        edits = { phone, laptop ->
            phone.edit(SyncItem.ClassMember("k0", ADA, position = 5), exam, examRoster, examRoster.copy(studentId = ADA, position = 1))
            laptop.delete(club)
        },
        check = { device ->
            listOf(ADA, "ben").forEach {
                assertTrue(PullTestDevice.row(key(SyncCollectionType.ClassMembers, "k0", it)) in device.snapshot(), it)
            }
        },
    )

    // Rosters. The teacher's own changes go through the DAOs here, which keep each device right for itself.

    private val zoe = Student("zoe", "Zoe")

    private suspend fun PullTestDevice.addZoe() =
        assertTrue(world.daos.classDao.addMembers("k1", listOf("zoe"), newStudents = listOf(zoe)).isSome())

    private suspend fun PullTestDevice.addExam(rubricId: String = "r1") =
        assertTrue(world.daos.evaluationDao.upsertEvaluation(Evaluation("e9", rubricId, "New", classId = "k1")).isSome())

    /** `student id`, with ` left` for one who is no longer in the class, sorted. */
    private suspend fun PullTestDevice.roster(evaluationId: String): List<String> =
        world.driver.rows("SELECT student_id, left_class FROM evaluation_student WHERE evaluation_id = '$evaluationId'")
            .map { "${it["student_id"]}" + if (it["left_class"] == "1") " left" else "" }.sorted()

    @Test
    fun a_pupil_added_while_an_evaluation_is_created_is_on_its_roster() = inBothSyncOrders(
        edits = { phone, laptop ->
            phone.addZoe()
            laptop.addExam()
        },
        check = { device ->
            listOf("e1", "e2", "e9").forEach { assertEquals(listOf("ben", ADA, "zoe"), device.roster(it), it) }
        },
    )

    @Test
    fun a_pupil_taken_out_while_an_evaluation_is_created_is_not_on_its_roster() = inBothSyncOrders(
        edits = { phone, laptop ->
            assertTrue(phone.world.daos.classDao.removeMembers("k1", listOf("ben")).isSome())
            laptop.addExam()
            laptop.edit(SyncItem.CriterionGrade("e9", ADA, "c2", "l1"))
        },
        check = { device ->
            assertEquals(listOf(ADA), device.roster("e9"))
            assertEquals(listOf(ADA), device.roster("e2"))
            assertEquals(listOf("ben left", ADA), device.roster("e1"))
        },
    )

    /** The other device grades the pupil in the new evaluation too, so the row has to stay there. */
    @Test
    fun a_pupil_taken_out_while_graded_in_a_new_evaluation_is_listed_as_left() = inBothSyncOrders(
        edits = { phone, laptop ->
            assertTrue(phone.world.daos.classDao.removeMembers("k1", listOf("ben")).isSome())
            laptop.addExam()
            laptop.edit(SyncItem.CriterionGrade("e9", "ben", "c2", "l1"))
        },
        check = { device -> assertEquals(listOf("ben left", ADA), device.roster("e9")) },
    )

    /** The tablet adds the pupil, and neither the phone nor the laptop has seen the row that the other one adds. */
    @Test
    fun both_devices_add_the_same_roster_row() = bothRepair(
        prepare = { it.addExam() },
        onTablet = { it.addZoe() },
        check = { assertEquals(listOf("ben", ADA, "zoe"), it.roster("e9")) },
    )

    /**
     * The server refuses [membership] of the phone for good and takes the roster rows. Then the devices never agree about the
     * class, and must not send the roster to and fro. Once the server takes it, all is well again.
     */
    private fun refusedMembership(
        membership: RowKey,
        change: suspend (phone: PullTestDevice) -> Unit,
        whileRefused: suspend (phone: PullTestDevice, laptop: PullTestDevice) -> Unit,
    ) = twoDevices { phone, laptop ->
        val server = phone.world.server
        server.refusesRow = { rowKey, _ -> rowKey == ServerAccount.encoded(membership) }
        change(phone)
        repeat(2) { listOf(phone, laptop).forEach { it.sync() } }
        val onServer = server.read("users/${phone.world.uid}")
        repeat(2) { listOf(phone, laptop).forEach { it.sync() } }
        assertEquals(onServer, server.read("users/${phone.world.uid}"), "nobody sent anything")
        assertEquals(SyncableStatus.FAILED, phone.world.inStore { changes.unsent(membership) })
        listOf(phone, laptop).forEach { assertEquals(emptyList(), it.world.inStore { changes.pending() }) }
        whileRefused(phone, laptop)

        server.refusesRow = { _, _ -> false }
        phone.mark(membership)
        repeat(2) { listOf(phone, laptop).forEach { it.sync() } }
        listOf(phone, laptop).forEach { assertEquals(emptyList(), it.world.driver.rows("SELECT * FROM syncable")) }
    }

    @Test
    fun a_refused_membership_starts_no_endless_exchange() = refusedMembership(
        membership = key(SyncCollectionType.ClassMembers, "k1", "zoe"),
        change = { it.addZoe() },
        whileRefused = { phone, laptop -> listOf(phone, laptop).forEach { assertEquals(listOf("ben", ADA), it.roster("e1")) } },
    )

    @Test
    fun a_refused_removal_of_a_member_starts_no_endless_exchange() = refusedMembership(
        membership = key(SyncCollectionType.ClassMembers, "k1", "ben"),
        change = { assertTrue(it.world.daos.classDao.removeMembers("k1", listOf("ben")).isSome()) },
        whileRefused = { phone, laptop ->
            listOf(phone, laptop).forEach {
                assertEquals(listOf("ben", ADA), it.roster("e1"))
                assertEquals(listOf("ben", ADA), it.roster("e2"))
            }
        },
    )

    // Grades and the criteria they need

    private val halves = persistentListOf(Criterion("c2a", "Words", 0.5), Criterion("c2b", "Grammar", 0.5))

    private suspend fun PullTestDevice.splitStyle() = editEssay {
        copy(
            criteria = persistentListOf(criteria.first(), criteria.last().copy(subCriteria = halves)),
            descriptors = persistentListOf(descriptors.first()),
        )
    }

    /** The phone's rubric fails, so the laptop must not see the grades on its new criteria: it would delete them for both. */
    @Test
    fun grades_on_a_new_criterion_survive_a_rubric_that_arrives_late() = twoDevices { phone, laptop ->
        val words = SyncItem.CriterionGrade("e1", ADA, "c2a", "l1")
        val facts = SyncItem.CriterionGrade("e1", ADA, "c1a", "l2")
        phone.world.server.refusesRow = { rowKey, _ -> rowKey == "rubrics~r1" }
        phone.splitStyle()
        phone.edit(words, facts)
        phone.world.worker().push()
        repeat(2) {
            laptop.sync()
            assertTrue(phone.pull().isRight())
        }
        assertEquals(ContentHash.of(facts), laptop.snapshot()[PullTestDevice.row(facts.key)], "its criterion is on both")
        assertEquals(PullTestDevice.PENDING, phone.snapshot()[PullTestDevice.entry(words.key)])

        phone.world.server.refusesRow = { _, _ -> false }
        phone.world.inStore { changes.mark(SyncRowSamples.rubric.key) }
        phone.sync()
        laptop.sync()
        listOf(phone, laptop).forEach { device ->
            assertEquals(ContentHash.of(words), device.snapshot()[PullTestDevice.row(words.key)])
            assertEquals(emptyList(), device.world.driver.rows("SELECT * FROM syncable"))
        }
    }

    /** The grades are on the server before the laptop, which has split their criterion, knows them. Each is listed on one device. */
    @Test
    fun grades_sent_just_before_the_split_arrives_are_listed() = twoDevices { phone, laptop ->
        val edited = SyncItem.CriterionGrade("e1", ADA, "c2", "l1")
        val added = SyncItem.CriterionGrade("e1", "ben", "c2", "l1", exactPercent = 0.8)
        laptop.splitStyle()
        phone.edit(edited, added)
        phone.sync()
        repeat(2) {
            laptop.sync()
            phone.sync()
        }
        // The laptop deleted Ada's older grade itself, so only it can list the newer one. The phone lists what only the phone knew.
        listOf(laptop to edited, phone to added).forEach { (device, grade) ->
            val listed = device.world.inStore { setAsideGrades.all() }.single()
            assertEquals(grade, listed.grade)
            assertEquals("Style", listed.criterionName)
        }
        val rowKeys = listOf(edited.key, added.key).map { PullTestDevice.row(it) }
        listOf(phone, laptop).forEach { device -> assertTrue(rowKeys.none { it in device.snapshot() }) }
    }
}
