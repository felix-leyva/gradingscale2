package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.store
import de.felixlf.gradingscale2.db.OldDatabase.storedScales
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.db.ReleasedGradeScales.oldUuid
import de.felixlf.gradingscale2.entities.daos.GradeScaleDaoImpl
import de.felixlf.gradingscale2.entities.daos.JoinGradeScaleMapper
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * 5.sqm and 6.sqm on real data of teachers (#97). `store` seeds what earlier versions stored; the expectations are written
 * against ids, not against the SQL.
 */
class BuiltInScaleIdMigrationTest {
    private val released = ReleasedGradeScales.old
    private val grundschule = released[0]
    private val letters = released[6]
    private val sep = released[9]

    private fun scaleDao(driver: SqlDriver) =
        GradeScaleDaoImpl(Database(driver).gradeScaleQueries, SqlTestDispatchers, JoinGradeScaleMapper { _, _, _ -> })

    private fun StoredScale.withNewIds(): StoredScale =
        copy(id = "builtin-$id", grades = grades.mapIndexed { slot, grade -> grade.copy(uuid = "builtin-$id-$slot") })

    private fun StoredScale.toModel() = GradeScale(
        id = id,
        gradeScaleName = name,
        totalPoints = totalPoints,
        grades = grades.map { Grade(it.name, it.percentage, id, name, it.uuid) }.toPersistentList(),
    )

    private fun StoredScale.changeGrade(slot: Int, change: (StoredGrade) -> StoredGrade): StoredScale =
        copy(grades = grades.mapIndexed { index, grade -> if (index == slot) change(grade) else grade })

    /** What a schema 5 database with [scales] holds after the upgrade. */
    private fun migrated(vararg scales: StoredScale): List<StoredScale> = runBlocking {
        OldDatabase.create(version = 5).use { driver ->
            driver.store(scales.toList())
            DatabaseSchemaInitializer(driver).initSchema()
            assertTrue(driver.rows("PRAGMA foreign_key_check").isEmpty())
            driver.storedScales()
        }
    }

    private fun assertLeftAlone(vararg scales: StoredScale) = assertEquals(scales.toList(), migrated(*scales))

    @Test
    fun released_scales_have_the_ids_the_scheme_says() {
        assertEquals(10, released.size)
        assertEquals(158, released.sumOf { it.grades.size })
        assertEquals(released.map { it.withNewIds() }, ReleasedGradeScales.withFixedIds)
    }

    @Test
    fun every_old_version_migrates() = (1L..5L).forEach { version ->
        runBlocking {
            OldDatabase.create(version).use { driver ->
                val hasRubrics = version >= 4L
                val scales = if (hasRubrics) OldRubricWorld.scales else released
                driver.store(scales)
                driver.sql("INSERT INTO weighted_grade (id, percentage, weight) VALUES ('w-z', 0.8, 2.0), ('w-a', 0.5, 1.0)")
                if (hasRubrics) OldRubricWorld.store(driver, version)

                DatabaseSchemaInitializer(driver).initSchema()

                assertEquals("15", driver.value("PRAGMA user_version"), "from $version")
                assertEquals("1", driver.value("SELECT COUNT(*) FROM built_in_scales_created"), "from $version")
                assertEquals("0", driver.value("SELECT COUNT(*) FROM syncable"), "from $version")
                assertEquals("0", driver.value("SELECT capture FROM sync_state"), "from $version")
                assertTrue(driver.rows("SELECT name FROM sqlite_master WHERE name LIKE 'migration_%'").isEmpty(), "from $version")
                assertTrue(driver.rows("PRAGMA foreign_key_check").isEmpty(), "from $version")
                assertEquals(scales.map { it.withNewIds().toModel() }, scaleDao(driver).getGradeScales().first(), "from $version")
                assertEquals(listOf("w-z", "w-a"), driver.rows("SELECT id FROM weighted_grade ORDER BY rowid").map { it["id"] })
                if (hasRubrics) assertRubricsReadBack(driver, version)
            }
        }
    }

    private suspend fun assertRubricsReadBack(driver: JdbcSqliteDriver, version: Long) {
        val daos = SqlClassesDaosFactory.create(driver, initializeSchema = false)
        val rubrics = daos.rubricDao.getRubrics().first().associateBy { it.id }
        assertEquals(listOf("r-grades", "r-custom", "r-deleted", "r-kept", "r-unknown"), rubrics.keys.toList(), "from $version")
        assertEquals(
            listOf("builtin-0", "builtin-6", "3", "builtin-1", "gone"),
            rubrics.values.map { it.gradeScaleId },
            "from $version",
        )
        assertEquals(
            grundschule.grades.mapIndexed { slot, grade -> "builtin-0-$slot" to "Text for ${grade.name}" }.toSet(),
            rubrics.getValue("r-grades").descriptors.map { it.levelKey to it.text }.toSet(),
        )
        assertEquals(listOf("level-good"), rubrics.getValue("r-custom").descriptors.map { it.levelKey })
        val deleted = rubrics.getValue("r-deleted")
        assertEquals((0..5).map { oldUuid(OldRubricWorld.DELETED_SCALE, it) }, deleted.deletedScaleLevels.map { it.id })
        assertEquals(listOf(oldUuid(OldRubricWorld.DELETED_SCALE, 1)), deleted.descriptors.map { it.levelKey })
        assertEquals(listOf("builtin-1-0", "builtin-1-1", "builtin-1-2"), rubrics.getValue("r-kept").deletedScaleLevels.map { it.id })
        assertEquals(
            setOf(
                CriterionGrade("e1", "e1/s1", "c-r-grades", "builtin-0-1", null),
                CriterionGrade("e1", "e1/s2", "c-r-grades", "builtin-0-5", 1.5),
                CriterionGrade("e2", "e1/s1", "c-r-custom", "level-basic", 0.25),
                CriterionGrade("e2", "e1/s2", "c-r-custom", "level-good", null),
            ),
            daos.gradeDao.getGradesForEvaluations(listOf("e1", "e2")).first().toSet(),
            "from $version",
        )
    }

    /** Android upgrades with foreign keys off, the other platforms with them on; always inside one transaction. */
    @Test
    fun only_ids_change_with_foreign_keys_off_and_on() = listOf(false, true).forEach { foreignKeys ->
        runBlocking {
            OldDatabase.create(version = 6, foreignKeys = foreignKeys).use { driver ->
                driver.store(OldRubricWorld.scales)
                OldRubricWorld.store(driver, version = 6)
                val before = driver.dump()

                Database(driver).transaction { Database.Schema.migrate(driver, 6, 7).await() }

                assertEquals(before.withExpectedIds(), driver.dump(), "foreignKeys=$foreignKeys")
                driver.sql("PRAGMA foreign_keys = ON")
                assertTrue(driver.rows("PRAGMA foreign_key_check").isEmpty())
            }
        }
    }

    private fun Map<String, List<Map<String, String?>>>.withExpectedIds(): Map<String, List<Map<String, String?>>> {
        val scaleIds = OldRubricWorld.scales.associate { it.id to "builtin-${it.id}" }
        val gradeIds = OldRubricWorld.scales
            .flatMap { scale -> scale.grades.mapIndexed { slot, grade -> grade.uuid to "builtin-${scale.id}-$slot" } }
            .toMap()
        val columns = mapOf(
            "grade_scale" to mapOf("id" to scaleIds),
            "grade" to mapOf("uuid" to gradeIds, "scale_id" to scaleIds),
            "rubric" to mapOf("grade_scale_id" to scaleIds),
            "criterion_grade" to mapOf("level_key" to gradeIds),
            "descriptor" to mapOf("level_key" to gradeIds),
            "custom_level" to mapOf("id" to gradeIds),
        )
        return mapValues { (table, rows) ->
            rows.map { row -> row.mapValues { (column, value) -> columns[table]?.get(column)?.get(value) ?: value } }
        }
    }

    /** Guards the copy in 6.sqm, umlauts included. The fresh install is one of the versions up to 2.0.1: later ones ship other scales. */
    @Test
    fun an_untouched_upgraded_database_equals_a_fresh_install() = runBlocking {
        val fresh = SqlClassesDaosFactory.inMemoryDriver().use { driver ->
            DatabaseSchemaInitializer(driver).initSchema()
            val scales = ReleasedGradeScales.withFixedIds.map { it.toModel() }.toImmutableList()
            assertTrue(scaleDao(driver).createBuiltInGradeScales(scales).isSome())
            driver.dump()
        }
        OldDatabase.create(version = 5).use { driver ->
            driver.store(released)
            DatabaseSchemaInitializer(driver).initSchema()
            val upgraded = driver.dump()
            listOf("grade_scale", "grade", "built_in_scales_created").forEach { assertEquals(fresh[it], upgraded[it], it) }
        }
    }

    @Test
    fun running_the_mapping_again_changes_nothing() = runBlocking {
        OldDatabase.create(version = 5).use { driver ->
            val imported = letters.copy(id = "11", grades = letters.grades.map { it.copy(uuid = "import-${it.uuid}") })
            driver.store(OldRubricWorld.scales + imported)
            OldRubricWorld.store(driver, version = 5)
            DatabaseSchemaInitializer(driver).initSchema()
            val once = driver.dump()

            Database(driver).transaction { Database.Schema.migrate(driver, 6, 7).await() }

            assertEquals(once, driver.dump())
        }
    }

    @Test
    fun a_renamed_scale_keeps_the_name_of_the_teacher() {
        val renamed = grundschule.copy(name = "My class")

        assertEquals(listOf(renamed.withNewIds()), migrated(renamed))
    }

    @Test
    fun edited_grades_take_their_slot_and_keep_the_values_of_the_teacher() {
        val edited = grundschule
            .changeGrade(1) { it.copy(percentage = 0.79) }
            .changeGrade(3) { it.copy(name = "vier") }

        assertEquals(listOf(edited.withNewIds()), migrated(edited))
    }

    @Test
    fun grades_that_are_new_or_changed_twice_keep_their_uuid() {
        val added = StoredGrade("added", "2+", 0.85)
        val edited = grundschule.changeGrade(2) { StoredGrade(it.uuid, "drei", 0.6) }.let { it.copy(grades = it.grades + added) }

        val expected = grundschule.withNewIds().grades
            .mapIndexed { slot, grade -> if (slot == 2) StoredGrade(oldUuid(0, 2), "drei", 0.6) else grade } + added
        assertEquals(listOf(grundschule.copy(id = "builtin-0", grades = expected)), migrated(edited))
    }

    @Test
    fun a_removed_grade_leaves_its_slot_unused() {
        val edited = grundschule.copy(grades = grundschule.grades.filterIndexed { slot, _ -> slot != 1 })

        val expected = grundschule.withNewIds().let { scale -> scale.copy(grades = scale.grades.filterIndexed { slot, _ -> slot != 1 }) }
        assertEquals(listOf(expected), migrated(edited))
    }

    @Test
    fun of_two_grades_with_one_name_the_untouched_one_takes_the_slot() {
        val other = StoredGrade("0-first-in-every-order", "A", 0.95)
        val edited = letters.copy(grades = listOf(other) + letters.grades)

        assertEquals(listOf(letters.withNewIds().let { it.copy(grades = listOf(other) + it.grades) }), migrated(edited))
    }

    @Test
    fun of_two_equally_good_grades_the_lowest_uuid_takes_the_slot() {
        val higher = StoredGrade("b-stored-first", "A", 0.95)
        val lower = StoredGrade("a-stored-later", "A", 0.94)
        val edited = letters.copy(grades = listOf(higher) + letters.grades.drop(1) + lower)

        val expected = listOf(higher) + letters.withNewIds().grades.drop(1) + lower.copy(uuid = "builtin-6-0")
        assertEquals(listOf(letters.copy(id = "builtin-6", grades = expected)), migrated(edited))
    }

    @Test
    fun of_a_scale_stored_twice_both_copies_stay_and_one_takes_the_slots() {
        val copies = letters.grades.mapIndexed { slot, grade -> grade.copy(uuid = if (slot % 2 == 0) "0-$slot" else "z-$slot") }
        val doubled = letters.copy(grades = letters.grades + copies)

        val expected = letters.grades.mapIndexed { slot, grade -> if (slot % 2 == 0) grade else grade.copy(uuid = "builtin-6-$slot") } +
            copies.mapIndexed { slot, grade -> if (slot % 2 == 0) grade.copy(uuid = "builtin-6-$slot") else grade }
        assertEquals(listOf(letters.copy(id = "builtin-6", grades = expected)), migrated(doubled))
    }

    /** "A" now starts where "B" did: the name says which grade it is, also where the percentage says another. */
    @Test
    fun the_name_of_a_grade_goes_before_its_percentage() {
        val edited = letters
            .changeGrade(0) { it.copy(percentage = 0.8) }
            .changeGrade(1) { it.copy(name = "B plus") }
        assertEquals(listOf(edited.withNewIds()), migrated(edited))

        val swapped = letters.changeGrade(0) { it.copy(percentage = 0.8) }.changeGrade(1) { it.copy(percentage = 0.9) }
        assertEquals(listOf(swapped.withNewIds()), migrated(swapped))
    }

    @Test
    fun a_scale_with_its_name_is_recognised_by_one_untouched_grade() {
        val edited = sep.copy(grades = listOf(StoredGrade("own-1", "Best", 0.95), sep.grades[4], StoredGrade("own-2", "Worst", 0.05)))

        val expectedGrades = edited.grades.map { if (it == sep.grades[4]) it.copy(uuid = "builtin-9-4") else it }
        val expected = edited.copy(id = "builtin-9", grades = expectedGrades)
        assertEquals(listOf(expected), migrated(edited))
    }

    @Test
    fun a_scale_with_its_name_is_recognised_when_every_threshold_moved() {
        val moved = letters.copy(grades = letters.grades.map { it.copy(percentage = it.percentage + 0.05) })

        assertEquals(listOf(moved.withNewIds()), migrated(moved))
    }

    @Test
    fun a_scale_with_its_name_is_recognised_when_every_grade_was_renamed() {
        val renamed = sep.copy(grades = sep.grades.map { it.copy(name = "Level ${it.name}") })

        assertEquals(listOf(renamed.withNewIds()), migrated(renamed))
    }

    /** Six shipped grades: three names and three percentages are left, never both on one grade. */
    @Test
    fun a_scale_with_its_name_needs_more_than_half_of_the_names_or_percentages() {
        fun edited(movedGrades: Int) = grundschule.copy(
            grades = grundschule.grades.mapIndexed { slot, grade ->
                if (slot < movedGrades) grade.copy(percentage = grade.percentage - 0.005) else grade.copy(name = "own ${grade.name}")
            },
        )

        assertLeftAlone(edited(movedGrades = 3))
        assertEquals(listOf(edited(movedGrades = 4).withNewIds()), migrated(edited(movedGrades = 4)))
        assertEquals(listOf(edited(movedGrades = 2).withNewIds()), migrated(edited(movedGrades = 2)))
    }

    @Test
    fun a_renamed_scale_needs_more_than_half_of_its_grades_untouched() {
        fun edited(untouchedGrades: Int) = grundschule.copy(
            name = "My class",
            grades = grundschule.grades.mapIndexed { slot, grade ->
                if (slot < untouchedGrades) grade else grade.copy(name = "own ${grade.name}")
            },
        )

        assertLeftAlone(edited(untouchedGrades = 3))
        assertEquals(listOf(edited(untouchedGrades = 4).withNewIds()), migrated(edited(untouchedGrades = 4)))
    }

    /** All names or all percentages of a renamed scale prove nothing: many scales have the grades 1 to 6. */
    @Test
    fun a_renamed_scale_is_not_recognised_by_names_or_percentages_alone() {
        assertLeftAlone(grundschule.copy(name = "Mine", grades = grundschule.grades.map { it.copy(percentage = it.percentage - 0.005) }))
        assertLeftAlone(grundschule.copy(name = "Mine", grades = grundschule.grades.map { it.copy(name = "own ${it.name}") }))
    }

    @Test
    fun grades_stored_twice_do_not_count_twice() {
        val half = grundschule.grades.take(3)

        assertLeftAlone(grundschule.copy(name = "My class", grades = half + half.map { it.copy(uuid = "copy-${it.uuid}") }))
    }

    @Test
    fun percentages_count_as_equal_within_the_tolerance_only() {
        fun shifted(by: Double) = grundschule.copy(
            name = "My class",
            grades = grundschule.grades.map { it.copy(percentage = it.percentage + by) },
        )

        assertEquals(listOf(shifted(5e-10).withNewIds()), migrated(shifted(5e-10)))
        assertLeftAlone(shifted(2e-9))
    }

    @Test
    fun own_and_imported_scales_stay_as_they_are() {
        assertLeftAlone(
            StoredScale("9", "SEP", listOf(StoredGrade("own", "Pass", 0.5))),
            StoredScale("1", "Mine", listOf(StoredGrade("g1", "good", 0.6), StoredGrade("g2", "bad", 0.0))),
            StoredScale("2", "Empty", emptyList()),
            StoredScale("3", released[3].name, emptyList()),
            grundschule.copy(id = "10"),
            letters.copy(id = "7", grades = letters.grades.map { it.copy(uuid = "import-${it.uuid}") }),
        )
    }

    /** What release 1.0 stored: other scales under the same ids. */
    @Test
    fun the_scales_of_release_1_0_stay_as_they_are() = runBlocking {
        val scales = listOf("Hamburg", "Berlin", "Munich").mapIndexed { index, name ->
            StoredScale(
                id = "$index",
                name = name,
                grades = (0..20).map { StoredGrade("${'U' - it}_${name}_$it", "${'U' - it}", it / 20.0) },
            )
        }
        OldDatabase.create(version = 1).use { driver ->
            driver.store(scales)
            DatabaseSchemaInitializer(driver).initSchema()
            assertEquals(scales, driver.storedScales())
        }
    }

    @Test
    fun damaged_scales_stay_as_they_are() {
        listOf(1.5, -0.1, Double.POSITIVE_INFINITY).forEach { percentage ->
            assertLeftAlone(grundschule.changeGrade(5) { it.copy(percentage = percentage) }, letters.copy(id = "5"))
        }
        listOf(0.0, -10.0, Double.POSITIVE_INFINITY).forEach { assertLeftAlone(grundschule.copy(totalPoints = it)) }
        assertEquals(listOf(grundschule.copy(totalPoints = 0.5).withNewIds()), migrated(grundschule.copy(totalPoints = 0.5)))
    }

    /** SQLite keeps text in a number column: it must neither match nor stop the upgrade. */
    @Test
    fun a_scale_with_text_as_a_number_stays_as_it_is() = runBlocking {
        OldDatabase.create(version = 5).use { driver ->
            driver.store(listOf(grundschule, letters))
            driver.sql("UPDATE grade SET percentage = 'much' WHERE uuid = '${oldUuid(0, 0)}'")
            driver.sql("UPDATE grade_scale SET total_points = 'many' WHERE id = '6'")

            DatabaseSchemaInitializer(driver).initSchema()

            assertEquals(listOf("0", "6"), driver.rows("SELECT id FROM grade_scale ORDER BY rowid").map { it["id"] })
            assertTrue(driver.rows("SELECT uuid FROM grade WHERE uuid LIKE 'builtin-%'").isEmpty())
        }
    }

    @Test
    fun a_failure_halfway_leaves_the_old_database_and_the_next_start_repeats_the_upgrade() = runBlocking {
        OldDatabase.create(version = 5).use { jdbc ->
            jdbc.store(OldRubricWorld.scales)
            OldRubricWorld.store(jdbc, version = 5)
            val before = jdbc.dump()
            val driver = FailingDriver(jdbc, failOn = "UPDATE descriptor SET level_key")

            assertFailsWith<IllegalStateException> { DatabaseSchemaInitializer(driver).initSchema() }

            assertEquals("5", jdbc.value("PRAGMA user_version"))
            assertEquals(before, jdbc.dump())

            driver.failOn = null
            DatabaseSchemaInitializer(driver).initSchema()
            assertEquals("15", jdbc.value("PRAGMA user_version"))
            assertEquals(OldRubricWorld.scales.map { it.withNewIds() }, jdbc.storedScales())
            assertNotEquals(before["descriptor"], jdbc.dump()["descriptor"])
        }
    }

    @Test
    fun an_empty_old_database_stays_seedable() = (1L..5L).forEach { version ->
        runBlocking {
            OldDatabase.create(version).use { driver ->
                DatabaseSchemaInitializer(driver).initSchema()
                assertEquals(false, scaleDao(driver).areBuiltInGradeScalesCreated().getOrNull(), "from $version")
            }
        }
    }

    /** Any data shows that the app was used, so scales that are missing were deleted by the teacher. */
    @Test
    fun a_database_with_any_data_is_never_seeded() = listOf(
        "INSERT INTO grade_scale (id, grade_scale_name) VALUES ('own', 'Mine')",
        "INSERT INTO rubric (id, name, grade_scale_id, level_mode_type) VALUES ('r1', 'Oral', '3', 'CUSTOM')",
        "INSERT INTO weighted_grade (id, percentage, weight) VALUES ('w1', 0.5, 1.0)",
        "INSERT INTO school_class (id, name) VALUES ('k1', '9b')",
        "INSERT INTO student (id, name) VALUES ('s1', 'Ana')",
    ).forEach { insert ->
        runBlocking {
            OldDatabase.create(version = 5).use { driver ->
                driver.sql(insert)
                DatabaseSchemaInitializer(driver).initSchema()
                assertEquals(true, scaleDao(driver).areBuiltInGradeScalesCreated().getOrNull(), insert)
            }
        }
    }
}
