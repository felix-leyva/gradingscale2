package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.GONE
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.PENDING
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.SET_ASIDE
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.alive
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.dead
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.entry
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.known
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.setAside
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricPart
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Line 3 of the merge table for a rubric (§7.3): what is stored, what `sync_row` becomes and what will be sent. As in
 * [MergeTableTest] each test names all that the pull changed; the other rubric of the samples has to stay as it was.
 */
class RubricMergeTableTest {
    /** r1 has the levels l1 and l2 and texts on (c1a, l1) and (c2, l2); r2 has the grades g1a and g1b as levels. */
    private val base = SyncRowSamples.rubric
    private val onScale = SyncItem.Rubric(SyncRowSamples.rubric2, sortKey = 1)
    private val otherGrade = "g0a"

    private fun SyncItem.Rubric.with(change: Rubric.() -> Rubric) = copy(rubric = rubric.change())

    /** The cell gets [text]; null removes it. */
    private fun Rubric.withText(criterionId: String, levelKey: String, text: String?): Rubric {
        val others = descriptors.filterNot { it.criterionId == criterionId && it.levelKey == levelKey }
        return copy(descriptors = (others + listOfNotNull(text?.let { Descriptor(id, criterionId, levelKey, it) })).toPersistentList())
    }

    private suspend fun PullTestDevice.pullOf(server: SyncItem, rev: Long = 4) = changesOf {
        account.put(server, rev)
        assertPull()
    }

    private suspend fun PullTestDevice.fail(item: SyncItem) =
        world.inStore { changes.settle(item.key, SyncableStatus.FAILED, "REFUSED") }

    private fun PullTestDevice.serverIsKnown(server: SyncItem, rev: Long = 4) =
        mapOf(known(server.key) to alive(server, rev), "cursor" to "${account.now}")

    private fun stored(item: SyncItem) = row(item.key) to ContentHash.of(item)

    /** The pull of [server] changed what it always changes, and [others]. */
    private suspend fun PullTestDevice.assertPulled(server: SyncItem, others: Map<String, String>, rev: Long = 4, message: String = "") {
        val changed = pullOf(server, rev)
        assertEquals(serverIsKnown(server, rev) + others, changed, message)
    }

    private suspend fun PullTestDevice.assertStatus(status: String?, item: SyncItem) = assertEquals(status, snapshot()[entry(item.key)])

    /** One part of a rubric, as this device and as another one changes it. */
    private class Part(val name: String, val told: RubricPart?, val here: Rubric.() -> Rubric, val there: Rubric.() -> Rubric)

    /** What the teacher reads about r1, whose name is now [name]. */
    private fun combined(name: String, taken: List<RubricPart> = emptyList(), overruled: List<RubricPart> = emptyList()) =
        listOf("combined rubrics~r1 ($name): took $taken, overruled $overruled").filterNot { taken.isEmpty() && overruled.isEmpty() }

    private val third = 1.0 / 3
    private val content = base.rubric.criteria.first()
    private val style = base.rubric.criteria.last()

    private val parts = listOf(
        Part("name", RubricPart.Name, { copy(name = "Here") }, { copy(name = "There") }),
        Part("subject", RubricPart.Subject, { copy(subject = "Here") }, { copy(subject = null) }),
        Part("subject", RubricPart.Subject, { copy(subject = null) }, { copy(subject = "There") }),
        Part(
            name = "levels",
            told = RubricPart.Levels,
            here = {
                val levels = persistentListOf(CustomLevel("l1", "Best", 0.7), CustomLevel("l2", "Fair", 0.3), CustomLevel("l3", "Low", 0.0))
                copy(gradeScaleId = "g0", levelMode = LevelMode.Custom(levels))
            },
            there = {
                val levels = persistentListOf(CustomLevel("l1", "1", 0.6), CustomLevel("l2", "2", 0.0))
                copy(gradeScaleId = "deleted", levelMode = LevelMode.OnePerGrade, deletedScaleLevels = levels)
            },
        ),
        Part("draft", null, { copy(isDraft = true) }, { copy(isDraft = true) }),
        Part(
            name = "criteria",
            told = RubricPart.Criteria,
            here = {
                val added = Criterion("c3", "Added", third)
                copy(criteria = persistentListOf(style.copy(weight = third), added, content.copy(weight = third)))
            },
            there = { copy(criteria = persistentListOf(content.copy(weight = 0.3), style.copy(name = "Form", weight = 0.7))) },
        ),
        Part("text", RubricPart.Descriptors, { withText("c1b", "l1", "Here") }, { withText("c1b", "l1", "There") }),
        Part("removed text", RubricPart.Descriptors, { withText("c1a", "l1", null) }, { withText("c1a", "l1", "There") }),
    )

