package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.cash.turbine.test
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.entities.daos.rubric.CriterionGradeDaoImpl
import de.felixlf.gradingscale2.entities.daos.rubric.EvaluationDaoImpl
import de.felixlf.gradingscale2.entities.daos.rubric.EvaluationDbMapper
import de.felixlf.gradingscale2.entities.daos.rubric.RubricCriteriaSync
import de.felixlf.gradingscale2.entities.daos.rubric.RubricDaoImpl
import de.felixlf.gradingscale2.entities.daos.rubric.RubricDbMapper
import de.felixlf.gradingscale2.entities.daos.rubric.RubricSqlReferenceValidator
import de.felixlf.gradingscale2.entities.daos.rubric.RubricSyncExecutor
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.util.Properties
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RubricSqlDaosTest {

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val immediate: CoroutineDispatcher = Dispatchers.Unconfined

        /**
         * One thread at a time: the in-memory JdbcSqliteDriver keeps ONE connection and ONE transaction slot for all
         * threads (StaticConnectionManager). On the multi-threaded Dispatchers.IO a flow's re-query transaction and a
         * write could overlap; the write then ran nested in the read's transaction and its table notification could be
         * lost (the flow never re-emitted → Turbine "No value produced in 3s"). File databases, as in production, use
         * a connection and transaction per thread.
         */
        override val io: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)
    }

    private class SqlHarness(
        val driver: JdbcSqliteDriver,
        val rubricDao: RubricDaoImpl,
        val evaluationDao: EvaluationDaoImpl,
        val gradeDao: CriterionGradeDaoImpl,
    ) : AutoCloseable {
        override fun close() = driver.close()
    }

    private suspend fun createHarness(
        initializeSchema: Boolean = true,
        dispatcherProvider: DispatcherProvider = testDispatchers,
    ): SqlHarness {
        val driver = JdbcSqliteDriver(
            JdbcSqliteDriver.IN_MEMORY,
            Properties().apply { put("foreign_keys", "true") },
        )
        if (initializeSchema) {
            DatabaseSchemaInitializer(driver).initSchema()
        }
        val db = Database(driver)
        val rubricMapper = RubricDbMapper()
        val evalMapper = EvaluationDbMapper()
        val syncExecutor = RubricSyncExecutor(db.rubricQueries, rubricMapper, RubricCriteriaSync(db.rubricQueries))
        val referenceValidator = RubricSqlReferenceValidator(db.rubricQueries)
        return SqlHarness(
            driver = driver,
            rubricDao = RubricDaoImpl(db.rubricQueries, dispatcherProvider, rubricMapper, syncExecutor, referenceValidator),
            evaluationDao = EvaluationDaoImpl(db.rubricQueries, dispatcherProvider, evalMapper),
            gradeDao = CriterionGradeDaoImpl(db.rubricQueries, dispatcherProvider, rubricMapper, referenceValidator),
        )
    }

    @Test
    fun rubric_round_trip_with_sub_criteria_custom_levels_and_descriptors() = runBlocking {
        createHarness().use { h ->
            val rubricCustom = Rubric(
                id = "r-custom",
                name = "Oral exam, year 9",
                subject = "Spanish",
                gradeScaleId = "de-1-6",
                levelMode = LevelMode.Custom(
                    levels = persistentListOf(
                        CustomLevel(id = "cl-1", name = "Excellent", startPercent = 0.8),
                        CustomLevel(id = "cl-2", name = "Good", startPercent = 0.6),
                        CustomLevel(id = "cl-3", name = "Not yet", startPercent = 0.0),
                    ),
                ),
                criteria = persistentListOf(
                    Criterion(
                        id = "c-vocab",
                        name = "Vocabulary",
                        weight = 0.3,
                        subCriteria = persistentListOf(
                            Criterion(id = "c-range", name = "Range", weight = 0.6),
                            Criterion(id = "c-choice", name = "Word choice", weight = 0.4),
                        ),
                    ),
                    Criterion(
                        id = "c-grammar",
                        name = "Grammar",
                        weight = 0.4,
                        subCriteria = persistentListOf(
                            Criterion(id = "c-accents", name = "Accents", weight = 0.25),
                            Criterion(id = "c-conj", name = "Conjugation", weight = 0.5),
                            Criterion(id = "c-syntax", name = "Sentence structure", weight = 0.25),
                        ),
                    ),
                    Criterion(id = "c-exec", name = "Execution", weight = 0.3),
                ),
                descriptors = persistentListOf(
                    Descriptor(rubricId = "r-custom", criterionId = "c-exec", levelKey = "cl-2", text = "Clear delivery"),
                    Descriptor(rubricId = "r-custom", criterionId = "c-range", levelKey = "cl-1", text = "Rich vocabulary"),
                ),
                isDraft = true,
            )
            val rubricEmptyCustom = Rubric(
                id = "r-empty-custom",
                name = "Draft empty custom",
                subject = null,
                gradeScaleId = "",
                levelMode = LevelMode.Custom(persistentListOf()),
                criteria = persistentListOf(),
                descriptors = persistentListOf(),
                isDraft = true,
            )
            val rubricOnePerGrade = Rubric(
                id = "r-one",
                name = "Presentation",
                subject = "History",
                gradeScaleId = "de-1-6",
                levelMode = LevelMode.OnePerGrade,
                criteria = persistentListOf(Criterion(id = "c-only", name = "Content", weight = 1.0)),
                isDraft = false,
            )

            assertTrue(h.rubricDao.upsertRubric(rubricCustom).isSome())
            assertTrue(h.rubricDao.upsertRubric(rubricEmptyCustom).isSome())
            assertTrue(h.rubricDao.upsertRubric(rubricOnePerGrade).isSome())

            assertEquals(rubricCustom, h.rubricDao.getRubricById("r-custom").first())
            assertEquals(rubricEmptyCustom, h.rubricDao.getRubricById("r-empty-custom").first())
            assertEquals(rubricOnePerGrade, h.rubricDao.getRubricById("r-one").first())
            assertNull(h.rubricDao.getRubricById("missing").first())
            assertEquals(listOf(rubricCustom, rubricEmptyCustom, rubricOnePerGrade), h.rubricDao.getRubrics().first())
            assertEquals(rubricCustom.descriptors, h.rubricDao.getDescriptorsForRubric("r-custom").first())

            // Switching Custom -> OnePerGrade and clearing criteria cleans custom levels, descriptors & criteria
            val clearedToOnePerGrade = rubricCustom.copy(
                levelMode = LevelMode.OnePerGrade,
                criteria = persistentListOf(),
                isDraft = false,
            )
            assertTrue(h.rubricDao.upsertRubric(clearedToOnePerGrade).isSome())
            val reloaded = assertNotNull(h.rubricDao.getRubricById("r-custom").first())
            assertEquals(LevelMode.OnePerGrade, reloaded.levelMode)
            assertTrue(reloaded.criteria.isEmpty())
            assertTrue(reloaded.descriptors.isEmpty())
        }
    }

    @Test
    fun updating_weights_and_names_preserves_evaluations_and_criterion_grades() = runBlocking {
        createHarness().use { h ->
            val rubric = sampleRubric("r-1")
            assertTrue(h.rubricDao.upsertRubric(rubric).isSome())

            val evaluation = Evaluation(
                id = "ev-1",
                rubricId = rubric.id,
                name = "Spanish oral exam",
                groupName = "9b",
                students = persistentListOf(Student(id = "st-1", name = "Lena Hoffmann")),
            )
            assertTrue(h.evaluationDao.upsertEvaluation(evaluation).isSome())

            val grade1 = CriterionGrade("ev-1", "st-1", "c-range", "g1", null)
            val grade2 = CriterionGrade("ev-1", "st-1", "c-exec", "g2", 0.85)
            assertTrue(h.gradeDao.upsertCriterionGrade(grade1).isSome())
            assertTrue(h.gradeDao.upsertCriterionGrade(grade2).isSome())

            val updatedRubric = rubric.copy(
                name = "Updated Oral Exam",
                criteria = persistentListOf(
                    rubric.criteria[0].copy(
                        name = "Vocab Updated",
                        weight = 0.5,
                        subCriteria = persistentListOf(
                            rubric.criteria[0].subCriteria[0].copy(weight = 0.7),
                            rubric.criteria[0].subCriteria[1].copy(weight = 0.3),
                        ),
                    ),
                    rubric.criteria[1].copy(weight = 0.5),
                ),
            )
            assertTrue(h.rubricDao.upsertRubric(updatedRubric).isSome())

            assertEquals(updatedRubric, h.rubricDao.getRubricById(rubric.id).first())
            assertEquals(evaluation, h.evaluationDao.getEvaluationById("ev-1").first())
            assertEquals(setOf(grade1, grade2), h.gradeDao.getGradesForEvaluation("ev-1").first().toSet())
        }
    }

    @Test
    fun deleting_criterion_or_adding_subs_to_leaf_removes_stale_grades_and_descriptors() = runBlocking {
        createHarness().use { h ->
            // Distractor rubric before target
            val distractor = sampleRubric("r-dist", prefix = "dist-")
            assertTrue(h.rubricDao.upsertRubric(distractor).isSome())
            assertTrue(
                h.evaluationDao.upsertEvaluation(
                    Evaluation("ev-dist", distractor.id, "Dist", students = persistentListOf(Student("st-d", "Dist"))),
                ).isSome(),
            )
            val distGrade = CriterionGrade("ev-dist", "st-d", "dist-c-exec", "g1", null)
            assertTrue(h.gradeDao.upsertCriterionGrade(distGrade).isSome())

            val rubric = sampleRubric("r-1")
            assertTrue(h.rubricDao.upsertRubric(rubric).isSome())
            assertTrue(
                h.evaluationDao.upsertEvaluation(
                    Evaluation("ev-1", rubric.id, "Exam", "9b", persistentListOf(Student("st-1", "Lena"))),
                ).isSome(),
            )
            val rangeGrade = CriterionGrade("ev-1", "st-1", "c-range", "g1", null)
            val choiceGrade = CriterionGrade("ev-1", "st-1", "c-choice", "g2", null)
            val execGrade = CriterionGrade("ev-1", "st-1", "c-exec", "g1", 0.9)
            assertTrue(h.gradeDao.upsertCriterionGrade(rangeGrade).isSome())
            assertTrue(h.gradeDao.upsertCriterionGrade(choiceGrade).isSome())
            assertTrue(h.gradeDao.upsertCriterionGrade(execGrade).isSome())

            // Adding sub-criteria to leaf c-exec must delete c-exec's old direct grade, while moving c-range preserves its grade
            val restructured = rubric.copy(
                criteria = persistentListOf(
                    Criterion(
                        id = "c-exec",
                        name = "Execution",
                        weight = 1.0,
                        subCriteria = persistentListOf(
                            Criterion(id = "c-range", name = "Range", weight = 0.5),
                            Criterion(id = "c-fluency", name = "Fluency", weight = 0.5),
                        ),
                    ),
                ),
            )
            assertTrue(h.rubricDao.upsertRubric(restructured).isSome())

            assertEquals(listOf(rangeGrade), h.gradeDao.getGradesForEvaluation("ev-1").first())
            assertTrue(h.gradeDao.getGradesForCriteria(listOf("c-choice", "c-exec")).first().isEmpty())
            assertEquals(listOf(distGrade), h.gradeDao.getGradesForEvaluation("ev-dist").first())

            val persistedDescriptors = h.rubricDao.getDescriptorsForRubric(rubric.id).first()
            assertTrue(persistedDescriptors.none { it.criterionId == "c-choice" })
            assertTrue(persistedDescriptors.any { it.criterionId == "c-range" })

            // Raw SQL delete on criterion with foreign_keys = ON must cascade descriptors and grades
            h.driver.execute(null, "DELETE FROM criterion WHERE id = 'c-range'", 0).await()
            assertTrue(h.gradeDao.getGradesForCriteria(listOf("c-range")).first().isEmpty())
            assertTrue(h.rubricDao.getDescriptorsForRubric(rubric.id).first().none { it.criterionId == "c-range" })
            assertEquals(listOf(distGrade), h.gradeDao.getGradesForEvaluation("ev-dist").first())
        }
    }

    @Test
    fun rejects_cross_rubric_criterion_stealing_duplicate_ids_and_non_leaf_grades() = runBlocking {
        createHarness().use { h ->
            val r1 = sampleRubric("r-1", prefix = "r1-")
            assertTrue(h.rubricDao.upsertRubric(r1).isSome())

            // Cross-rubric criterion ID hijacking must fail and leave r-1 untouched
            val stealingRubric = Rubric(
                id = "r-2",
                name = "Thief",
                gradeScaleId = "de-1-6",
                criteria = persistentListOf(Criterion("r1-c-exec", "Stolen", 1.0)),
            )
            assertTrue(h.rubricDao.upsertRubric(stealingRubric).isNone())
            assertEquals(r1, h.rubricDao.getRubricById("r-1").first())

            // Duplicate criterion IDs within rubric -> None
            val dupCriterion = Rubric(
                id = "r-dup-c",
                name = "Dup",
                gradeScaleId = "de-1-6",
                criteria = persistentListOf(
                    Criterion("dup-id", "A", 1.0, persistentListOf(Criterion("dup-id", "B", 1.0))),
                ),
            )
            assertTrue(h.rubricDao.upsertRubric(dupCriterion).isNone())

            // Duplicate custom level IDs -> None
            val dupLevel = Rubric(
                id = "r-dup-l",
                name = "DupLvl",
                gradeScaleId = "de-1-6",
                levelMode = LevelMode.Custom(
                    persistentListOf(CustomLevel("l1", "A", 0.5), CustomLevel("l1", "B", 0.0)),
                ),
                criteria = persistentListOf(),
            )
            assertTrue(h.rubricDao.upsertRubric(dupLevel).isNone())

            // Duplicate student IDs -> None
            assertTrue(
                h.evaluationDao.upsertEvaluation(
                    Evaluation("ev-dup", "r-1", "Dup", students = persistentListOf(Student("s1", "A"), Student("s1", "B"))),
                ).isNone(),
            )

            val eval = Evaluation("ev-1", "r-1", "Exam", students = persistentListOf(Student("st-1", "Lena")))
            assertTrue(h.evaluationDao.upsertEvaluation(eval).isSome())

            // Grade on non-leaf parent criterion -> None; grade for missing student -> None
            assertTrue(h.gradeDao.upsertCriterionGrade(CriterionGrade("ev-1", "st-1", "r1-c-vocab", "g1")).isNone())
            assertTrue(h.gradeDao.upsertCriterionGrade(CriterionGrade("ev-1", "missing-st", "r1-c-exec", "g1")).isNone())
            // Descriptor on non-leaf parent criterion -> None
            assertTrue(h.rubricDao.upsertDescriptor(Descriptor("r-1", "r1-c-vocab", "g1", "Parent")).isNone())
        }
    }

    @Test
    fun evaluation_student_lifecycle_rubricId_change_and_grade_deletes_isolate_distractors() = runBlocking {
        createHarness().use { h ->
            val r1 = sampleRubric("r-1")
            val r2 = sampleRubric("r-2", prefix = "r2-")
            assertTrue(h.rubricDao.upsertRubric(r1).isSome())
            assertTrue(h.rubricDao.upsertRubric(r2).isSome())

            val eval1 = Evaluation(
                id = "ev-1",
                rubricId = r1.id,
                name = "Oral exam",
                groupName = "9b",
                students = persistentListOf(Student("st-1", "Lena"), Student("st-2", "Jonas")),
            )
            val eval2 = Evaluation(
                id = "ev-2",
                rubricId = r2.id,
                name = "Other exam",
                groupName = "10a",
                students = persistentListOf(Student("st-1", "Lena"), Student("st-2", "Jonas")),
            )
            assertTrue(h.evaluationDao.upsertEvaluation(eval1).isSome())
            assertTrue(h.evaluationDao.upsertEvaluation(eval2).isSome())
            assertEquals(listOf(eval1, eval2), h.evaluationDao.getAllEvaluations().first())
            assertEquals(listOf(eval2), h.evaluationDao.getEvaluationsByRubricId(r2.id).first())

            val g1 = CriterionGrade("ev-1", "st-1", "c-exec", "g1", null)
            val g2 = CriterionGrade("ev-1", "st-2", "c-exec", "g2", 0.75)
            val gEval2 = CriterionGrade("ev-2", "st-2", "r2-c-exec", "g1", 0.95)
            assertTrue(h.gradeDao.upsertCriterionGrade(g1).isSome())
            assertTrue(h.gradeDao.upsertCriterionGrade(g2).isSome())
            assertTrue(h.gradeDao.upsertCriterionGrade(gEval2).isSome())

            // Overwrite existing grade
            val g1Updated = g1.copy(levelKey = "g3", exactPercent = 0.65)
            assertTrue(h.gradeDao.upsertCriterionGrade(g1Updated).isSome())
            assertEquals(listOf(g1Updated), h.gradeDao.getGradesForStudent("ev-1", "st-1").first())
            assertEquals(
                setOf(g1Updated, g2, gEval2),
                h.gradeDao.getGradesForEvaluations(listOf("ev-1", "ev-2")).first().toSet(),
            )
            assertEquals(listOf(gEval2), h.gradeDao.getGradesForCriteria(listOf("r2-c-exec")).first())

            // Remove Jonas from ev-1 -> ev-2's st-2 grade stays intact
            val updatedEval1 = eval1.copy(students = persistentListOf(Student("st-3", "Mia"), Student("st-1", "Lena H.")))
            assertTrue(h.evaluationDao.upsertEvaluation(updatedEval1).isSome())
            assertEquals(listOf(g1Updated), h.gradeDao.getGradesForEvaluation("ev-1").first())
            assertEquals(listOf(gEval2), h.gradeDao.getGradesForEvaluation("ev-2").first())

            // Changing ev-1's rubricId -> r2 wipes ev-1's stale r-1 grades
            assertTrue(h.evaluationDao.upsertEvaluation(updatedEval1.copy(rubricId = r2.id)).isSome())
            assertTrue(h.gradeDao.getGradesForEvaluation("ev-1").first().isEmpty())
            assertEquals(listOf(gEval2), h.gradeDao.getGradesForEvaluation("ev-2").first())

            // Test grade deletion variants while preserving distractor gEval2
            val gMia = CriterionGrade("ev-1", "st-3", "r2-c-range", "g1", null)
            val gLenaR2 = CriterionGrade("ev-1", "st-1", "r2-c-exec", "g2", null)
            assertTrue(h.gradeDao.upsertCriterionGrade(gMia).isSome())
            assertTrue(h.gradeDao.upsertCriterionGrade(gLenaR2).isSome())

            assertTrue(h.gradeDao.deleteGradesForCriteria(listOf("r2-c-range")).isSome())
            assertEquals(listOf(gLenaR2), h.gradeDao.getGradesForEvaluation("ev-1").first())

            assertTrue(h.gradeDao.deleteGradesForStudent("ev-1", "st-1").isSome())
            assertTrue(h.gradeDao.getGradesForEvaluation("ev-1").first().isEmpty())
            assertEquals(listOf(gEval2), h.gradeDao.getGradesForEvaluation("ev-2").first())

            assertTrue(h.gradeDao.upsertCriterionGrade(gLenaR2).isSome())
            assertTrue(h.gradeDao.deleteGradesForEvaluation("ev-1").isSome())
            assertTrue(h.gradeDao.getGradesForEvaluation("ev-1").first().isEmpty())
            assertEquals(listOf(gEval2), h.gradeDao.getGradesForEvaluation("ev-2").first())

            // Clearing all students removes grades
            assertTrue(h.evaluationDao.upsertEvaluation(updatedEval1.copy(rubricId = r2.id, students = persistentListOf())).isSome())
            assertTrue(assertNotNull(h.evaluationDao.getEvaluationById("ev-1").first()).students.isEmpty())

            // Delete r-2 cascades ev-1 & ev-2 while leaving r-1 intact
            assertTrue(h.rubricDao.deleteRubric(r2.id).isSome())
            assertTrue(h.evaluationDao.getAllEvaluations().first().isEmpty())
            assertNotNull(h.rubricDao.getRubricById(r1.id).first())
        }
        Unit
    }

    @Test
    fun reactive_flows_descriptors_batch_upsert_and_distinctUntilChanged() = runBlocking {
        createHarness().use { h ->
            val r1 = sampleRubric("r-1")
            val r2 = sampleRubric("r-2", prefix = "r2-")
            assertTrue(h.rubricDao.upsertRubric(r1).isSome())
            assertTrue(h.rubricDao.upsertRubric(r2).isSome())

            h.rubricDao.getRubricById(r1.id).test {
                val first = assertNotNull(awaitItem())
                assertEquals(r1, first)

                // Unrelated rubric update must not re-emit r-1 (distinctUntilChanged)
                assertTrue(h.rubricDao.upsertRubric(r2.copy(name = "Changed r2")).isSome())
                expectNoEvents()

                val d1 = Descriptor(r1.id, "c-exec", "g3", "Needs improvement")
                val d2 = Descriptor(r1.id, "c-range", "g1", "Updated wide range")
                assertTrue(h.rubricDao.upsertDescriptors(listOf(d1, d2)).isSome())
                val afterUpsert = assertNotNull(awaitItem())
                assertTrue(afterUpsert.descriptors.contains(d1))
                assertTrue(afterUpsert.descriptors.contains(d2))

                // Invalid batch rolls back atomically (leaves d1/d2 untouched)
                assertTrue(
                    h.rubricDao.upsertDescriptors(
                        listOf(
                            Descriptor(r1.id, "c-exec", "g4", "Should rollback"),
                            Descriptor(r1.id, "missing-criterion", "g1", "Boom"),
                        ),
                    ).isNone(),
                )
                expectNoEvents()

                assertTrue(h.rubricDao.deleteDescriptorsForCriterion(r1.id, "c-exec").isSome())
                val afterDeleteDesc = assertNotNull(awaitItem())
                assertTrue(afterDeleteDesc.descriptors.none { it.criterionId == "c-exec" })
                assertTrue(afterDeleteDesc.descriptors.any { it.criterionId == "c-range" })

                cancelAndIgnoreRemainingEvents()
            }
        }
    }

    @Test
    fun sql_write_daos_return_None_on_missing_schema_and_use_io_dispatcher() = runBlocking {
        createHarness(initializeSchema = false).use { h ->
            assertTrue(h.rubricDao.upsertRubric(sampleRubric("r-1")).isNone())
            assertTrue(h.rubricDao.deleteRubric("r1").isNone())
            assertTrue(h.rubricDao.upsertDescriptors(listOf(Descriptor("r1", "c1", "g1", "T"))).isNone())
            assertTrue(h.rubricDao.deleteDescriptorsForCriterion("r1", "c1").isNone())
            assertTrue(h.evaluationDao.upsertEvaluation(Evaluation("e1", "r1", "Exam")).isNone())
            assertTrue(h.evaluationDao.deleteEvaluation("e1").isNone())
            assertTrue(h.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "s1", "c1", "g1")).isNone())
            assertTrue(h.gradeDao.deleteCriterionGrade("e1", "s1", "c1").isNone())
            assertTrue(h.gradeDao.deleteGradesForCriteria(listOf("c1")).isNone())
            assertTrue(h.gradeDao.deleteGradesForStudent("e1", "s1").isNone())
            assertTrue(h.gradeDao.deleteGradesForEvaluation("e1").isNone())
        }

        val countingIo = CountingDispatcher(testDispatchers.io)
        val provider = object : DispatcherProvider {
            override val main: CoroutineDispatcher = Dispatchers.Unconfined
            override val immediate: CoroutineDispatcher = Dispatchers.Unconfined
            override val io: CoroutineDispatcher = countingIo
        }
        createHarness(dispatcherProvider = provider).use { h ->
            val rubric = sampleRubric("r-1")
            assertTrue(h.rubricDao.upsertRubric(rubric).isSome())
            assertTrue(
                h.evaluationDao.upsertEvaluation(
                    Evaluation("ev-io", rubric.id, "IO", students = persistentListOf(Student("s1", "A"))),
                ).isSome(),
            )
            assertTrue(h.gradeDao.upsertCriterionGrade(CriterionGrade("ev-io", "s1", "c-exec", "g1", 0.9)).isSome())
            assertTrue(h.gradeDao.deleteCriterionGrade("ev-io", "s1", "c-exec").isSome())
            assertTrue(h.evaluationDao.deleteEvaluation("ev-io").isSome())
            assertTrue(h.rubricDao.deleteRubric(rubric.id).isSome())
            assertTrue(countingIo.dispatchCount.get() >= 6)
        }
    }

    @Test
    fun schema_migration_from_v1_to_v4_creates_rubric_tables_with_cascade() = runBlocking {
        createHarness(initializeSchema = false).use { h ->
            h.driver.execute(
                null,
                "CREATE TABLE grade_scale (id TEXT PRIMARY KEY NOT NULL, grade_scale_name TEXT NOT NULL)",
                0,
            ).await()
            h.driver.execute(
                null,
                """
                CREATE TABLE grade (
                    uuid TEXT PRIMARY KEY NOT NULL,
                    named_grade TEXT NOT NULL,
                    percentage REAL NOT NULL,
                    scale_id TEXT NOT NULL,
                    FOREIGN KEY (scale_id) REFERENCES grade_scale(id)
                )
                """.trimIndent(),
                0,
            ).await()
            h.driver.execute(
                null,
                "CREATE TABLE weighted_grade (id TEXT PRIMARY KEY NOT NULL, percentage REAL NOT NULL, weight REAL NOT NULL)",
                0,
            ).await()
            h.driver.execute(null, "PRAGMA user_version = 1", 0).await()

            DatabaseSchemaInitializer(h.driver).initSchema()
            val rubric = sampleRubric("r-1")
            assertTrue(h.rubricDao.upsertRubric(rubric).isSome())
            assertTrue(
                h.evaluationDao.upsertEvaluation(
                    Evaluation("ev-mig", rubric.id, "Migrated Exam", students = persistentListOf(Student("s1", "Student"))),
                ).isSome(),
            )
            assertEquals(rubric, h.rubricDao.getRubricById(rubric.id).first())
            assertTrue(h.rubricDao.deleteRubric(rubric.id).isSome())
            assertNull(h.evaluationDao.getEvaluationById("ev-mig").first())

            // 3.sqm (migration) and Rubric.sq (fresh create) must declare identical fractional REAL columns.
            val migratedCriterion = h.tableColumns("criterion")
            val migratedCustomLevel = h.tableColumns("custom_level")
            assertEquals("REAL", migratedCriterion.single { it.name == "weight" }.type)
            assertEquals("REAL", migratedCustomLevel.single { it.name == "start_percent" }.type)
            createHarness().use { fresh ->
                assertEquals(fresh.tableColumns("criterion"), migratedCriterion)
                assertEquals(fresh.tableColumns("custom_level"), migratedCustomLevel)
            }
        }
    }

    @Test
    fun sql_round_trip_of_fractional_thirds_is_bit_exact_and_isolates_distractor() = runBlocking {
        createHarness().use { h ->
            val distractor = sampleRubric("r-dist", prefix = "d-")
            assertTrue(h.rubricDao.upsertRubric(distractor).isSome())

            val third = 1.0 / 3.0
            val thirds = Rubric(
                id = "r-thirds",
                name = "Thirds",
                gradeScaleId = "de-1-6",
                levelMode = LevelMode.Custom(
                    persistentListOf(
                        CustomLevel(id = "cl-a", name = "Top", startPercent = 2.0 / 3.0),
                        CustomLevel(id = "cl-b", name = "Mid", startPercent = third),
                        CustomLevel(id = "cl-c", name = "Low", startPercent = 0.0),
                    ),
                ),
                criteria = persistentListOf(
                    Criterion(
                        id = "t-1",
                        name = "One",
                        weight = third,
                        subCriteria = persistentListOf(
                            Criterion(id = "t-1a", name = "A", weight = third),
                            Criterion(id = "t-1b", name = "B", weight = third),
                            Criterion(id = "t-1c", name = "C", weight = third),
                        ),
                    ),
                    Criterion(id = "t-2", name = "Two", weight = third),
                    Criterion(id = "t-3", name = "Three", weight = third),
                ),
            )
            assertTrue(h.rubricDao.upsertRubric(thirds).isSome())
            val reloaded = assertNotNull(h.rubricDao.getRubricById(thirds.id).first())
            assertEquals(thirds, reloaded)
            assertEquals(third, reloaded.criteria[0].subCriteria[2].weight)
            assertEquals(2.0 / 3.0, (reloaded.levelMode as LevelMode.Custom).levels[0].startPercent)

            // Updating a 0.5/0.5 rubric to thirds keeps its criterion grades.
            val halves = Rubric(
                id = "r-halves",
                name = "Halves",
                gradeScaleId = "de-1-6",
                criteria = persistentListOf(
                    Criterion(id = "h-1", name = "One", weight = 0.5),
                    Criterion(id = "h-2", name = "Two", weight = 0.5),
                ),
            )
            assertTrue(h.rubricDao.upsertRubric(halves).isSome())
            val halvesEvaluation = Evaluation("ev-h", halves.id, "Exam", students = persistentListOf(Student("st", "S")))
            assertTrue(h.evaluationDao.upsertEvaluation(halvesEvaluation).isSome())
            val grade = CriterionGrade("ev-h", "st", "h-1", "g1", 0.875)
            assertTrue(h.gradeDao.upsertCriterionGrade(grade).isSome())
            val halvesToThirds = halves.copy(
                criteria = persistentListOf(
                    Criterion(id = "h-1", name = "One", weight = third),
                    Criterion(id = "h-2", name = "Two", weight = third),
                    Criterion(id = "h-3", name = "Three", weight = third),
                ),
            )
            assertTrue(h.rubricDao.upsertRubric(halvesToThirds).isSome())
            assertEquals(halvesToThirds, h.rubricDao.getRubricById(halves.id).first())
            assertEquals(listOf(grade), h.gradeDao.getGradesForEvaluation("ev-h").first())

            // Boundary: a single criterion at exactly 1.0, and the distractor stays untouched.
            val single = Rubric("r-single", "Single", gradeScaleId = "de-1-6", criteria = persistentListOf(Criterion("only", "Only", 1.0)))
            assertTrue(h.rubricDao.upsertRubric(single).isSome())
            assertEquals(single, h.rubricDao.getRubricById(single.id).first())
            assertEquals(distractor, h.rubricDao.getRubricById(distractor.id).first())
        }
    }

    private suspend fun SqlHarness.tableColumns(table: String): List<ColumnInfo> = driver.executeQuery(
        identifier = null,
        sql = "PRAGMA table_info($table)",
        mapper = { cursor ->
            // The JDBC driver is synchronous, so cursor.next() is always an immediate QueryResult.Value.
            QueryResult.Value(
                generateSequence {
                    if (cursor.next().value) {
                        ColumnInfo(
                            name = cursor.getString(1).orEmpty(),
                            type = cursor.getString(2).orEmpty(),
                            notNull = cursor.getLong(3) == 1L,
                            primaryKeyIndex = cursor.getLong(5) ?: 0L,
                        )
                    } else {
                        null
                    }
                }.toList(),
            )
        },
        parameters = 0,
    ).await()

    private data class ColumnInfo(val name: String, val type: String, val notNull: Boolean, val primaryKeyIndex: Long)

    @Test
    fun grade_reads_are_ordered_by_evaluation_student_criterion_regardless_of_insert_order() = runBlocking {
        createHarness().use { h ->
            val rubric = sampleRubric("r-1")
            assertTrue(h.rubricDao.upsertRubric(rubric).isSome())
            val students = persistentListOf(Student("st-b", "Ben"), Student("st-a", "Ana"))
            assertTrue(h.evaluationDao.upsertEvaluation(Evaluation("ev-2", rubric.id, "Later", students = students)).isSome())
            assertTrue(h.evaluationDao.upsertEvaluation(Evaluation("ev-1", rubric.id, "Earlier", students = students)).isSome())
            val insertedInReverseKeyOrder = GRADE_ORDER_FIXTURE.reversed()
            insertedInReverseKeyOrder.forEach { assertTrue(h.gradeDao.upsertCriterionGrade(it).isSome()) }

            assertEquals(GRADE_ORDER_FIXTURE.filter { it.evaluationId == "ev-1" }, h.gradeDao.getGradesForEvaluation("ev-1").first())
            assertEquals(GRADE_ORDER_FIXTURE, h.gradeDao.getGradesForEvaluations(listOf("ev-2", "ev-1")).first())
            assertEquals(
                GRADE_ORDER_FIXTURE.filter { it.evaluationId == "ev-2" && it.studentId == "st-b" },
                h.gradeDao.getGradesForStudent("ev-2", "st-b").first(),
            )
            assertEquals(
                GRADE_ORDER_FIXTURE.filter { it.criterionId != "c-choice" },
                h.gradeDao.getGradesForCriteria(listOf("c-range", "c-exec")).first(),
            )
        }
    }

    @Test
    fun wizardShapedRubric_roundTrips() = runBlocking {
        createHarness().use { h ->
            val first = wizardShapedRubric("r-wiz-1")
            val second = wizardShapedRubric("r-wiz-2")
            assertTrue(h.rubricDao.upsertRubric(first).isSome())
            assertTrue(h.rubricDao.upsertRubric(second).isSome())
            assertEquals(first, h.rubricDao.getRubricById("r-wiz-1").first())
            assertEquals(second, h.rubricDao.getRubricById("r-wiz-2").first())
        }
    }

    /** What the #18 wizard stores for an unnamed draft with preset levels (ids L1…L4) and a blank descriptor. */
    private fun wizardShapedRubric(id: String): Rubric = Rubric(
        id = id,
        name = "",
        subject = null,
        gradeScaleId = "kmk",
        levelMode = LevelMode.Custom(
            levels = persistentListOf(
                CustomLevel(id = "L1", name = "Excellent", startPercent = 0.85),
                CustomLevel(id = "L2", name = "Good", startPercent = 0.6),
                CustomLevel(id = "L3", name = "Basic", startPercent = 0.4),
                CustomLevel(id = "L4", name = "Not yet", startPercent = 0.0),
            ),
        ),
        criteria = persistentListOf(
            Criterion(
                id = "$id-vocab",
                name = "Vocabulary",
                weight = 0.5,
                subCriteria = persistentListOf(
                    Criterion(id = "$id-range", name = "Range", weight = 0.6),
                    Criterion(id = "$id-choice", name = "", weight = 0.4),
                ),
            ),
            Criterion(id = "$id-exec", name = "Execution", weight = 0.5),
        ),
        descriptors = persistentListOf(
            Descriptor(id, "$id-choice", "L1", ""),
            Descriptor(id, "$id-exec", "L2", "Clear delivery"),
            Descriptor(id, "$id-range", "L1", "Rich vocabulary"),
        ),
        isDraft = true,
    )

    private fun sampleRubric(
        id: String,
        prefix: String = "",
    ): Rubric = Rubric(
        id = id,
        name = "Oral exam",
        subject = "Spanish",
        gradeScaleId = "de-1-6",
        levelMode = LevelMode.OnePerGrade,
        criteria = persistentListOf(
            Criterion(
                id = "${prefix}c-vocab",
                name = "Vocabulary",
                weight = 0.6,
                subCriteria = persistentListOf(
                    Criterion(id = "${prefix}c-range", name = "Range", weight = 0.5),
                    Criterion(id = "${prefix}c-choice", name = "Word choice", weight = 0.5),
                ),
            ),
            Criterion(id = "${prefix}c-exec", name = "Execution", weight = 0.4),
        ),
        descriptors = persistentListOf(
            Descriptor(id, "${prefix}c-choice", "g1", "Precise words"),
            Descriptor(id, "${prefix}c-range", "g1", "Wide range"),
        ),
        isDraft = false,
    )

    private class CountingDispatcher(
        private val delegate: CoroutineDispatcher,
    ) : CoroutineDispatcher() {
        val dispatchCount = AtomicInteger(0)

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            dispatchCount.incrementAndGet()
            delegate.dispatch(context, block)
        }
    }

    private companion object {
        /** Grades in (evaluation, student, criterion) order, shared with the other backend's test for parity. */
        val GRADE_ORDER_FIXTURE = listOf(
            CriterionGrade("ev-1", "st-a", "c-choice", "g1"),
            CriterionGrade("ev-1", "st-a", "c-exec", "g2"),
            CriterionGrade("ev-1", "st-b", "c-range", "g3"),
            CriterionGrade("ev-2", "st-a", "c-exec", "g4"),
            CriterionGrade("ev-2", "st-b", "c-choice", "g5"),
            CriterionGrade("ev-2", "st-b", "c-range", "g6"),
        )
    }
}
