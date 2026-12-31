package de.felixlf.gradingscale2.entities.usecases.rubric

import app.cash.turbine.test
import arrow.core.Either
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.DeleteRubricError
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.FakeCriterionGradeDao
import de.felixlf.gradingscale2.entities.repositories.FakeEvaluationDao
import de.felixlf.gradingscale2.entities.repositories.FakeRubricDao
import de.felixlf.gradingscale2.entities.repositories.FakeRubricStateHolder
import de.felixlf.gradingscale2.entities.repositories.RepositoryScopeFactory
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import de.felixlf.gradingscale2.entities.repositories.RubricRepositoryImpl
import de.felixlf.gradingscale2.entities.rubric.DescriptorEdit
import de.felixlf.gradingscale2.entities.rubric.DescriptorEdits
import de.felixlf.gradingscale2.entities.rubric.RubricDraft
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RubricUseCasesTest {

    private class TestHarness(scope: TestScope) {
        val state = FakeRubricStateHolder()
        val rubricRepo = RubricRepositoryImpl(FakeRubricDao(state), RepositoryScopeFactory { scope.backgroundScope })
        val evalRepo = EvaluationRepositoryImpl(FakeEvaluationDao(state))
        val gradeRepo = CriterionGradeRepositoryImpl(FakeCriterionGradeDao(state))

        private var seq = 0
        val idGenerator = RubricIdGenerator { "gen-${++seq}" }

        val getRubrics = GetRubricsUseCaseImpl(rubricRepo)
        val getRubric = GetRubricUseCaseImpl(rubricRepo)
        val upsertRubric = UpsertRubricUseCaseImpl(rubricRepo, idGenerator)
        val deleteRubric = DeleteRubricUseCaseImpl(rubricRepo)
        val duplicateRubric = DuplicateRubricUseCaseImpl(rubricRepo, idGenerator)
        val getRubricUsage = GetRubricUsageUseCaseImpl(evalRepo, gradeRepo)
        val getCriteriaGradeCount = GetCriteriaGradeCountUseCaseImpl(gradeRepo)
        val getCriterionGradeCount = GetCriterionGradeCountUseCaseImpl(rubricRepo, getCriteriaGradeCount)
        val setCriterionGrade = SetCriterionGradeUseCaseImpl(gradeRepo)
        val clearCriterionGrade = ClearCriterionGradeUseCaseImpl(gradeRepo)
        val getEvaluation = GetEvaluationUseCaseImpl(evalRepo)
        val upsertEvaluation = UpsertEvaluationUseCaseImpl(evalRepo, idGenerator)
        val deleteEvaluation = DeleteEvaluationUseCaseImpl(evalRepo)
    }

    @Test
    fun upsertRubric_generates_id_for_blank_and_whitespace_persists_draft_flag_and_normalizes_descriptors() = runTest {
        val harness = TestHarness(this)
        val distractor = Rubric("r-dist", "Distractor", gradeScaleId = "de", criteria = persistentListOf(Criterion("c-d", "D", 1.0)))
        assertEquals(Some("r-dist"), harness.upsertRubric(distractor))

        val draftRubric = Rubric(
            id = "   ",
            name = "Draft rubric",
            gradeScaleId = "de",
            criteria = persistentListOf(Criterion("c-1", "Content", 1.0)),
            descriptors = persistentListOf(Descriptor("stale-id", "c-1", "de-1", "Great")),
            isDraft = false,
        )

        val savedId = harness.upsertRubric(draftRubric, isDraft = true).getOrNull()
        assertEquals("gen-1", savedId)

        val loaded = harness.getRubric("gen-1").first()
        assertNotNull(loaded)
        assertTrue(loaded.isDraft)
        assertEquals("gen-1", loaded.descriptors.single().rubricId)
        assertEquals(2, harness.getRubrics().first().size)

        // Overload without explicit isDraft preserves rubric.isDraft and normalizes stale descriptor rubricId
        val nonBlankWithStaleDesc = loaded.copy(
            isDraft = false,
            descriptors = persistentListOf(Descriptor("wrong", "c-1", "de-1", "Updated")),
        )
        assertEquals(Some("gen-1"), harness.upsertRubric(nonBlankWithStaleDesc))
        val published = assertNotNull(harness.getRubric("gen-1").first())
        assertFalse(published.isDraft)
        assertEquals("gen-1", published.descriptors.single().rubricId)

        assertEquals(Unit.right(), harness.deleteRubric("gen-1"))
        assertNull(harness.getRubric("gen-1").first())
        assertEquals(listOf("r-dist"), harness.state.snapshot.value.rubrics.map { it.id })
        assertEquals(Unit.right(), harness.deleteRubric("missing"))
    }

    @Test
    fun deleteRubric_says_why_it_deleted_nothing() = runTest {
        val harness = TestHarness(this)
        listOf("r-dist", "r-1").forEach { id ->
            val rubric = Rubric(id, id, gradeScaleId = "de", criteria = persistentListOf(Criterion("c-$id", "C", 1.0)))
            assertTrue(harness.upsertRubric(rubric).isSome())
        }
        harness.state.seedClass("class-1", "9b", Student("s1", "Anna"))
        mapOf("ev-dist" to "r-dist", "ev-1" to "r-1", "ev-2" to "r-1").forEach { (id, rubricId) ->
            assertTrue(harness.upsertEvaluation(Evaluation(id, rubricId, id, classId = "class-1")).isSome())
        }
        val stored = harness.state.snapshot.value

        assertEquals(DeleteRubricError.UsedByEvaluations(2).left(), harness.deleteRubric("r-1"))
        harness.state.shouldFail = true
        assertEquals(DeleteRubricError.WriteFailed.left(), harness.deleteRubric("r-1"))
        assertEquals(stored, harness.state.snapshot.value)
    }

    @Test
    fun duplicateRubric_copies_all_fields_custom_levels_and_descriptors_and_drops_orphans() = runTest {
        val harness = TestHarness(this)
        val distractor = Rubric("r-0", "Distractor", gradeScaleId = "de", criteria = persistentListOf(Criterion("c-0", "D", 1.0)))
        assertTrue(harness.upsertRubric(distractor).isSome())

        val customSource = Rubric(
            id = "src-custom",
            name = "Project Rubric",
            subject = "Physics",
            gradeScaleId = "points-15",
            levelMode = LevelMode.Custom(
                persistentListOf(
                    CustomLevel("cl-1", "Excellent", 2.0 / 3.0),
                    CustomLevel("cl-2", "Not yet", 0.0),
                ),
            ),
            criteria = persistentListOf(
                Criterion(
                    id = "m-1",
                    name = "Research",
                    weight = 0.6,
                    subCriteria = persistentListOf(
                        Criterion("s-1", "Sources", 0.5),
                        Criterion("s-2", "Method", 0.5),
                    ),
                ),
                Criterion("m-2", "Presentation", 0.4),
            ),
            descriptors = persistentListOf(
                Descriptor("src-custom", "m-2", "cl-2", "Unclear"),
                Descriptor("src-custom", "s-1", "cl-2", "Limited sources"),
                Descriptor("src-custom", "s-1", "cl-1", "Thorough sources"),
            ),
            isDraft = true,
        )
        assertTrue(harness.upsertRubric(customSource).isSome())

        val duplicated = harness.duplicateRubric("src-custom", newName = "Project Rubric Copy").getOrNull()
        assertNotNull(duplicated)
        assertNotEquals(customSource.id, duplicated.id)
        assertEquals("Project Rubric Copy", duplicated.name)
        assertEquals("Physics", duplicated.subject)
        assertEquals("points-15", duplicated.gradeScaleId)
        assertTrue(duplicated.isDraft)

        val dupMainIds = duplicated.criteria.map { it.id }
        val dupSubIds = duplicated.criteria.flatMap { it.subCriteria }.map { it.id }
        assertEquals(2, dupMainIds.distinct().size)
        assertTrue(dupMainIds.none { it in setOf("m-1", "m-2") })
        assertTrue(dupSubIds.none { it in setOf("s-1", "s-2") })
        assertEquals(listOf("Research", "Presentation"), duplicated.criteria.map { it.name })
        assertEquals(listOf(0.6, 0.4), duplicated.criteria.map { it.weight })
        assertEquals(listOf("Sources", "Method"), duplicated.criteria[0].subCriteria.map { it.name })
        assertEquals(listOf(0.5, 0.5), duplicated.criteria[0].subCriteria.map { it.weight })

        val dupLevels = (duplicated.levelMode as LevelMode.Custom).levels
        assertTrue(dupLevels.map { it.id }.none { it in setOf("cl-1", "cl-2") })
        assertEquals(listOf("Excellent", "Not yet"), dupLevels.map { it.name })
        assertEquals(listOf(2.0 / 3.0, 0.0), dupLevels.map { it.startPercent })

        val newS1Id = duplicated.criteria[0].subCriteria[0].id
        val newM2Id = duplicated.criteria[1].id
        val expectedSortedDescriptors = listOf(
            Descriptor(duplicated.id, newS1Id, dupLevels[0].id, "Thorough sources"),
            Descriptor(duplicated.id, newS1Id, dupLevels[1].id, "Limited sources"),
            Descriptor(duplicated.id, newM2Id, dupLevels[1].id, "Unclear"),
        )
        assertEquals(expectedSortedDescriptors, duplicated.descriptors)
        assertEquals(duplicated, harness.getRubric(duplicated.id).first())
        // Source remains unmodified
        assertEquals(
            customSource.copy(
                descriptors = customSource.descriptors.sortedWith(
                    compareBy(Descriptor::criterionId, Descriptor::levelKey),
                ).let { persistentListOf(it[0], it[1], it[2]) },
            ),
            harness.getRubric("src-custom").first(),
        )

        // OnePerGrade preserves grade UUID keys & default name overload
        val onePerGradeSource = customSource.copy(
            id = "src-one",
            levelMode = LevelMode.OnePerGrade,
            criteria = persistentListOf(
                Criterion(
                    id = "one-m-1",
                    name = "Research",
                    weight = 0.6,
                    subCriteria = persistentListOf(
                        Criterion("one-s-1", "Sources", 0.5),
                        Criterion("one-s-2", "Method", 0.5),
                    ),
                ),
                Criterion("one-m-2", "Presentation", 0.4),
            ),
            descriptors = persistentListOf(Descriptor("src-one", "one-m-2", "grade-uuid-1", "Top")),
            isDraft = false,
        )
        assertTrue(harness.upsertRubric(onePerGradeSource).isSome())
        val dupOne = harness.duplicateRubric("src-one").getOrNull()
        assertNotNull(dupOne)
        assertEquals("Project Rubric", dupOne.name)
        assertFalse(dupOne.isDraft)
        assertEquals("grade-uuid-1", dupOne.descriptors.single().levelKey)

        // The copy of a deleted scale goes with it, so the duplicate can still carry its texts to another scale
        val deletedLevels = persistentListOf(CustomLevel("grade-uuid-1", "1", 0.5), CustomLevel("grade-uuid-2", "2", 0.0))
        assertTrue(harness.upsertRubric(onePerGradeSource.copy(deletedScaleLevels = deletedLevels)).isSome())
        val dupOfDeleted = assertNotNull(harness.duplicateRubric("src-one").getOrNull())
        assertEquals(deletedLevels, dupOfDeleted.deletedScaleLevels)
        val newScale = GradeScale(
            id = "new",
            gradeScaleName = "New",
            totalPoints = 10.0,
            grades = persistentListOf(
                Grade(namedGrade = "A", percentage = 0.5, idOfGradeScale = "new", nameOfScale = "New", uuid = "new-a"),
                Grade(namedGrade = "B", percentage = 0.0, idOfGradeScale = "new", nameOfScale = "New", uuid = "new-b"),
            ),
        )
        val onNewScale = RubricDraft.fromRubric(dupOfDeleted).withGradeScale(newScale, previousScale = null).draft
        assertEquals(
            listOf("new-a" to "Top"),
            onNewScale.toRubricForSave(newScale, isDraft = false).descriptors.map { it.levelKey to it.text },
        )

        // Empty custom levels round-trip
        val emptyCustom =
            Rubric(
                "src-empty",
                "Empty",
                gradeScaleId = "de",
                levelMode = LevelMode.Custom(persistentListOf()),
                criteria = persistentListOf(),
            )
        assertTrue(harness.upsertRubric(emptyCustom).isSome())
        val dupEmpty = harness.duplicateRubric("src-empty").getOrNull()
        assertNotNull(dupEmpty)
        assertEquals(LevelMode.Custom(persistentListOf()), dupEmpty.levelMode)

        // Missing source -> None
        assertTrue(harness.duplicateRubric("does-not-exist").isNone())

        // Orphan descriptor is filtered out & upsert failure propagates None
        val orphanSource = onePerGradeSource.copy(
            id = "src-orphan",
            descriptors = persistentListOf(
                Descriptor("src-orphan", "non-existent-criterion", "grade-uuid-1", "Orphan"),
                Descriptor("src-orphan", "one-m-2", "grade-uuid-1", "Kept"),
            ),
        )
        val stubRepo = object : RubricRepository {
            override val rubrics: SharedFlow<ImmutableList<Rubric>> = MutableSharedFlow()
            override fun getRubricById(id: String): Flow<Rubric?> = flowOf(orphanSource)
            override suspend fun upsertRubric(rubric: Rubric): Option<String> = Some(rubric.id)
            override suspend fun deleteRubric(rubricId: String): Either<DeleteRubricError, Unit> = Unit.right()
            override fun getDescriptorsForRubric(rubricId: String): Flow<ImmutableList<Descriptor>> = flowOf(persistentListOf())
            override suspend fun upsertDescriptor(descriptor: Descriptor): Option<Unit> = None
            override suspend fun upsertDescriptors(descriptors: List<Descriptor>): Option<Unit> = None
            override suspend fun deleteDescriptorsForCriterion(rubricId: String, criterionId: String): Option<Unit> = None
        }
        val dupWithOrphan = DuplicateRubricUseCaseImpl(stubRepo, RubricIdGenerator { "dup-id" })("src-orphan").getOrNull()
        assertNotNull(dupWithOrphan)
        assertEquals(1, dupWithOrphan.descriptors.size)
        assertEquals("Kept", dupWithOrphan.descriptors.single().text)

        harness.state.shouldFail = true
        assertTrue(harness.duplicateRubric("src-custom").isNone())
    }

    @Test
    fun getRubricUsage_and_criterionGradeCount_track_multi_eval_students_distractors_and_turbine_updates() = runTest {
        val harness = TestHarness(this)
        val distractor = Rubric(
            id = "r-dist",
            name = "Distractor",
            gradeScaleId = "de",
            criteria = persistentListOf(Criterion("dist-c", "Dist", 1.0)),
        )
        val rubric = Rubric(
            id = "r-1",
            name = "Oral",
            gradeScaleId = "de",
            criteria = persistentListOf(
                Criterion(
                    id = "c-grammar",
                    name = "Grammar",
                    weight = 0.5,
                    subCriteria = persistentListOf(
                        Criterion("c-accents", "Accents", 0.5),
                        Criterion("c-conj", "Conjugation", 0.5),
                    ),
                ),
                Criterion("c-exec", "Execution", 0.5),
            ),
        )
        assertTrue(harness.upsertRubric(distractor).isSome())
        assertTrue(harness.upsertRubric(rubric).isSome())

        harness.state.seedClass("class-dist", "Dist", Student("s1", "Anna"))
        harness.state.seedClass("class-9a", "9a", Student("s1", "Anna"), Student("s2", "Ben"))
        harness.state.seedClass("class-9b", "9b", Student("s1", "Anna"))
        val distEvalId = harness.upsertEvaluation(Evaluation("ev-dist", "r-dist", "Dist", classId = "class-dist")).getOrNull()!!
        assertTrue(harness.setCriterionGrade(CriterionGrade(distEvalId, "s1", "dist-c", "de-1")).isSome())

        assertEquals(
            RubricUsage(gradedEvaluationCount = 0, gradedStudentCount = 0, totalEvaluationCount = 0),
            harness.getRubricUsage("r-1").first(),
        )

        // Start grading creates with a blank id and opens the returned one, so both must be the generated id.
        val eval1Id = harness.upsertEvaluation(
            Evaluation("   ", "r-1", "Class 9a", classId = "class-9a"),
        ).getOrNull()!!
        assertEquals("gen-1", eval1Id)
        assertEquals(listOf("ev-dist", "gen-1"), harness.state.snapshot.value.evaluations.map { it.id })
        val eval2Id = harness.upsertEvaluation(
            Evaluation("ev-2", "r-1", "Class 9b", classId = "class-9b"),
        ).getOrNull()!!
        assertEquals(2, harness.evalRepo.getEvaluationsByRubricId("r-1").first().size)
        assertTrue(harness.evalRepo.getEvaluationsByRubricId("unknown").first().isEmpty())
        assertNotNull(harness.getEvaluation(eval1Id).first())
        assertNull(harness.getEvaluation("unknown").first())

        harness.getRubricUsage("r-1").test {
            val ungraded = awaitItem()
            assertEquals(RubricUsage(gradedEvaluationCount = 0, gradedStudentCount = 0, totalEvaluationCount = 2), ungraded)
            assertFalse(ungraded.isInUse)

            // Same studentId "s1" graded in ev1 only -> 1 of 2 evals graded
            assertTrue(harness.setCriterionGrade(CriterionGrade(eval1Id, "s1", "c-accents", "de-1")).isSome())
            val oneEvalGraded = awaitItem()
            assertEquals(RubricUsage(gradedEvaluationCount = 1, gradedStudentCount = 1, totalEvaluationCount = 2), oneEvalGraded)
            assertTrue(oneEvalGraded.isInUse)

            // Same studentId "s1" also graded in ev2 -> gradedStudentCount = 2 (distinct (evalId, studentId)), evalCount = 2
            assertTrue(harness.setCriterionGrade(CriterionGrade(eval2Id, "s1", "c-conj", "de-2")).isSome())
            assertEquals(RubricUsage(gradedEvaluationCount = 2, gradedStudentCount = 2, totalEvaluationCount = 2), awaitItem())

            // Grading another criterion for same (eval1Id, s1) doesn't change usage counts -> distinctUntilChanged suppresses
            assertTrue(harness.setCriterionGrade(CriterionGrade(eval1Id, "s1", "c-exec", "de-1")).isSome())
            expectNoEvents()

            // Grading s2 in eval1
            assertTrue(harness.setCriterionGrade(CriterionGrade(eval1Id, "s2", "c-exec", "de-2")).isSome())
            assertEquals(RubricUsage(gradedEvaluationCount = 2, gradedStudentCount = 3, totalEvaluationCount = 2), awaitItem())

            cancelAndIgnoreRemainingEvents()
        }

        // Verify criterion grade counts (distractors precede target main c-exec and target sub c-conj)
        assertEquals(
            CriterionGradeCount(gradeCount = 2, studentCount = 2, evaluationCount = 2),
            harness.getCriterionGradeCount("r-1", "c-grammar").first(),
        )
        assertEquals(
            CriterionGradeCount(gradeCount = 1, studentCount = 1, evaluationCount = 1),
            harness.getCriterionGradeCount("r-1", "c-conj").first(),
        )
        assertEquals(
            CriterionGradeCount(gradeCount = 2, studentCount = 2, evaluationCount = 1),
            harness.getCriterionGradeCount("r-1", "c-exec").first(),
        )
        assertEquals(CriterionGradeCount(0, 0, 0), harness.getCriterionGradeCount("missing", "c-exec").first())
        assertEquals(CriterionGradeCount(0, 0, 0), harness.getCriterionGradeCount("r-1", "unknown").first())
        assertEquals(CriterionGradeCount(0, 0, 0), harness.getCriterionGradeCount("r-1", "dist-c").first())
        assertEquals(CriterionGradeCount(0, 0, 0), harness.getCriteriaGradeCount(persistentListOf()).first())

        // Same studentId in 2 evals for same criterion
        assertTrue(harness.setCriterionGrade(CriterionGrade(eval2Id, "s1", "c-exec", "de-1")).isSome())
        harness.getCriterionGradeCount("r-1", "c-exec").test {
            assertEquals(CriterionGradeCount(gradeCount = 3, studentCount = 3, evaluationCount = 2), awaitItem())
            assertTrue(harness.clearCriterionGrade(eval1Id, "s2", "c-exec").isSome())
            assertEquals(CriterionGradeCount(gradeCount = 2, studentCount = 2, evaluationCount = 2), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        assertTrue(harness.deleteEvaluation(eval2Id).isSome())
        assertTrue(harness.deleteEvaluation("missing").isNone())
        assertTrue(harness.setCriterionGrade(CriterionGrade("missing-ev", "s1", "c-exec", "de-1")).isNone())
    }

    @Test
    fun upsertRubric_persistsDescriptorEdits_includingBlank() = runTest {
        val harness = TestHarness(this)
        val distractorDescriptors = persistentListOf(
            Descriptor("r-dist", "c-d", "de-1", "Distractor best"),
            Descriptor("r-dist", "c-d", "de-2", ""),
        )
        val distractor = Rubric(
            id = "r-dist",
            name = "Distractor",
            gradeScaleId = "de",
            criteria = persistentListOf(Criterion("c-d", "D", 1.0)),
            descriptors = distractorDescriptors,
        )
        assertEquals(Some("r-dist"), harness.upsertRubric(distractor))
        val otherCell = Descriptor("r-desc", "c-conj", "de-1", "Conjugates fluently")
        val rubric = Rubric(
            id = "r-desc",
            name = "Oral exam",
            gradeScaleId = "de",
            criteria = persistentListOf(
                Criterion(
                    "c-grammar",
                    "Grammar",
                    0.7,
                    persistentListOf(Criterion("c-accents", "Accents", 0.5), Criterion("c-conj", "Conjugation", 0.5)),
                ),
                Criterion("c-exec", "Execution", 0.3),
            ),
            descriptors = persistentListOf(otherCell),
        )
        assertEquals(Some("r-desc"), harness.upsertRubric(rubric))

        suspend fun editAndReload(text: String): Rubric {
            val current = assertNotNull(harness.getRubric("r-desc").first())
            val edited = DescriptorEdits.applyTo(current, DescriptorEdit(criterionId = "c-accents", levelKey = "de-1", text = text))
            assertEquals(Some("r-desc"), harness.upsertRubric(edited))
            return assertNotNull(harness.getRubric("r-desc").first())
        }

        // Storage order is the backend's (sorted by cell), so compare as sets; the size check rules out duplicates.
        val written = editAndReload("Places every accent")
        assertEquals(setOf(otherCell, Descriptor("r-desc", "c-accents", "de-1", "Places every accent")), written.descriptors.toSet())
        assertEquals(2, written.descriptors.size)

        val overwritten = editAndReload("Places most accents")
        assertEquals(setOf(otherCell, Descriptor("r-desc", "c-accents", "de-1", "Places most accents")), overwritten.descriptors.toSet())
        assertEquals(2, overwritten.descriptors.size)

        val cleared = editAndReload("")
        assertEquals(setOf(otherCell, Descriptor("r-desc", "c-accents", "de-1", "")), cleared.descriptors.toSet())
        assertEquals(2, cleared.descriptors.size)

        assertEquals(distractorDescriptors, assertNotNull(harness.getRubric("r-dist").first()).descriptors)
    }

    @Test
    fun setCriterionGrade_refusesADamagedGrade_andKeepsTheStoredOne() = runTest {
        val harness = TestHarness(this)
        val rubric = Rubric("r-1", "Oral", gradeScaleId = "de", criteria = persistentListOf(Criterion("c-exec", "Execution", 1.0)))
        assertTrue(harness.upsertRubric(rubric).isSome())
        harness.state.seedClass("class-9a", "9a", Student("s1", "Anna"))
        assertTrue(harness.upsertEvaluation(Evaluation("e1", "r-1", "Class 9a", classId = "class-9a")).isSome())
        val evaluationId = harness.state.snapshot.value.evaluations.single().id
        val stored = CriterionGrade(evaluationId, "s1", "c-exec", "de-1", exactPercent = 1.0)
        assertTrue(harness.setCriterionGrade(stored).isSome())

        listOf(1.0001, -0.0001, Double.NaN, Double.POSITIVE_INFINITY).forEach { invalid ->
            assertTrue(harness.setCriterionGrade(stored.copy(exactPercent = invalid)).isNone(), "$invalid")
        }

        assertEquals(listOf(stored), harness.gradeRepo.getGradesForEvaluation(evaluationId).first())
    }
}