    @Test
    fun each_part_changed_on_one_side_is_taken() = parts.forEach { ours ->
        parts.filter { it.name != ours.name }.forEach { theirs ->
            syncedTest {
                edit(base.with(ours.here))
                val server = base.with(theirs.there)
                val changed = pullOf(server)
                val merged = base.with(ours.here).with(theirs.there)
                assertEquals(serverIsKnown(server) + stored(merged), changed, "${ours.name} here, ${theirs.name} there")
                assertEquals(combined(merged.rubric.name, taken = listOfNotNull(theirs.told)), notices(), "${ours.name}, ${theirs.name}")
                assertStatus(PENDING, base)
            }
        }
    }

    /** The other part makes sure that the local version is also written, not only left alone. */
    @Test
    fun each_part_changed_on_both_sides_keeps_local() = parts.filter { it.name != "draft" }.forEach { part ->
        val other = parts.first { it.name == if (part.name == "name") "draft" else "name" }
        syncedTest {
            val local = base.with(part.here)
            edit(local)
            val server = base.with(part.there)
            assertPulled(server, emptyMap(), message = part.name)
            assertEquals(ContentHash.of(local), snapshot()[row(base.key)])
            assertStatus(PENDING, base)
            assertEquals(combined(local.rubric.name, overruled = listOfNotNull(part.told)), notices())
        }
        syncedTest {
            edit(base.with(part.here))
            val server = base.with(part.there).with(other.there)
            assertPulled(server, mapOf(stored(base.with(part.here).with(other.there))), message = part.name)
            assertStatus(PENDING, base)
            val name = base.with(part.here).with(other.there).rubric.name
            assertEquals(combined(name, listOfNotNull(other.told), listOfNotNull(part.told)), notices())
        }
    }

    @Test
    fun the_place_in_the_list_and_the_source_are_merged_too() = syncedTest {
        edit(base.with { copy(name = "Here") })
        val server = base.copy(sortKey = 77, sourceShareId = null)
        assertPulled(server, mapOf(stored(server.with { copy(name = "Here") })))
        assertStatus(PENDING, base)
        assertEquals(emptyList(), storedNotices(), "nothing that the teacher edits")
    }

    // Texts whose place is gone

    @Test
    fun texts_of_a_removed_criterion_are_gone_the_others_stay() = syncedTest {
        edit(base.with { withText("c2", "l2", "Edited").withText("c1b", "l2", "New") })
        val server = base.with { withText("c2", "l2", null).copy(criteria = persistentListOf(content.copy(weight = 1.0))) }
        val changed = pullOf(server)
        val lostKey = key(SyncCollectionType.CriterionGrades, "e1", ADA, "c2")
        val lostGrade = mapOf(row(lostKey) to GONE, entry(lostKey) to PENDING, setAside(lostKey) to SET_ASIDE)
        assertEquals(serverIsKnown(server) + stored(server.with { withText("c1b", "l2", "New") }) + lostGrade, changed)
        assertStatus(PENDING, base)
    }

    @Test
    fun texts_of_removed_criteria_and_levels_are_gone_the_others_stay() = syncedTest {
        val local = base.with {
            withText("c2", "l2", null).copy(levelMode = LevelMode.Custom(persistentListOf(CustomLevel("l1", "Good", 0.0))))
        }
        edit(local)
        val server = base.with { withText("c2", "l2", "Edited").withText("c2", "l1", "New") }
        assertPulled(server, mapOf(stored(local.with { withText("c2", "l1", "New") })))
        assertStatus(PENDING, base)
    }

