package de.felixlf.gradingscale2.db

import arrow.core.Either
import arrow.core.Option
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.SyncQueries
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.entities.daos.GradeMapper
import de.felixlf.gradingscale2.entities.daos.GradeScaleDao
import de.felixlf.gradingscale2.entities.daos.GradeScaleDaoImpl
import de.felixlf.gradingscale2.entities.daos.GradesDao
import de.felixlf.gradingscale2.entities.daos.GradesDaoImpl
import de.felixlf.gradingscale2.entities.daos.JoinGradeScaleMapper
import de.felixlf.gradingscale2.entities.daos.SharedCopyDao
import de.felixlf.gradingscale2.entities.daos.SharedCopyDaoImpl
import de.felixlf.gradingscale2.entities.daos.WeightedGradeDao
import de.felixlf.gradingscale2.entities.daos.rubric.RubricCriteriaSync
import de.felixlf.gradingscale2.entities.daos.rubric.RubricDbMapper
import de.felixlf.gradingscale2.entities.daos.rubric.RubricSyncExecutor
import de.felixlf.gradingscale2.entities.daos.weightedgrade.DbToWeightedGradeMapperImpl
import de.felixlf.gradingscale2.entities.daos.weightedgrade.WeightedGradeDaoImpl
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.testfixtures.ClassesDaos
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.runBlocking
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A teacher's data, stored while capture is off, and the marks that a change of it leaves in `syncable`.
 * Class k1 has Ana, Ben and Cem and the evaluations e1 (rubric r1) and e3 (r2); Fred left it and keeps a grade in e1.
 * Class k2 shares Ben and has e2 (r1); k0 has no evaluation; Eve is in no class.
 */
internal class CaptureWorld private constructor(val driver: FailingDriver, val daos: ClassesDaos) {
    private val database = Database(driver)
    val syncQueries: SyncQueries = database.syncQueries
    val scaleDao: GradeScaleDao =
        GradeScaleDaoImpl(database.gradeScaleQueries, SqlTestDispatchers, JoinGradeScaleMapper { _, _, _ -> })
    val gradesDao: GradesDao = GradesDaoImpl(database.gradeScaleQueries, SqlTestDispatchers, GradeMapper { _, _, _ -> })
    val weightedDao: WeightedGradeDao =
        WeightedGradeDaoImpl(DbToWeightedGradeMapperImpl(), database.weightedGradeQueries, SqlTestDispatchers)

    val sharedCopyDao: SharedCopyDao = SharedCopyDaoImpl(
        database.gradeScaleQueries,
        database.rubricQueries,
        database.shareOriginQueries,
        RubricSyncExecutor(database.rubricQueries, RubricDbMapper { _, _, _ -> }, RubricCriteriaSync(database.rubricQueries)),
        SqlTestDispatchers,
    )

    suspend fun setCapture(isOn: Boolean) = assertEquals(1L, syncQueries.setCapture(if (isOn) 1L else 0L))

    /** `collection~k1~k2~k3` without the unused ids, sorted; repeated if an entry is, and with its status unless PENDING. */
    suspend fun marks(): List<String> = driver.rows("SELECT collection, k1, k2, k3, status FROM syncable").map { row ->
        val key = listOf("collection", "k1", "k2", "k3").joinToString("~") { row.getValue(it)!! }.trimEnd('~')
        if (row["status"] == "PENDING") key else "$key ${row["status"]}"
    }.sorted()

    /** [write] with capture on leaves exactly the marks [expected], and no changed row is without one. */
    suspend fun assertMarks(vararg expected: String, write: suspend () -> Unit) {
        val before = driver.dump()
        driver.sql("DELETE FROM syncable")
        setCapture(true)

        write()

        val marks = marks()
        assertEquals(expected.sorted(), marks)
        assertEquals(emptySet(), marksOfDifferences(before, driver.dump()) - marks.toSet(), "changed without a mark")
        setCapture(false)
    }

    private fun marksOfDifferences(
        before: Map<String, List<Map<String, String?>>>,
        after: Map<String, List<Map<String, String?>>>,
    ): Set<String> = SyncedTable.entries.flatMap { synced ->
        val old = before.getValue(synced.table).map { it - "stored_rowid" }.toSet()
        val new = after.getValue(synced.table).map { it - "stored_rowid" }.toSet()
        ((old - new) + (new - old)).map(synced::markOf)
    }.toSet()

