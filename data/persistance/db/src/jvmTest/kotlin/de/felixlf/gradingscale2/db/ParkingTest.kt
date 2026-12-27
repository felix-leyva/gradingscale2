package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.GONE
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.PENDING
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.alive
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.dead
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.emptyTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.entry
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.known
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.waits
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import de.felixlf.gradingscale2.entities.sync.store.ParkedRow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Rows that this device cannot take over wait in `sync_parked`, and the rows around them arrive. */
class ParkingTest {
    private val eve = SyncItem.Student("aaa", "Eve", sortKey = 20)
    private val mia = SyncItem.Student("zzz", "Mia", sortKey = 21)
    private val ada = SyncRowSamples.student

    private fun json(text: String): JsonElement = Json.parseToJsonElement(text)

    /** [writes] in one batch, whose rows a pull gets in the order of their keys: between those of [eve] and [mia]. */
    private fun PullTestDevice.betweenGoodRows(writes: ServerAccount.() -> Unit) = account.batch {
        put(eve, rev = 1)
        writes()
        put(mia, rev = 1)
    }

    /** A readable row but for [rev] and what [change] makes of it; no field is written for a `null`. */
    private fun PullTestDevice.putBroken(
        rowKey: String,
        rev: JsonElement? = JsonPrimitive(4),
        change: (JsonObject) -> Map<String, JsonElement>,
    ) = account.putRaw(rowKey) { time ->
        val row = JsonObject(
            mapOf("c" to JsonPrimitive(rowKey.substringBefore('~')), "s" to JsonPrimitive(1)) + ServerAccount.envelope(4, time) +
                ("v" to json("""{"id":"x","name":"Zoë","sortKey":1}""")),
        )
        JsonObject((change(row) + ("rev" to (rev ?: JsonNull))).filterValues { it != JsonNull })
    }

    private suspend fun PullTestDevice.stored(item: SyncItem) = snapshot()[row(item.key)] == ContentHash.of(item)

    private suspend fun PullTestDevice.assertGoodRowsArrived() {
        assertTrue(stored(eve))
        assertTrue(stored(mia))
    }

    /** The next pull no longer gets what was written until now. */
    private suspend fun PullTestDevice.leaveOverlap() = world.inStore { state.setCursor(account.now + OVERLAP) }

    private suspend fun PullTestDevice.parkedRow(rowKey: String): ParkedRow? =
        world.inStore { parkedRows.all() }.find { it.rowKey == rowKey }

    // What this app cannot read

    @Test
    fun an_unreadable_row_waits_and_the_rows_around_it_arrive() {
        val tooHigh = json("""{"id":"bad","name":"1","percentage":3,"scaleId":"g","sortKey":1}""")
        val cases: Map<String, PullTestDevice.() -> Unit> = mapOf(
            "students~bad" to { putBroken("students~bad") { it + ("v" to json("""{"id":"bad"}""")) } },
            "students~other" to { putBroken("students~other") { it } },
            "comments~1~2" to { putBroken("comments~1~2") { it } },
            "students~a.b" to { putBroken("students~a.b") { it } },
            "students~noschema" to { putBroken("students~noschema") { it - "s" } },
            "students~wrongc" to { putBroken("students~wrongc") { it + ("c" to JsonPrimitive("grades")) } },
            "grades~bad" to { putBroken("grades~bad") { it + ("v" to tooHigh) } },
        )
        cases.forEach { (rowKey, write) ->
            emptyTest {
                betweenGoodRows { write() }
                val sent = account.server.read("users/uid-1/rows/$rowKey").toString()
                assertPull()
                assertGoodRowsArrived()
                val waiting = parkedRow(rowKey)?.run { listOf(rev, source, reason, appVersion) }
                assertEquals(listOf(4L, sent, ParkReason.UNDECODABLE, "7"), waiting, rowKey)
                assertEquals("${account.now}", snapshot()["cursor"], "it does not hold the cursor back")
                assertEquals("0", world.driver.value("SELECT COUNT(*) FROM sync_row WHERE rev = 4"))
            }
        }
    }