    @Test
    fun texts_of_another_scale_are_gone_if_both_scales_are_stored() = syncedTest {
        edit(onScale.with { withText("d1", "g1a", "Edited") })
        val server = onScale.with { withText("d1", "g1a", null).copy(gradeScaleId = "g0").withText("d1", otherGrade, "New") }
        assertPulled(server, mapOf(stored(server), entry(onScale.key) to GONE))
    }

    /** Nobody can name the levels of the new scale, but the text is on one of another scale: no screen would show it. */
    @Test
    fun a_text_of_the_old_scale_is_gone_if_the_new_one_is_unknown() = syncedTest {
        edit(onScale.with { withText("d1", "g1a", "Edited") })
        val server = onScale.with { withText("d1", "g1a", null).copy(gradeScaleId = "unknown").withText("d1", "u1", "New") }
        assertPulled(server, mapOf(stored(server), entry(onScale.key) to GONE))
    }

    /** With a text of the old scale left in it, the rubric would not count as one on the new scale (#426). */
    @Test
    fun the_levels_are_copied_after_such_a_merge() = syncedTest {
        edit(onScale.with { copy(name = "Here").withText("d1", "g1a", "Edited") })
        val server = onScale.with { withText("d1", "g1a", null).copy(gradeScaleId = "late") }
        val merged = server.with { copy(name = "Here") }
        assertPulled(server, mapOf(stored(merged)))
        assertStatus(PENDING, onScale)

        val late = listOf(SyncItem.GradeScale("late", "Late", 10.0, sortKey = 30), SyncItem.Grade("u1", "A", 0.0, "late", sortKey = 31))
        account.batch { late.forEach { put(it, rev = 1) } }
        assertPull()
        val changed = changesOf {
            account.batch { late.forEach { delete(it.key, rev = 2) } }
            assertPull()
        }
        val withLevels = merged.with { copy(deletedScaleLevels = persistentListOf(CustomLevel("u1", "A", 0.0))) }
        val deleted = late.flatMap { listOf(row(it.key) to GONE, known(it.key) to dead(2)) }
        assertEquals(deleted.toMap() + stored(withLevels) + ("cursor" to "${account.now}"), changed)
        assertStatus(PENDING, onScale)
    }

    @Test
    fun a_text_for_a_grade_of_the_same_page_stays() = syncedTest {
        edit(onScale.with { copy(name = "Here") })
        val added = SyncItem.Grade("g0b", "B", 0.0, scaleId = "g0", sortKey = 20)
        val server = onScale.with { copy(gradeScaleId = "g0", descriptors = persistentListOf()).withText("d1", "g0b", "New") }
        val changed = changesOf {
            account.batch {
                put(server, rev = 4)
                put(added, rev = 1)
            }
            assertPull()
        }
        val expected = serverIsKnown(server) + stored(server.with { copy(name = "Here") }) + stored(added) +
            (known(added.key) to alive(added, 1))
        assertEquals(expected, changed)
        assertStatus(PENDING, onScale)
    }

    @Test
    fun a_scale_deleted_elsewhere_leaves_its_levels_in_the_merged_rubric() = syncedTest {
        edit(onScale.with { copy(name = "Here") })
        val copies = persistentListOf(CustomLevel("g1a", "1+", 0.81), CustomLevel("g1b", "2", 0.0))
        val server = onScale.with { copy(deletedScaleLevels = copies) }
        val deleted = listOf(SyncRowSamples.scale.key, SyncRowSamples.grade.key, key(SyncCollectionType.Grades, "g1b"))
        val changed = changesOf {
            account.batch {
                put(server, rev = 4)
                deleted.forEach { delete(it, rev = 4) }
            }
            assertPull()
        }
        val expected = serverIsKnown(server) + stored(server.with { copy(name = "Here") }) +
            deleted.flatMap { listOf(row(it) to GONE, known(it) to dead(4)) }
        assertEquals(expected, changed, "with its text on g1a, and no row is parked as in use")
        assertStatus(PENDING, onScale)
    }