    private suspend fun store() {
        listOf(scaleA, scaleB).forEach { scaleDao.upsertGradeScale(it).assertWritten() }
        weightedDao.upsertWeightedGrade(WeightedGrade(percentage = 0.5, weight = 1.0, uuid = "w1")).assertWritten()
        listOf(rubric1, rubric2).forEach { daos.rubricDao.upsertRubric(it).assertWritten() }
        daos.studentDao.upsertStudents(listOf(Student("eve", "Eve"))).assertWritten()
        daos.seedClass("k0", "Club", cem, dana).assertWritten()
        daos.seedClass("k1", "9b", ana, ben, cem, fred).assertWritten()
        daos.seedClass("k2", "9c", ben, dana).assertWritten()
        listOf(evaluation1, Evaluation("e2", "r1", "Term 1", classId = "k2"), Evaluation("e3", "r2", "Talk", classId = "k1"))
            .forEach { daos.evaluationDao.upsertEvaluation(it).assertWritten() }
        listOf(
            CriterionGrade("e1", "ana", "c1a", "l1"),
            CriterionGrade("e1", "ana", "c2", "l1", 0.7),
            CriterionGrade("e1", "ben", "c1b", "l2"),
            CriterionGrade("e1", "fred", "c2", "l2"),
            CriterionGrade("e2", "ben", "c2", "l1"),
            CriterionGrade("e3", "ana", "d1a", "m1"),
        ).forEach { daos.gradeDao.upsertCriterionGrade(it).assertWritten() }
        daos.classDao.removeMembers("k1", listOf("fred")).assertWritten()
    }

    companion object {
        val ana = Student("ana", "Ana")
        val ben = Student("ben", "Ben")
        val cem = Student("cem", "Cem")
        val dana = Student("dana", "Dana")
        val fred = Student("fred", "Fred")
        val scaleA = scale("scale-a", "a1" to 0.9, "a2" to 0.5, "a3" to 0.0)
        val scaleB = scale("scale-b", "b1" to 0.5)
        val rubric1 = Rubric(
            id = "r1",
            name = "Essay",
            subject = "Spanish",
            gradeScaleId = "scale-a",
            levelMode = LevelMode.Custom(persistentListOf(CustomLevel("l1", "Good", 0.5), CustomLevel("l2", "Basic", 0.0))),
            criteria = persistentListOf(
                Criterion("c1", "Content", 0.6, persistentListOf(Criterion("c1a", "Facts", 0.5), Criterion("c1b", "Order", 0.5))),
                Criterion("c2", "Style", 0.4),
            ),
            descriptors = persistentListOf(Descriptor("r1", "c1a", "l1", "All facts"), Descriptor("r1", "c2", "l2", "Plain")),
        )
        val rubric2 = Rubric(
            id = "r2",
            name = "Talk",
            gradeScaleId = "scale-b",
            levelMode = LevelMode.Custom(persistentListOf(CustomLevel("m1", "Fluent", 0.0))),
            criteria = persistentListOf(
                Criterion("d1", "Delivery", 1.0, persistentListOf(Criterion("d1a", "Voice", 0.5), Criterion("d1b", "Pace", 0.5))),
            ),
            descriptors = persistentListOf(Descriptor("r2", "d1a", "m1", "Clear")),
        )
        val evaluation1 = Evaluation("e1", "r1", "Term 1", classId = "k1")

        fun scale(id: String, vararg grades: Pair<String, Double>) = GradeScale(
            id = id,
            gradeScaleName = "Scale $id",
            totalPoints = 10.0,
            grades = grades.map { (uuid, percentage) -> Grade("Name $uuid", percentage, id, "Scale $id", uuid) }.toPersistentList(),
        )

        fun Option<*>.assertWritten() = assertTrue(isSome())

        fun Either<*, *>.assertWritten() = assertTrue(isRight(), "$this")

        fun captureTest(foreignKeys: Boolean = true, block: suspend CaptureWorld.() -> Unit) = runBlocking {
            val driver = FailingDriver(SqlClassesDaosFactory.inMemoryDriver(foreignKeys))
            SqlClassesDaosFactory.create(driver).use { daos ->
                val world = CaptureWorld(driver, daos)
                world.store()
                assertEquals(emptyList(), world.marks(), "storing the data with capture off")
                world.block()
            }
        }
    }
}