    /** Nobody can say that it is known, so it is never skipped. */
    @Test
    fun a_row_without_a_revision_is_parked_although_the_row_is_known() = syncedTest {
        val rowKey = ServerAccount.encoded(ada.key)
        listOf(null, JsonPrimitive("four"), JsonPrimitive(4.5)).forEach { rev ->
            betweenGoodRows { putBroken(rowKey, rev) { it } }
            assertPull()
            assertGoodRowsArrived()
            assertEquals(null, parkedRow(rowKey)?.rev, "$rev")
            assertEquals(waits(ParkReason.UNDECODABLE, null), snapshot()[parked(ada.key)], "$rev")
            assertEquals(alive(ada, 3), snapshot()[known(ada.key)], "what is known of it stays")
            assertTrue(stored(ada))
        }
    }

    @Test
    fun a_broken_envelope_with_a_higher_revision_is_parked() = syncedTest {
        betweenGoodRows { putBroken(ServerAccount.encoded(ada.key)) { it - "by" } }
        assertPull()
        assertGoodRowsArrived()
        assertEquals(waits(ParkReason.UNDECODABLE, 4), snapshot()[parked(ada.key)])
        assertEquals(alive(ada, 3), snapshot()[known(ada.key)])
    }

    @Test
    fun an_unreadable_row_is_tried_again_only_by_another_app_version() = syncedTest {
        val rowKey = ServerAccount.encoded(ada.key)
        val newer = version(ada, 1)
        account.put(newer, rev = 5)
        val source = account.row(ada.key)
        // As an old version left it: it could not read the envelope, and the edit made meanwhile is held.
        world.inStore {
            state.setCursor(account.now + OVERLAP)
            parkedRows.park(ParkedRow(rowKey, rev = null, source.toString(), ParkReason.UNDECODABLE, "6"))
            parkedRows.park(ParkedRow("comments~1", rev = 9, """{"c":"comments"}""", ParkReason.UNDECODABLE, "6"))
        }
        assertEquals(emptyMap(), changesOf { assertPull(isNews = false, appVersion = "6") })

        val changed = changesOf { assertPull(appVersion = "7") }
        assertEquals(
            mapOf(row(ada.key) to ContentHash.of(newer), known(ada.key) to alive(newer, 5), parked(ada.key) to GONE),
            changed,
            "read, and no longer held",
        )
        assertEquals("7", parkedRow("comments~1")?.appVersion, "tried, and not again by this version")
        assertEquals(emptyList(), reports, "the same reason as before")
    }

    @Test
    fun a_damaged_entry_stays_and_stops_nobody() = syncedTest {
        world.driver.sql("INSERT INTO sync_parked VALUES ('students~q', 4, 'no json', 'UNDECODABLE', '6')")
        account.put(eve, rev = 1)
        assertPull()
        assertTrue(stored(eve))
        assertEquals(ParkReason.UNDECODABLE, parkedRow("students~q")?.reason)
    }

    // Tombstones

    @Test
    fun a_tombstone_needs_no_readable_content_but_the_right_collection() = syncedTest {
        val club = key(SyncCollectionType.Classes, "k0")
        val rowKey = ServerAccount.encoded(club)
        val tombstone = mapOf("deletedAt" to JsonPrimitive(1), "v" to json("""{"id":"other"}"""))
        betweenGoodRows { putBroken(rowKey) { it + tombstone + ("c" to JsonPrimitive("students")) } }
        assertPull()
        assertGoodRowsArrived()
        assertEquals(waits(ParkReason.UNDECODABLE, 4), snapshot()[parked(club)])
        assertTrue(row(club) in snapshot())

        betweenGoodRows { putBroken(rowKey) { it + tombstone } }
        val changed = changesOf { assertPull() }
        assertEquals(GONE, changed[row(club)])
        assertEquals(GONE, changed[parked(club)])
        assertEquals(dead(4, base = SyncItem.SchoolClass("k0", "Club", archived = false, sortKey = 1)), changed[known(club)])
    }

    @Test
    fun a_tombstone_with_an_unreadable_key_is_parked() = syncedTest {
        betweenGoodRows { putBroken("comments~1") { it + ("deletedAt" to JsonPrimitive(1)) } }
        assertPull()
        assertGoodRowsArrived()
        assertEquals(ParkReason.UNDECODABLE, parkedRow("comments~1")?.reason)
    }

    // Missing parents

    @Test
    fun children_find_their_parents_in_the_same_page_whatever_the_order() = emptyTest {
        account.batch { SyncRowSamples.all.reversed().forEach { put(it, rev = 1) } }
        assertPull()
        SyncRowSamples.all.forEach { assertTrue(stored(it), "${it.key}") }
        assertEquals(emptyList(), reports)
    }

