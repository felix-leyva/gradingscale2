package de.felixlf.gradingscale2.daosimpl

import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.store.RubricStoreData
import de.felixlf.gradingscale2.store.RubricStoreProvider
import de.felixlf.gradingscale2.store.StoredEvaluation
import de.felixlf.gradingscale2.store.StoredRosterEntry
import de.felixlf.gradingscale2.testfixtures.ClassesDaos
import io.github.xxfast.kstore.Codec
import io.github.xxfast.kstore.storeOf
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RubricWebDaosTest {

    private val testDispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val immediate: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
    }

    private class CountingInMemoryCodec<T : Any>(
        var current: T? = null,
        var failEncode: Boolean = false,
    ) : Codec<T> {
        var encodeCalls = 0

        override suspend fun encode(value: T?) {
            if (failEncode) throw RuntimeException("QuotaExceededError")
            encodeCalls++
            current = value
        }

        override suspend fun decode(): T? = current
    }

    private class WebHarness(
        val codec: CountingInMemoryCodec<RubricStoreData>,
        val daos: ClassesDaos,
    ) {
        val rubricDao = daos.rubricDao
        val evaluationDao = daos.evaluationDao
        val gradeDao = daos.gradeDao
    }

    private fun createHarness(
        initial: RubricStoreData? = RubricStoreData(),
        failEncode: Boolean = false,
    ): WebHarness {
        val codec = CountingInMemoryCodec(current = initial, failEncode = failEncode)
        val store = storeOf(default = RubricStoreData(), codec = codec)
        val provider = RubricStoreProvider(store, testDispatchers) { _, _, _ -> }
        return WebHarness(
            codec = codec,
            daos = ClassesDaos(
                rubricDao = RubricDaoStoreImpl(provider),
                evaluationDao = EvaluationDaoStoreImpl(provider),
                gradeDao = CriterionGradeDaoStoreImpl(provider),
                studentDao = StudentDaoStoreImpl(provider),
                classDao = SchoolClassDaoStoreImpl(provider),
            ),
        )
    }

    @Test
    fun round_trip_rubric_with_subs_custom_levels_descriptors_evaluations_and_grades() = runTest {
        val h = createHarness()
        val rubric = sampleRubric("r-1")
        val emptyCustomRubric = rubric.copy(
            id = "r-empty-custom",
            levelMode = LevelMode.Custom(persistentListOf()),
            criteria = persistentListOf(),
            descriptors = persistentListOf(),
            isDraft = true,
        )
        assertTrue(h.rubricDao.upsertRubric(rubric).isSome())
        assertTrue(h.rubricDao.upsertRubric(emptyCustomRubric).isSome())

        assertEquals(rubric, h.rubricDao.getRubricById(rubric.id).first())
        assertEquals(emptyCustomRubric, h.rubricDao.getRubricById(emptyCustomRubric.id).first())
        assertEquals(listOf(rubric, emptyCustomRubric), h.rubricDao.getRubrics().first())
        assertEquals(rubric.descriptors, h.rubricDao.getDescriptorsForRubric(rubric.id).first())

        assertTrue(h.daos.seedClass("class-9b", "9b", Student("st-1", "Lena"), Student("st-2", "Jonas")).isSome())
        assertTrue(h.daos.seedClass("class-9c", "9c", Student("st-1", "Lena")).isSome())
        val distractorEval = Evaluation(id = "ev-2", rubricId = emptyCustomRubric.id, name = "Draft eval", classId = "class-9c")
        assertTrue(h.evaluationDao.upsertEvaluation(distractorEval).isSome())
        assertTrue(
            h.evaluationDao.upsertEvaluation(
                Evaluation(id = "ev-1", rubricId = rubric.id, name = "Oral exam", classId = "class-9b"),
            ).isSome(),
        )
        val evaluation = Evaluation(
            id = "ev-1",
            rubricId = rubric.id,
            name = "Oral exam",
            classId = "class-9b",
            className = "9b",
            students = persistentListOf(RosterStudent(Student("st-1", "Lena")), RosterStudent(Student("st-2", "Jonas"))),
        )
        assertEquals(evaluation, h.evaluationDao.getEvaluationById("ev-1").first())
        assertEquals(listOf(evaluation), h.evaluationDao.getEvaluationsByRubricId(rubric.id).first())

        val grade1 = CriterionGrade("ev-1", "st-1", "c-range", "cl-1", null)
        val grade2 = CriterionGrade("ev-1", "st-2", "c-exec", "cl-2", 0.725)
        assertTrue(h.gradeDao.upsertCriterionGrade(grade1).isSome())
        assertTrue(h.gradeDao.upsertCriterionGrade(grade2).isSome())
        assertEquals(listOf(grade1, grade2), h.gradeDao.getGradesForEvaluation("ev-1").first())
        assertEquals(listOf(grade1), h.gradeDao.getGradesForStudent("ev-1", "st-1").first())
        assertEquals(listOf(grade2), h.gradeDao.getGradesForCriteria(listOf("c-exec")).first())
        assertEquals(listOf(grade1, grade2), h.gradeDao.getGradesForEvaluations(listOf("ev-1")).first())
    }

    @Test
    fun canonicalizes_descriptors_with_last_wins_and_sorted_order() = runTest {
        val h = createHarness()
        val rubric = sampleRubric("r-1").copy(
            descriptors = persistentListOf(
                Descriptor("wrong-id", "c-range", "cl-1", "Old range"),
                Descriptor("r-1", "c-exec", "cl-1", "Exec text"),
                Descriptor("r-1", "c-range", "cl-1", "Newest range"),
            ),
        )
        assertTrue(h.rubricDao.upsertRubric(rubric).isSome())
        val loaded = h.rubricDao.getRubricById("r-1").first()
        assertEquals(
            persistentListOf(
                Descriptor("r-1", "c-exec", "cl-1", "Exec text"),
                Descriptor("r-1", "c-range", "cl-1", "Newest range"),
            ),
            loaded?.descriptors,
        )
    }

    @Test
    fun storage_json_round_trip_preserves_rubric_store_data() {
        val json = Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
            isLenient = true
            prettyPrint = false
        }
        val data = RubricStoreData(
            rubrics = persistentListOf(sampleRubric("r-1")),
            evaluations = persistentListOf(
                StoredEvaluation("ev-1", "r-1", "Exam", "class-9b", persistentListOf(StoredRosterEntry("st-1", leftClass = true))),
            ),
            criterionGrades = persistentListOf(
                CriterionGrade("ev-1", "st-1", "c-range", "cl-1", 0.9),
            ),
            students = persistentListOf(Student("st-1", "Lena")),
            classes = persistentListOf(SchoolClass("class-9b", "9b", archived = true)),
        )
        val encoded = json.encodeToString(RubricStoreData.serializer(), data)
        val decoded = json.decodeFromString(RubricStoreData.serializer(), encoded)
        assertEquals(data, decoded)
    }

    @Test
    fun web_round_trip_of_fractional_thirds_through_store_json_is_exact() = runTest {
        val third = 1.0 / 3.0
        val thirds = Rubric(
            id = "r-thirds",
            name = "Thirds",
            gradeScaleId = "de-1-6",
            levelMode = LevelMode.Custom(
                persistentListOf(
                    CustomLevel("cl-a", "Top", 2.0 / 3.0),
                    CustomLevel("cl-b", "Mid", third),
                    CustomLevel("cl-c", "Low", 0.0),
                ),
            ),
            criteria = persistentListOf(
                Criterion(
                    id = "t-1",
                    name = "One",
                    weight = third,
                    subCriteria = persistentListOf(
                        Criterion("t-1a", "A", third),
                        Criterion("t-1b", "B", third),
                        Criterion("t-1c", "C", third),
                    ),
                ),
                Criterion("t-2", "Two", third),
                Criterion("t-3", "Three", third),
            ),
        )
        val writer = createHarness()
        assertTrue(writer.rubricDao.upsertRubric(sampleRubric("r-dist")).isSome())
        assertTrue(writer.rubricDao.upsertRubric(thirds).isSome())

        // Serialize what the store wrote exactly as KStore would persist it, then read it back through a fresh store.
        val json = Json { encodeDefaults = true }
        val encoded = json.encodeToString(RubricStoreData.serializer(), assertNotNull(writer.codec.current))
        assertTrue(encoded.contains("0.3333333333333333"))
        val reader = createHarness(initial = json.decodeFromString(RubricStoreData.serializer(), encoded))

        assertEquals(thirds, reader.rubricDao.getRubricById(thirds.id).first())
        assertEquals(sampleRubric("r-dist"), reader.rubricDao.getRubricById("r-dist").first())
    }

    @Test
    fun cascades_and_descriptor_grade_operations_preserve_distractors() = runTest {
        val h = createHarness()
        val distractor = sampleRubric("r-dist", prefix = "dist-")
        val rubric = sampleRubric("r-1")
        assertTrue(h.rubricDao.upsertRubric(distractor).isSome())
        assertTrue(h.rubricDao.upsertRubric(rubric).isSome())

        assertTrue(h.daos.seedEvaluation("ev-dist", distractor.id, "Dist", Student("st-2", "Jonas")).isSome())
        assertTrue(h.daos.seedEvaluation("ev-1", rubric.id, "Exam", Student("st-1", "Lena"), Student("st-2", "Jonas")).isSome())
        val eval1 = Evaluation(id = "ev-1", rubricId = rubric.id, name = "Exam", classId = ClassesDaos.ownClassId("ev-1"))

        val gDist = CriterionGrade("ev-dist", "st-2", "dist-c-exec", "cl-1", 0.8)
        val gRange = CriterionGrade("ev-1", "st-1", "c-range", "cl-1", null)
        val gChoice = CriterionGrade("ev-1", "st-1", "c-choice", "cl-2", null)
        val gExecJonas = CriterionGrade("ev-1", "st-2", "c-exec", "cl-1", 0.95)
        assertTrue(h.gradeDao.upsertCriterionGrade(gDist).isSome())
        assertTrue(h.gradeDao.upsertCriterionGrade(gRange).isSome())
        assertTrue(h.gradeDao.upsertCriterionGrade(gChoice).isSome())
        assertTrue(h.gradeDao.upsertCriterionGrade(gExecJonas).isSome())

        // Overwrite existing grade when distractor precedes it
        val gExecJonasUpdated = gExecJonas.copy(exactPercent = 0.88)
        assertTrue(h.gradeDao.upsertCriterionGrade(gExecJonasUpdated).isSome())
        assertEquals(listOf(gExecJonasUpdated), h.gradeDao.getGradesForStudent("ev-1", "st-2").first())

        // Removing c-choice and giving c-exec a sub-criterion deletes c-choice & c-exec grades while keeping gRange
        val updatedRubric = rubric.copy(
            criteria = persistentListOf(
                Criterion(
                    id = "c-vocab",
                    name = "Vocabulary",
                    weight = 0.5,
                    subCriteria = persistentListOf(Criterion(id = "c-range", name = "Range", weight = 1.0)),
                ),
                Criterion(
                    id = "c-exec",
                    name = "Execution",
                    weight = 0.5,
                    subCriteria = persistentListOf(Criterion(id = "c-fluency", name = "Fluency", weight = 1.0)),
                ),
            ),
        )
        assertTrue(h.rubricDao.upsertRubric(updatedRubric).isSome())
        assertEquals(listOf(gRange), h.gradeDao.getGradesForEvaluation("ev-1").first())
        assertTrue(h.rubricDao.getDescriptorsForRubric(rubric.id).first().none { it.criterionId == "c-choice" })

        // Batch upsertDescriptors + overwrite + deleteDescriptorsForCriterion
        val dFluency = Descriptor(rubric.id, "c-fluency", "cl-1", "Smooth")
        val dRangeUpdated = Descriptor(rubric.id, "c-range", "cl-1", "Very wide range")
        assertTrue(h.rubricDao.upsertDescriptors(listOf(dFluency, dRangeUpdated)).isSome())
        assertTrue(h.rubricDao.getDescriptorsForRubric(rubric.id).first().contains(dRangeUpdated))
        assertTrue(h.rubricDao.deleteDescriptorsForCriterion(rubric.id, "c-fluency").isSome())
        assertTrue(h.rubricDao.getDescriptorsForRubric(rubric.id).first().none { it.criterionId == "c-fluency" })

        // st-2 leaves ev-1's class -> a graded leaver: row and grades stay, gDist in ev-dist is untouched
        val gFluency = CriterionGrade("ev-1", "st-2", "c-fluency", "cl-1")
        assertTrue(h.gradeDao.upsertCriterionGrade(gFluency).isSome())
        assertTrue(h.daos.seedClass(ClassesDaos.ownClassId("ev-1"), "", Student("st-1", "Lena")).isSome())
        assertEquals(
            listOf("st-2" to true, "st-1" to false),
            h.evaluationDao.getEvaluationById("ev-1").first()?.students?.map { it.student.id to it.leftClass },
        )
        assertEquals(setOf(gRange, gFluency), h.gradeDao.getGradesForEvaluation("ev-1").first().toSet())
        assertEquals(listOf(gDist), h.gradeDao.getGradesForEvaluation("ev-dist").first())

        // Changing ev-1 rubricId -> distractor wipes ev-1 grades
        assertTrue(h.evaluationDao.upsertEvaluation(eval1.copy(rubricId = distractor.id)).isSome())
        assertTrue(h.gradeDao.getGradesForEvaluation("ev-1").first().isEmpty())
        assertEquals(listOf(gDist), h.gradeDao.getGradesForEvaluation("ev-dist").first())

        // Delete existing evaluation & criterion grades
        assertTrue(h.gradeDao.upsertCriterionGrade(CriterionGrade("ev-1", "st-1", "dist-c-exec", "cl-1")).isSome())
        assertTrue(h.gradeDao.deleteCriterionGrade("ev-1", "st-1", "dist-c-exec").isSome())
        assertTrue(h.gradeDao.getGradesForEvaluation("ev-1").first().isEmpty())
        assertTrue(h.evaluationDao.deleteEvaluation("ev-1").isSome())
        assertNull(h.evaluationDao.getEvaluationById("ev-1").first())

        // Delete target rubric leaves distractor & its grades intact
        assertTrue(h.rubricDao.deleteRubric(rubric.id).isSome())
        assertNull(h.rubricDao.getRubricById(rubric.id).first())
        assertEquals(listOf(gDist), h.gradeDao.getGradesForEvaluation("ev-dist").first())
    }

    @Test
    fun reactive_distinctUntilChanged_and_delete_grade_variants() = runTest {
        val h = createHarness()
        val r1 = sampleRubric("r-1")
        val r2 = sampleRubric("r-2", prefix = "r2-")
        assertTrue(h.rubricDao.upsertRubric(r1).isSome())
        assertTrue(h.rubricDao.upsertRubric(r2).isSome())

        h.rubricDao.getRubricById(r1.id).test {
            assertEquals(r1, awaitItem())
            // Updating r2 does not re-emit r1
            assertTrue(h.rubricDao.upsertRubric(r2.copy(name = "Renamed r2")).isSome())
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }

        assertTrue(h.daos.seedEvaluation("ev-1", r1.id, "Exam", Student("st-1", "Lena"), Student("st-2", "Ben")).isSome())
        val g1 = CriterionGrade("ev-1", "st-1", "c-range", "cl-1")
        val g2 = CriterionGrade("ev-1", "st-2", "c-exec", "cl-2")
        assertTrue(h.gradeDao.upsertCriterionGrade(g1).isSome())
        assertTrue(h.gradeDao.upsertCriterionGrade(g2).isSome())

        assertTrue(h.gradeDao.deleteGradesForCriteria(listOf("c-range")).isSome())
        assertEquals(listOf(g2), h.gradeDao.getGradesForEvaluation("ev-1").first())
        assertTrue(h.gradeDao.deleteGradesForStudent("ev-1", "st-2").isSome())
        assertTrue(h.gradeDao.getGradesForEvaluation("ev-1").first().isEmpty())

        assertTrue(h.gradeDao.upsertCriterionGrade(g1).isSome())
        assertTrue(h.gradeDao.deleteGradesForEvaluation("ev-1").isSome())
        assertTrue(h.gradeDao.getGradesForEvaluation("ev-1").first().isEmpty())
    }

    @Test
    fun reliability_parity_null_recovery_fk_guards_encode_errors_and_noop_skip_writes() = runTest {
        val h = createHarness(initial = null)
        val rubric = sampleRubric("r-1")
        assertTrue(h.rubricDao.upsertRubric(rubric).isSome())
        assertEquals(rubric, h.rubricDao.getRubricById(rubric.id).first())
        assertTrue(h.daos.seedEvaluation("ev-1", "r-1", "Exam", Student("st-1", "Lena")).isSome())

        val writesBefore = h.codec.encodeCalls
        assertTrue(
            h.rubricDao.upsertRubric(
                Rubric("r-thief", "Thief", gradeScaleId = "de", criteria = persistentListOf(Criterion("c-exec", "Stolen", 1.0))),
            ).isNone(),
        )
        assertTrue(h.rubricDao.deleteRubric("missing").isNone())
        assertTrue(h.evaluationDao.deleteEvaluation("missing").isNone())
        assertTrue(h.evaluationDao.upsertEvaluation(Evaluation("ev-x", "missing-rubric", "Bad", classId = "class-ev-1")).isNone())
        assertTrue(h.rubricDao.upsertDescriptor(Descriptor("missing-rubric", "c-range", "cl-1", "X")).isNone())
        assertTrue(h.rubricDao.upsertDescriptor(Descriptor("r-1", "c-vocab", "cl-1", "Parent")).isNone())
        assertTrue(h.gradeDao.upsertCriterionGrade(CriterionGrade("missing-ev", "st-1", "c-range", "cl-1")).isNone())
        assertTrue(h.gradeDao.upsertCriterionGrade(CriterionGrade("ev-1", "missing-st", "c-range", "cl-1")).isNone())
        assertTrue(h.gradeDao.upsertCriterionGrade(CriterionGrade("ev-1", "st-1", "c-vocab", "cl-1")).isNone())
        assertTrue(h.gradeDao.deleteCriterionGrade("missing-ev", "st-1", "c-range").isSome())
        assertTrue(h.gradeDao.deleteGradesForCriteria(emptyList()).isSome())
        assertTrue(h.rubricDao.deleteDescriptorsForCriterion(rubric.id, "non-existent").isSome())
        assertEquals(writesBefore, h.codec.encodeCalls)
        assertTrue(h.rubricDao.upsertDescriptors(emptyList()).isSome())

        val failHarness = createHarness(
            initial = RubricStoreData(
                rubrics = persistentListOf(rubric),
                evaluations = persistentListOf(
                    StoredEvaluation("ev-1", rubric.id, "Exam", "class-9b", persistentListOf(StoredRosterEntry("st-1"))),
                ),
                students = persistentListOf(Student("st-1", "Lena")),
                classes = persistentListOf(SchoolClass("class-9b", "9b", studentIds = persistentListOf("st-1"))),
            ),
            failEncode = true,
        )
        assertTrue(failHarness.rubricDao.upsertRubric(rubric.copy(name = "Fail")).isNone())
        assertTrue(failHarness.rubricDao.deleteRubric(rubric.id).isNone())
        assertTrue(failHarness.evaluationDao.upsertEvaluation(Evaluation("ev-2", rubric.id, "Fail", classId = "class-9b")).isNone())
        assertTrue(failHarness.evaluationDao.deleteEvaluation("ev-1").isNone())
        assertTrue(failHarness.gradeDao.upsertCriterionGrade(CriterionGrade("ev-1", "st-1", "c-range", "cl-1")).isNone())
    }

    @Test
    fun grade_reads_are_ordered_by_evaluation_student_criterion_regardless_of_insert_order() = runTest {
        createHarness().let { h ->
            val rubric = sampleRubric("r-1")
            assertTrue(h.rubricDao.upsertRubric(rubric).isSome())
            assertTrue(h.daos.seedClass("class-1", "9b", Student("st-b", "Ben"), Student("st-a", "Ana")).isSome())
            assertTrue(h.evaluationDao.upsertEvaluation(Evaluation("ev-2", rubric.id, "Later", classId = "class-1")).isSome())
            assertTrue(h.evaluationDao.upsertEvaluation(Evaluation("ev-1", rubric.id, "Earlier", classId = "class-1")).isSome())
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

    /** The rows share the table with custom levels, so nothing of one mode may stay behind for the other. */
    @Test
    fun levels_of_a_deleted_scale_round_trip_and_are_cleared_again() = runTest {
        val h = createHarness()
        val stored = sampleRubric("r-1").copy(levelMode = LevelMode.OnePerGrade)
        val deletedLevels = persistentListOf(CustomLevel("g2", "2+", 0.88), CustomLevel("g1", "3", 0.63), CustomLevel("g9", "6", 0.0))
        val distractor = sampleRubric("r-2", prefix = "x-").copy(levelMode = LevelMode.Custom(deletedLevels))
        assertTrue(h.rubricDao.upsertRubric(distractor).isSome())
        assertTrue(h.rubricDao.upsertRubric(stored).isSome())

        assertTrue(h.rubricDao.upsertRubric(stored.copy(deletedScaleLevels = deletedLevels)).isSome())
        assertEquals(stored.copy(deletedScaleLevels = deletedLevels), h.rubricDao.getRubricById("r-1").first())
        assertEquals(listOf(distractor, stored.copy(deletedScaleLevels = deletedLevels)), h.rubricDao.getRubrics().first())

        assertTrue(h.rubricDao.upsertRubric(stored).isSome())
        assertEquals(stored, h.rubricDao.getRubricById("r-1").first())
        assertEquals(distractor, h.rubricDao.getRubricById("r-2").first())
    }

    @Test
    fun wizardShapedRubric_roundTrips() = runTest {
        val h = createHarness()
        val first = wizardShapedRubric("r-wiz-1")
        val second = wizardShapedRubric("r-wiz-2")
        assertTrue(h.rubricDao.upsertRubric(first).isSome())
        assertTrue(h.rubricDao.upsertRubric(second).isSome())
        assertEquals(first, h.rubricDao.getRubricById("r-wiz-1").first())
        assertEquals(second, h.rubricDao.getRubricById("r-wiz-2").first())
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
        levelMode = LevelMode.Custom(
            persistentListOf(
                CustomLevel("${prefix}cl-1", "Excellent", 0.8),
                CustomLevel("${prefix}cl-2", "Not yet", 0.0),
            ),
        ),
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
            Descriptor(id, "${prefix}c-choice", "${prefix}cl-2", "Limited"),
            Descriptor(id, "${prefix}c-range", "${prefix}cl-1", "Wide range"),
        ),
        isDraft = false,
    )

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