    // What is sent

    @Test
    fun a_result_equal_to_the_server_sends_nothing() = syncedTest {
        edit(base.with { copy(name = "Same") })
        val server = base.with { copy(name = "Same").withText("c1b", "l1", "There") }
        assertPulled(server, mapOf(stored(server), entry(base.key) to GONE))
    }

    /** A merge would drop the text on l2, and with that send a rubric on which both devices agree. */
    @Test
    fun the_same_change_on_both_sides_is_not_merged() = syncedTest {
        val same = base.with { copy(levelMode = LevelMode.Custom(persistentListOf(CustomLevel("l1", "Good", 0.0)))) }
        edit(same)
        world.driver.writes.clear()
        assertPulled(same, mapOf(entry(base.key) to GONE))
        assertTrue(world.driver.writes.none { "UPDATE rubric" in it }, "nothing is written")
        assertEquals(emptyList(), storedNotices())
    }

    @Test
    fun a_failed_entry_becomes_pending_only_with_new_content() {
        syncedTest {
            edit(base.with { copy(name = "Here") })
            fail(base)
            val server = base.with { copy(subject = "There") }
            val merged = server.with { copy(name = "Here") }
            assertPulled(server, mapOf(stored(merged), entry(base.key) to PENDING))
        }
        syncedTest {
            edit(base.with { copy(name = "Here") })
            fail(base)
            val server = base.with { copy(name = "There") }
            assertPulled(server, emptyMap())
            assertStatus("FAILED by REFUSED", base)
        }
    }

    /** The evaluation comes after the rubric. Grades on criteria that stay are written by nobody. */
    @Test
    fun capture_is_off_again_after_a_merge() = syncedTest {
        edit(base.with { copy(name = "Here") })
        val server = base.with { copy(criteria = persistentListOf(content.copy(weight = 0.3), style.copy(weight = 0.7))) }
        val exam = version(SyncRowSamples.evaluation, 1)
        val changed = changesOf {
            account.batch {
                put(server, rev = 4)
                put(exam, rev = 4)
            }
            assertPull()
        }
        val expected = serverIsKnown(server) + stored(server.with { copy(name = "Here") }) + stored(exam) +
            (known(exam.key) to alive(exam, 4))
        assertEquals(expected, changed)
        assertEquals("true", snapshot()["capture"], "on after the page, for the teacher's own changes")
    }

    // The base

    @Test
    fun an_unusable_base_keeps_local() {
        val unusable: Map<String, suspend PullTestDevice.() -> Unit> = mapOf(
            "unknown" to { world.driver.sql("DELETE FROM sync_row WHERE collection = 'rubrics' AND k1 = 'r1'") },
            "damaged" to { world.driver.sql("UPDATE sync_row SET body = '{' WHERE collection = 'rubrics' AND k1 = 'r1'") },
            "deleted" to {
                world.inStore { knownRows.put(KnownRow(base.key, rev = 3, isDeleted = true, hash = null, base = null)) }
            },
            // As `BatchConfirmer` leaves it if it cannot read the stored body of the batch.
            "confirmed without a body" to {
                val row = KnownRow(base.key, rev = 3, isDeleted = false, hash = ContentHash.of(base), base = null)
                world.inStore { knownRows.put(row) }
            },
        )
        unusable.forEach { (name, damage) ->
            syncedTest {
                val local = base.with { copy(name = "Here") }
                edit(local)
                damage()
                val server = base.with { copy(subject = "There") }
                assertPulled(server, emptyMap(), message = name)
                assertEquals(ContentHash.of(local), snapshot()[row(base.key)], name)
                assertStatus(PENDING, base)
                assertEquals(combined("Here", overruled = listOf(RubricPart.Name, RubricPart.Subject)), notices(), name)
            }
        }
    }