    @Test
    fun a_chain_waits_for_a_parent_on_a_later_page_and_arrives_in_one_pass() = emptyTest {
        val chain = listOf<SyncItem>(ada, SyncRowSamples.member, SyncRowSamples.rosterRow, SyncRowSamples.criterionGrade)
        account.put(SyncRowSamples.all - chain.toSet(), rev = 1)
        assertPull()
        reports.clear()
        leaveOverlap()
        chain.reversed().forEach { account.put(it, rev = 1) }

        val transport = PullTransport(world.transport, limit = 1)
        assertTrue(pull(transport = transport).getOrNull() == true)
        assertTrue(transport.pulls.size > 1)
        chain.forEach { assertTrue(stored(it), "${it.key}") }
        assertEquals(emptyList(), world.inStore { parkedRows.all() })
        assertEquals(setOf("classMembers MISSING_PARENT", "rosterRows MISSING_PARENT", "criterionGrades MISSING_PARENT"), reports.toSet())
    }

    @Test
    fun a_missing_parent_is_looked_for_with_every_pull() = syncedTest {
        val grade = SyncItem.Grade("g7a", "1", 0.9, scaleId = "g7", sortKey = 1)
        betweenGoodRows { put(grade, rev = 2) }
        val first = changesOf { assertPull() }
        assertGoodRowsArrived()
        assertEquals(waits(ParkReason.MISSING_PARENT, 2), first[parked(grade.key)])
        assertFalse(known(grade.key) in first, "or it would be skipped for ever")

        assertEquals(emptyMap(), changesOf { assertPull(isNews = false) }, "no news, and no trace")
        assertEquals(listOf("grades MISSING_PARENT"), reports, "once")

        val scale = SyncItem.GradeScale("g7", "Late", 10.0, sortKey = 30)
        account.put(scale, rev = 1)
        val changed = changesOf { assertPull() }
        assertEquals(GONE, changed[parked(grade.key)])
        assertEquals(alive(grade, 2), changed[known(grade.key)])
        assertTrue(stored(grade))
    }

    @Test
    fun each_parent_is_needed() = syncedTest {
        val orphans = listOf(
            SyncItem.ClassMember("k0", "nobody", position = 1),
            SyncItem.ClassMember("nowhere", "ben", position = 1),
            SyncItem.Evaluation("e8", "r1", "x", "nowhere", sortKey = 1),
            SyncItem.Evaluation("e9", "nothing", "x", "k0", sortKey = 1),
            SyncItem.RosterRow("e1", "nobody", position = 1, leftClass = false),
        )
        orphans.forEach { account.put(it, rev = 1) }
        assertPull()
        orphans.forEach { assertEquals(waits(ParkReason.MISSING_PARENT, 1), snapshot()[parked(it.key)], "${it.key}") }
    }

    /** No foreign key sees that, so the writer says no. The rubric was changed here, so nobody can say that the criterion is gone. */
    @Test
    fun a_grade_for_a_criterion_the_rubric_does_not_have_waits() = syncedTest {
        val grade = SyncItem.CriterionGrade("e1", ADA, "d1", "l1")
        edit(renamedHere)
        account.put(grade, rev = 1)
        assertPull()
        assertEquals(waits(ParkReason.MISSING_PARENT, 1), snapshot()[parked(grade.key)])
    }

    @Test
    fun a_child_of_a_deleted_parent_waits_until_the_parent_is_revived_on_a_later_page() = syncedTest {
        val member = SyncItem.ClassMember("k0", ADA, position = 8)
        account.delete(ada.key, rev = 4)
        assertPull()
        leaveOverlap()
        account.put(member, rev = 4)
        account.put(eve, rev = 1)
        account.put(ada, rev = 5)
        assertEquals(waits(ParkReason.MISSING_PARENT, 4), pullInPages()[parked(member.key)])
        assertTrue(stored(member))
        assertEquals(alive(member, 4), snapshot()[known(member.key)])
        assertFalse(parked(member.key) in snapshot())
        assertFalse(entry(member.key) in snapshot())
    }

    @Test
    fun a_child_arrives_when_its_revived_parent_was_parked_itself() = syncedTest {
        val member = SyncItem.ClassMember("k0", ADA, position = 8)
        account.delete(ada.key, rev = 4)
        assertPull()
        account.batch {
            putBroken(ServerAccount.encoded(ada.key), JsonPrimitive(5)) { it + ("v" to JsonObject(emptyMap())) }
            put(member, rev = 4)
        }
        assertPull()
        assertEquals(waits(ParkReason.UNDECODABLE, 5), snapshot()[parked(ada.key)])
        assertEquals(waits(ParkReason.MISSING_PARENT, 4), snapshot()[parked(member.key)])

        account.put(ada, rev = 6)
        assertPull()
        assertTrue(stored(ada))
        assertTrue(stored(member))
        assertEquals(emptyList(), world.inStore { parkedRows.all() })
    }

    // Which version counts (§9.1)

    @Test
    fun a_newer_row_replaces_the_parked_one() = syncedTest {
        val grade = SyncItem.Grade("g7a", "1", 0.9, scaleId = "g7", sortKey = 1)
        account.put(grade, rev = 2)
        assertPull()
        account.put(version(grade, 1), rev = 3)
        assertPull()
        assertEquals(waits(ParkReason.MISSING_PARENT, 3), snapshot()[parked(grade.key)])
        account.put(grade.copy(scaleId = "g1"), rev = 4)
        assertPull()
        assertTrue(stored(grade.copy(scaleId = "g1")))
        assertFalse(parked(grade.key) in snapshot())
    }

    @Test
    fun an_older_copy_beside_a_parked_row_does_not_count() = syncedTest {
        val parkedVersion = version(ada, 7)
        account.put(parkedVersion, rev = 7)
        val source = account.row(ada.key).toString()
        account.put(version(ada, 5), rev = 5)
        world.inStore { parkedRows.park(ParkedRow(ServerAccount.encoded(ada.key), 7, source, ParkReason.REFUSED, "7")) }
        assertPull()
        assertTrue(stored(parkedVersion))
        assertEquals(alive(parkedVersion, 7), snapshot()[known(ada.key)])
        assertFalse(parked(ada.key) in snapshot())
    }

    @Test
    fun an_older_copy_leaves_a_parked_row_that_is_not_due_alone() = syncedTest {
        world.inStore { parkedRows.park(ParkedRow(ServerAccount.encoded(ada.key), 7, "{}", ParkReason.UNDECODABLE, "7")) }
        account.put(version(ada, 5), rev = 5)
        val changed = changesOf { assertPull(isNews = false) }
        assertEquals(mapOf("cursor" to "${account.now}"), changed)
    }

    @Test
    fun an_entry_that_is_out_of_date_is_removed() = syncedTest {
        val rowKey = ServerAccount.encoded(ada.key)
        account.put(version(ada, 1), rev = 2)
        val old = account.row(ada.key).toString()
        world.inStore {
            state.setCursor(account.now + OVERLAP)
            parkedRows.park(ParkedRow(rowKey, 2, old, ParkReason.REFUSED, "7"))
        }
        assertEquals(mapOf(parked(ada.key) to GONE), changesOf { assertPull(isNews = false) })
    }

    /** Only an applied row of a newer schema may stay parked at the revision that is known. */
    @Test
    fun a_parked_row_with_the_known_revision_is_taken_over() = syncedTest {
        val rowKey = ServerAccount.encoded(ada.key)
        world.inStore { parkedRows.park(ParkedRow(rowKey, 3, "{}", ParkReason.UNDECODABLE, "7")) }
        account.put(ada, rev = 3)
        assertEquals(mapOf(parked(ada.key) to GONE, "cursor" to "${account.now}"), changesOf { assertPull() })
    }

    // Rows of a newer app