    @Test
    fun a_second_pull_before_the_push_merges_against_the_last_server_row() {
        val subjectOf4 = base.with { copy(subject = "Four") }
        syncedTest {
            edit(base.with { copy(name = "Here") })
            pullOf(subjectOf4)
            val server = base.with { copy(subject = "Five").withText("c1a", "l1", "Five") }
            assertPulled(server, mapOf(stored(server.with { copy(name = "Here") })), rev = 5)
            assertStatus(PENDING, base)
        }
        syncedTest {
            edit(base.with { copy(name = "Here") })
            pullOf(subjectOf4)
            val changed = pullOf(base, rev = 5)
            assertEquals(serverIsKnown(base, 5) + stored(base.with { copy(name = "Here") }), changed, "taken back there and here")
            assertStatus(PENDING, base)
        }
    }

    // What the teacher is told

    @Test
    fun a_second_merge_adds_its_parts_until_the_first_is_seen() = syncedTest {
        edit(base.with { copy(name = "Here") })
        pullOf(base.with { copy(subject = "Four") })
        val server = base.with { copy(name = "Five", subject = "Four") }
        pullOf(server, rev = 5)
        assertEquals(combined("Here", listOf(RubricPart.Subject), listOf(RubricPart.Name)), notices())
        assertEquals(listOf("2 laptop"), storedNotices())
        assertPull(isNews = false)
        assertEquals(listOf("2 laptop"), storedNotices(), "the same row again tells nothing")

        assertTrue(world.notices.markSeen(setOf(2L)).isSome())
        pullOf(server.with { withText("c1b", "l1", "Six") }, rev = 6)
        assertEquals(combined("Here", listOf(RubricPart.Descriptors)), notices())
    }

    @Test
    fun a_merge_that_is_refused_tells_nothing_until_it_is_done() = syncedTest {
        edit(base.with { copy(name = "Here") })
        account.put(base.with { copy(subject = "There") }, rev = 4)
        world.driver.failOn = "UPDATE rubric"
        assertPull()
        assertEquals(alive(base, 3), snapshot()[known(base.key)], "still the base of the merge")
        assertEquals(emptyList(), storedNotices())

        world.driver.failOn = null
        assertPull()
        assertEquals(combined("Here", listOf(RubricPart.Subject)), notices())
    }

    /** Only a rubric is merged. */
    @Test
    fun another_row_that_keeps_local_tells_nothing() = syncedTest {
        edit(version(SyncRowSamples.student, 1))
        pullOf(version(SyncRowSamples.student, 2))
        assertStatus(PENDING, SyncRowSamples.student)
        assertEquals(emptyList(), storedNotices())
    }

    // Grades

    /** Nothing in the page tells that the other device knew one of them. */
    @Test
    fun a_merge_that_takes_the_server_tree_sets_grades_aside_like_line_1() = listOf(true, false).forEach { isMerged ->
        syncedTest {
            val clean = SyncRowSamples.criterionGrade
            val edited = SyncRowSamples.all.first { it is SyncItem.CriterionGrade && it.studentId == "ben" }
            val unknown = SyncItem.CriterionGrade("e3", ADA, "c1a", "l1", exactPercent = 0.6)
            edit(version(edited, 1), unknown)
            if (isMerged) edit(base.with { copy(name = "Here") })

            val order = content.subCriteria.last()
            val server = base.with {
                copy(criteria = persistentListOf(content.copy(subCriteria = persistentListOf(order.copy(weight = 1.0))), style))
                    .withText("c1a", "l1", null)
            }
            val rubric = if (isMerged) server.with { copy(name = "Here") } else server
            val lost = listOf(clean, edited, unknown).associate { row(it.key) to GONE } +
                listOf(clean, edited, unknown).associate { setAside(it.key) to SET_ASIDE } +
                mapOf(entry(clean.key) to PENDING, entry(unknown.key) to GONE)
            assertPulled(server, lost + stored(rubric), message = "the grades on c1b and c2 stay")
            assertStatus(PENDING, edited)
            assertStatus(PENDING.takeIf { isMerged }, base)
            val taken = combined("Here", listOf(RubricPart.Criteria)).takeIf { isMerged }.orEmpty()
            assertEquals(taken, notices().filterNot { it.startsWith("aside rubrics~r1") }, "beside the one about the grades")
            assertEquals(1 + taken.size, notices().size)
        }
    }
}