    @Test
    fun a_row_of_a_newer_schema_is_applied_and_held() = syncedTest {
        val newer = version(ada, 1)
        val extra = mapOf("nickname" to JsonPrimitive("Adi"))
        account.put(newer, rev = 4, schema = 2, extra = extra)
        val changed = changesOf { assertPull() }
        val expected = mapOf(
            row(ada.key) to ContentHash.of(newer),
            known(ada.key) to alive(newer, 4),
            parked(ada.key) to waits(ParkReason.NEWER_SCHEMA, 4),
            "cursor" to "${account.now}",
        )
        assertEquals(expected, changed)
        assertTrue(parkedRow(ServerAccount.encoded(ada.key))!!.source.contains(""""nickname":"Adi""""))

        assertEquals(emptyMap(), changesOf { assertPull(isNews = false, appVersion = "8") }, "still in the overlap")
        account.put(eve, rev = 1)
        assertPull()
        assertEquals(emptyMap(), changesOf { assertPull(isNews = false) }, "no longer in the overlap")
        assertEquals(listOf("students NEWER_SCHEMA"), reports)
    }

    /** Then the fields arrive which the old app had to drop. Here: a row whose `s` this app knows, as an old app left it. */
    @Test
    fun it_is_applied_once_more_from_its_source_when_the_app_knows_the_schema() = listOf(true, false).forEach { isInOverlap ->
        syncedTest {
            val full = version(ada, 1)
            account.put(full, rev = 3)
            world.inStore {
                state.setCursor(if (isInOverlap) account.now else account.now + OVERLAP)
                val source = account.row(ada.key).toString()
                parkedRows.park(ParkedRow(ServerAccount.encoded(ada.key), 3, source, ParkReason.NEWER_SCHEMA, "6"))
            }
            val changed = changesOf { assertPull() }
            assertEquals(mapOf(row(ada.key) to ContentHash.of(full), known(ada.key) to alive(full, 3), parked(ada.key) to GONE), changed)
            assertEquals(emptyMap(), changesOf { assertPull(isNews = false) })
        }
    }

    @Test
    fun a_refused_row_of_a_newer_schema_is_tried_with_every_pull() = syncedTest {
        account.put(version(ada, 1), rev = 4, schema = 2)
        world.driver.failOn = "UPDATE student"
        val refused = changesOf { assertPull() }
        assertEquals(mapOf(parked(ada.key) to waits(ParkReason.NEWER_SCHEMA, 4), "cursor" to "${account.now}"), refused)
        assertEquals(emptyMap(), changesOf { assertPull(isNews = false) })

        world.driver.failOn = null
        val changed = changesOf { assertPull() }
        assertEquals(mapOf(row(ada.key) to ContentHash.of(version(ada, 1)), known(ada.key) to alive(version(ada, 1), 4)), changed)
        assertEquals(emptyMap(), changesOf { assertPull(isNews = false) })
    }

    @Test
    fun an_unsent_edit_stays_beside_a_row_of_a_newer_schema() = syncedTest {
        edit(version(ada, 1))
        account.put(version(ada, 2), rev = 4, schema = 2)
        val changed = changesOf { assertPull() }
        val expected = mapOf(
            known(ada.key) to alive(version(ada, 2), 4),
            parked(ada.key) to waits(ParkReason.NEWER_SCHEMA, 4),
            "cursor" to "${account.now}",
        )
        assertEquals(expected, changed)
        assertEquals(PENDING, snapshot()[entry(ada.key)])
        assertEquals(setOf(ServerAccount.encoded(ada.key)), world.inStore { parkedRows.heldKeys() }, "it is held")
    }

    // A rubric that was changed here too

    private val essay = SyncRowSamples.rubric
    private val renamedHere = essay.copy(rubric = essay.rubric.copy(name = "Here"))
    private val otherSubject = essay.copy(rubric = essay.rubric.copy(subject = "There"))
    private val bothChanges = essay.copy(rubric = essay.rubric.copy(name = "Here", subject = "There"))

    @Test
    fun an_unreadable_rubric_is_merged_once_it_can_be_read() = syncedTest {
        val rowKey = ServerAccount.encoded(essay.key)
        account.put(otherSubject, rev = 4)
        world.inStore {
            state.setCursor(account.now + OVERLAP)
            parkedRows.park(ParkedRow(rowKey, rev = 4, account.row(essay.key).toString(), ParkReason.UNDECODABLE, "6"))
        }
        edit(renamedHere)
        assertEquals(emptyMap(), changesOf { assertPull(isNews = false, appVersion = "6") })
        assertEquals(setOf(rowKey), world.inStore { parkedRows.heldKeys() }, "the edit waits")

        val changed = changesOf { assertPull(appVersion = "7") }
        val expected = mapOf(
            row(essay.key) to ContentHash.of(bothChanges),
            known(essay.key) to alive(otherSubject, 4),
            parked(essay.key) to GONE,
        )
        assertEquals(expected, changed)
        assertEquals(PENDING, snapshot()[entry(essay.key)])
    }

    @Test
    fun a_merged_rubric_of_a_newer_schema_is_held() = syncedTest {
        edit(renamedHere)
        account.put(otherSubject, rev = 4, schema = 2)
        val changed = changesOf { assertPull() }
        val expected = mapOf(
            row(essay.key) to ContentHash.of(bothChanges),
            known(essay.key) to alive(otherSubject, 4),
            parked(essay.key) to waits(ParkReason.NEWER_SCHEMA, 4),
            "cursor" to "${account.now}",
        )
        assertEquals(expected, changed)
        assertEquals(PENDING, snapshot()[entry(essay.key)])
        assertEquals(setOf(ServerAccount.encoded(essay.key)), world.inStore { parkedRows.heldKeys() })
    }

    /** The base is now the server's row itself, so only what the old app could not see is new. */
    @Test
    fun it_is_merged_once_more_at_the_same_rev() = listOf("There", "Seen only now").forEach { subject ->
        syncedTest {
            edit(renamedHere)
            account.put(otherSubject, rev = 4, schema = 2)
            assertPull()
            val full = essay.copy(rubric = essay.rubric.copy(subject = subject))
            account.put(full, rev = 4)
            parkAsAppliedByOldApp(essay.key, isInOverlap = false)
            val changed = changesOf { assertPull() }
            val isSame = subject == otherSubject.rubric.subject
            val seen = mapOf(
                row(essay.key) to ContentHash.of(full.copy(rubric = full.rubric.copy(name = "Here"))),
                known(essay.key) to alive(full, 4),
            )
            assertEquals((if (isSame) emptyMap() else seen) + (parked(essay.key) to GONE), changed, "no longer held")
            assertEquals(PENDING, snapshot()[entry(essay.key)])
        }
    }

    /** The server refuses an old `s` over a newer one, and a refused batch would hold back everything else. */
    @Test
    fun a_grade_made_again_after_a_tombstone_of_a_newer_schema_waits_and_stops_nobody() = syncedTest {
        val grade = SyncRowSamples.criterionGrade
        account.delete(grade.key, rev = 4, schema = 2)
        val changed = changesOf { assertPull() }
        val expected = mapOf(
            row(grade.key) to GONE,
            known(grade.key) to dead(4),
            parked(grade.key) to waits(ParkReason.NEWER_SCHEMA, 4),
            "cursor" to "${account.now}",
        )
        assertEquals(expected, changed)

        edit(version(grade, 1), version(ada, 1))
        assertEquals(emptyMap(), changesOf { assertPull(isNews = false) }, "still in the overlap")
        world.worker().push()
        assertEquals(PENDING, snapshot()[entry(grade.key)])
        assertEquals(alive(version(ada, 1), 4), snapshot()[known(ada.key)], "sent")
    }

    /** Applied by an old app version, which left the entry; the teacher graded again before the update. */
    @Test
    fun a_parked_tombstone_does_not_delete_what_was_made_again() = listOf(true, false).forEach { isInOverlap ->
        syncedTest {
            val grade = SyncRowSamples.criterionGrade
            val again = version(grade, 1)
            account.delete(grade.key, rev = 4)
            assertPull()
            parkAsAppliedByOldApp(grade.key, isInOverlap)
            edit(again)
            val changed = changesOf { assertPull(isNews = false) }
            assertEquals(mapOf(parked(grade.key) to GONE), changed, "no longer held")
            assertTrue(stored(again))
            assertEquals(PENDING, snapshot()[entry(grade.key)])

            world.worker().push()
            assertEquals(alive(again, 5), snapshot()[known(grade.key)])
        }
    }

    /** Its content may have fields that only the next app version can read, and #113 brings the class back from them. */
    @Test
    fun a_class_tombstone_of_a_newer_schema_is_held_until_the_app_knows_it() = syncedTest {
        val club = SyncItem.SchoolClass("k0", "Club", archived = false, sortKey = 1)
        account.delete(club.key, rev = 4, kept = club, schema = 2)
        assertPull()
        assertEquals(dead(4, base = club), snapshot()[known(club.key)])
        assertEquals(waits(ParkReason.NEWER_SCHEMA, 4), snapshot()[parked(club.key)])
        val member = key(SyncCollectionType.ClassMembers, "k0", "ben")
        assertEquals(mapOf(entry(member) to PENDING), changesOf { assertPull(isNews = false) }, "its only member goes one pull later")
        assertEquals(emptyMap(), changesOf { assertPull(isNews = false) })

        val again = version(club, 1) as SyncItem.SchoolClass
        edit(again)
        val full = club.copy(name = "Club with all fields")
        account.delete(club.key, rev = 4, kept = full)
        parkAsAppliedByOldApp(club.key, isInOverlap = false)
        val changed = changesOf { assertPull(isNews = false) }
        assertEquals(mapOf(known(club.key) to dead(4, base = full), parked(club.key) to GONE), changed)
        assertTrue(stored(again))
        assertEquals(PENDING, snapshot()[entry(club.key)])
    }

    @Test
    fun a_refused_tombstone_of_a_newer_schema_is_tried_with_every_pull() = syncedTest {
        val grade = SyncRowSamples.criterionGrade.key
        account.delete(grade, rev = 4, schema = 2)
        world.driver.failOn = "DELETE FROM criterion_grade"
        val refused = changesOf { assertPull() }
        assertEquals(mapOf(parked(grade) to waits(ParkReason.NEWER_SCHEMA, 4), "cursor" to "${account.now}"), refused)

        world.driver.failOn = null
        val changed = changesOf { assertPull() }
        assertEquals(mapOf(row(grade) to GONE, known(grade) to dead(4)), changed, "applied, and still held")
    }

    /** The row on the server with an entry as an app left it that did not know its `s`. */
    private suspend fun PullTestDevice.parkAsAppliedByOldApp(key: RowKey, isInOverlap: Boolean) = world.inStore {
        state.setCursor(if (isInOverlap) account.now else account.now + OVERLAP)
        val source = account.row(key)
        val rev = source.getValue("rev").jsonPrimitive.long
        parkedRows.park(ParkedRow(ServerAccount.encoded(key), rev, source.toString(), ParkReason.NEWER_SCHEMA, "6"))
    }

    /** A child without its parent waits for that reason, and only then for a newer app. */
    @Test
    fun a_row_of_a_newer_schema_waits_for_its_parent_first() = syncedTest {
        val grade = SyncItem.Grade("g7a", "1", 0.9, scaleId = "g7", sortKey = 1)
        account.put(grade, rev = 2, schema = 2)
        assertPull()
        assertEquals(waits(ParkReason.MISSING_PARENT, 2), snapshot()[parked(grade.key)])
        account.put(SyncItem.GradeScale("g7", "Late", 10.0, sortKey = 30), rev = 1)
        assertPull()
        assertTrue(stored(grade))
        assertEquals(waits(ParkReason.NEWER_SCHEMA, 2), snapshot()[parked(grade.key)])
        assertEquals(listOf("grades MISSING_PARENT", "grades NEWER_SCHEMA"), reports)
    }

    // The report

    @Test
    fun the_report_has_no_key_and_no_text() = emptyTest {
        betweenGoodRows {
            putBroken("students~zoe-secret") { it }
            putBroken("Zoe-secret") { it }
            put(SyncRowSamples.member, rev = 1)
        }
        assertPull()
        assertEquals(setOf("students UNDECODABLE", "unknown UNDECODABLE", "classMembers MISSING_PARENT"), reports.toSet())
    }

    @Test
    fun nothing_is_reported_if_the_page_was_not_stored() = syncedTest {
        account.put(SyncItem.Grade("g7a", "1", 0.9, scaleId = "g7", sortKey = 1), rev = 2)
        world.driver.failOn = "UPDATE sync_state SET cursor"
        assertTrue(pull().isLeft())
        assertEquals(emptyList(), reports)
    }

    @Test
    fun another_reason_is_reported_again() = syncedTest {
        val grade = SyncItem.Grade("g7a", "1", 0.9, scaleId = "g7", sortKey = 1)
        account.put(grade, rev = 2)
        assertPull()
        account.put(SyncItem.GradeScale("g7", "Late", 10.0, sortKey = 30), rev = 1)
        world.driver.failOn = "INSERT INTO grade "
        assertPull()
        assertEquals(listOf("grades MISSING_PARENT", "grades REFUSED"), reports)
        assertEquals(waits(ParkReason.REFUSED, 2), snapshot()[parked(grade.key)])
    }

    private companion object {
        /** More than the 10 s of a pull, and no more than the time between two writes of [ServerAccount]. */
        const val OVERLAP = 20_000L
    }
}
