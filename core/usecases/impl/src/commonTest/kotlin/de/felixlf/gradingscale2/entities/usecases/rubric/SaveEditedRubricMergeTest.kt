package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.FakeCriterionGradeDao
import de.felixlf.gradingscale2.entities.repositories.FakeEvaluationDao
import de.felixlf.gradingscale2.entities.repositories.FakeRubricDao
import de.felixlf.gradingscale2.entities.repositories.FakeRubricStateHolder
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.MockGradeScaleDao
import de.felixlf.gradingscale2.entities.repositories.RepositoryScopeFactory
import de.felixlf.gradingscale2.entities.repositories.RubricRepositoryImpl
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The editor saves a rubric that somebody else stored in the meantime (#114). */
class SaveEditedRubricMergeTest {

    private fun scale(id: String, vararg gradeIds: String) = GradeScale(
        id = id,
        gradeScaleName = id,
        totalPoints = 10.0,
        grades = gradeIds
            .mapIndexed { index, gradeId ->
                Grade(namedGrade = gradeId, percentage = 0.9 - index * 0.2, idOfGradeScale = id, nameOfScale = id, uuid = gradeId)
            }
            .toPersistentList(),
    )

    private val distractorScale = scale("us", "us-1", "us-2")
    private val german = scale("de", "de-1", "de-2")
    private val austrian = scale("at", "at-1", "at-2")

    private class Harness(scope: TestScope, scales: List<GradeScale>) {
        private val state = FakeRubricStateHolder()
        private val rubricRepository = RubricRepositoryImpl(FakeRubricDao(state), RepositoryScopeFactory { scope.backgroundScope })
        private val evaluationRepository = EvaluationRepositoryImpl(FakeEvaluationDao(state))
        private val gradeRepository = CriterionGradeRepositoryImpl(FakeCriterionGradeDao(state))
        private val scaleRepository =
            GradeScaleRepositoryImpl(MockGradeScaleDao(scales.toPersistentList()), scope.backgroundScope)
        private val upsertRubric = UpsertRubricUseCaseImpl(rubricRepository) { "generated" }
        private val upsertEvaluation = UpsertEvaluationUseCaseImpl(evaluationRepository) { "generated-evaluation" }
        private val setGrade = SetCriterionGradeUseCaseImpl(gradeRepository)
        val save = SaveEditedRubricUseCaseImpl(rubricRepository, gradeRepository, upsertRubric, scaleRepository)

        val grades: List<CriterionGrade> get() = state.snapshot.value.grades

        /** A write that did not go through the editor. */
        suspend fun store(rubric: Rubric) = assertTrue(upsertRubric(rubric).isSome())

        suspend fun stored(): Rubric = rubricRepository.getRubricById("r-1").first()!!

        suspend fun gradeOneStudent(vararg grades: CriterionGrade) {
            state.seedClass("class-1", "9a", Student("s1", "Anna"))
            assertTrue(upsertEvaluation(Evaluation("ev-1", "r-1", "9a", classId = "class-1")).isSome())
            grades.forEach { assertTrue(setGrade(it).isSome()) }
        }
    }

    private suspend fun TestScope.harness(
        stored: Rubric,
        scales: List<GradeScale> = listOf(distractorScale, german, austrian),
    ) = Harness(this, scales).apply { store(stored) }

    private fun leaf(id: String, weight: Double) = Criterion(id = id, name = id, weight = weight)

    private fun text(criterionId: String, levelKey: String, text: String) = Descriptor("r-1", criterionId, levelKey, text)

    private val opened = Rubric(
        id = "r-1",
        name = "Oral exam",
        gradeScaleId = "de",
        criteria = persistentListOf(leaf("vocabulary", 0.6), leaf("grammar", 0.4)),
        descriptors = persistentListOf(text("grammar", "de-1", "Few slips"), text("vocabulary", "de-1", "Rich")),
    )

    private fun Rubric.withText(criterionId: String, levelKey: String, text: String): Rubric = copy(
        descriptors = (
            descriptors.filterNot { it.criterionId == criterionId && it.levelKey == levelKey } +
                text(criterionId, levelKey, text)
            ).toPersistentList(),
    )

    private fun Rubric.textOf(criterionId: String, levelKey: String): String? =
        descriptors.firstOrNull { it.criterionId == criterionId && it.levelKey == levelKey }?.text

    private fun copyOf(vararg gradeIds: String) = gradeIds.map { CustomLevel(id = it, name = it, startPercent = 0.0) }.toPersistentList()

    @Test
    fun descriptorChangedElsewhere_survivesTheSave() = runTest {
        val harness = harness(opened.withText("vocabulary", "de-1", "Very rich"))

        harness.save(opened, opened.copy(name = "Renamed"), persistentListOf())

        val stored = harness.stored()
        assertEquals("Renamed", stored.name)
        assertEquals("Very rich", stored.textOf("vocabulary", "de-1"))
        assertEquals("Few slips", stored.textOf("grammar", "de-1"))
    }

    /** The second save is based on the editor's copy, which never saw the change from elsewhere. */
    @Test
    fun laterSaves_keepTheChangeFromElsewhere_andWriteATeachersRevert() = runTest {
        val harness = harness(opened.withText("vocabulary", "de-1", "Very rich"))
        val first = opened.copy(name = "Renamed")
        harness.save(opened, first, persistentListOf())
        val second = first.withText("grammar", "de-2", "Some slips")

        harness.save(first, second, persistentListOf())

        assertEquals("Very rich", harness.stored().textOf("vocabulary", "de-1"))
        assertEquals("Some slips", harness.stored().textOf("grammar", "de-2"))

        harness.save(second, second.copy(name = opened.name), persistentListOf())

        assertEquals("Oral exam", harness.stored().name)
        assertEquals("Very rich", harness.stored().textOf("vocabulary", "de-1"))
    }

    @Test
    fun partChangedOnBothSides_isTheEditors_otherPartsAreTheStoredOnes() = runTest {
        val elsewhere = opened.copy(name = "Their name", subject = "Their subject").withText("grammar", "de-1", "Their text")
        val harness = harness(elsewhere)

        harness.save(opened, opened.copy(name = "My name").withText("grammar", "de-1", "My text"), persistentListOf())

        val stored = harness.stored()
        assertEquals("My name", stored.name)
        assertEquals("Their subject", stored.subject)
        assertEquals("My text", stored.textOf("grammar", "de-1"))
    }

    @Test
    fun criterionAddedElsewhere_staysWithItsTextAndGrade() = runTest {
        val elsewhere = opened
            .copy(criteria = persistentListOf(leaf("vocabulary", 0.5), leaf("grammar", 0.3), leaf("fluency", 0.2)))
            .withText("fluency", "de-1", "Fluent")
        val harness = harness(elsewhere)
        val grade = CriterionGrade("ev-1", "s1", "fluency", "de-1")
        harness.gradeOneStudent(grade)

        val result = harness.save(opened, opened.copy(name = "Renamed"), persistentListOf())

        assertEquals(Some(EditedRubricSave(persistentListOf(), persistentListOf())), result)
        assertEquals(elsewhere.criteria, harness.stored().criteria)
        assertEquals("Fluent", harness.stored().textOf("fluency", "de-1"))
        assertEquals(listOf(grade), harness.grades)
    }

    /** The editor's tree wins as a whole, so the grades of the criterion from elsewhere go and are reported. */
    @Test
    fun editorsTree_winsAsAWhole_andReportsTheGradesItPrunes() = runTest {
        val elsewhere = opened
            .copy(criteria = persistentListOf(leaf("vocabulary", 0.5), leaf("grammar", 0.3), leaf("fluency", 0.2)))
            .withText("grammar", "de-2", "Added elsewhere")
        val harness = harness(elsewhere)
        val kept = CriterionGrade("ev-1", "s1", "grammar", "de-1")
        val pruned = CriterionGrade("ev-1", "s1", "fluency", "de-1")
        harness.gradeOneStudent(kept, pruned)
        val withoutVocabulary = opened.copy(
            criteria = persistentListOf(leaf("grammar", 1.0)),
            descriptors = persistentListOf(text("grammar", "de-1", "Few slips")),
        )

        val result = harness.save(opened, withoutVocabulary, persistentListOf())

        assertEquals(Some(EditedRubricSave(persistentListOf(pruned), persistentListOf())), result)
        assertEquals(withoutVocabulary.criteria, harness.stored().criteria)
        assertEquals("Added elsewhere", harness.stored().textOf("grammar", "de-2"))
        assertEquals(listOf(kept), harness.grades)
    }

    @Test
    fun restore_isOnlyForLeavesOfTheWrittenRubric() = runTest {
        val harness = harness(opened.copy(criteria = persistentListOf(leaf("grammar", 1.0)), descriptors = persistentListOf()))
        harness.gradeOneStudent()
        val ofRemovedElsewhere = CriterionGrade("ev-1", "s1", "vocabulary", "de-1")

        val result = harness.save(opened, opened.copy(name = "Renamed"), persistentListOf(ofRemovedElsewhere))

        assertEquals(Some(EditedRubricSave(persistentListOf(), persistentListOf())), result)
        assertTrue(harness.grades.isEmpty())
    }

    @Test
    fun copyOfADeletedScalesLevels_survivesTheSave() = runTest {
        val deleted = opened.copy(deletedScaleLevels = copyOf("de-1", "de-2"))
        val harness = harness(deleted, scales = listOf(distractorScale))

        harness.save(opened, opened.copy(name = "Renamed"), persistentListOf())

        assertEquals(deleted.copy(name = "Renamed"), harness.stored())
    }

    /** The deletion of a scale stores the copy before it deletes, so this save can still see the scale. */
    @Test
    fun copyWithTheGradesOfAnExistingScale_survivesTheSave() = runTest {
        val beingDeleted = opened.copy(deletedScaleLevels = copyOf("de-1", "de-2"))
        val harness = harness(beingDeleted)

        harness.save(opened, opened.copy(name = "Renamed"), persistentListOf())

        assertEquals(copyOf("de-1", "de-2"), harness.stored().deletedScaleLevels)
    }

    /** All scales were deleted and the shipped one created again: same id, new grade ids. */
    @Test
    fun copyOfAnEarlierScaleWithTheSameId_doesNotDropNewTexts() = runTest {
        val withoutTexts = opened.copy(descriptors = persistentListOf())
        val harness = harness(withoutTexts.copy(deletedScaleLevels = copyOf("old-1", "old-2")))
        val typed = withoutTexts.withText("grammar", "de-1", "Typed")

        harness.save(withoutTexts, typed, persistentListOf())

        assertEquals(typed, harness.stored())
    }

    @Test
    fun copyThatTheEditorDroppedOnOpening_doesNotUndoAScaleChangeFromElsewhere() = runTest {
        val openedWithCopy = opened.copy(deletedScaleLevels = copyOf("de-1", "de-2"))
        val elsewhere = opened.copy(gradeScaleId = "at", descriptors = persistentListOf(text("grammar", "at-1", "Few slips")))
        val harness = harness(elsewhere)

        harness.save(openedWithCopy, opened.copy(name = "Renamed"), persistentListOf())

        assertEquals(elsewhere.copy(name = "Renamed"), harness.stored())
    }

    /** The editor keeps the copy of a scale that is gone, so for it the copy is no change of the levels. */
    @Test
    fun scaleChangeFromElsewhere_survivesTheSaveOfARubricWhoseScaleIsDeleted() = runTest {
        val openedWithCopy = opened.copy(deletedScaleLevels = copyOf("de-1", "de-2"))
        val elsewhere = opened.copy(gradeScaleId = "at", descriptors = persistentListOf(text("grammar", "at-1", "Few slips")))
        val harness = harness(elsewhere, scales = listOf(distractorScale, austrian))

        harness.save(openedWithCopy, openedWithCopy.copy(name = "Renamed"), persistentListOf())

        assertEquals(elsewhere.copy(name = "Renamed"), harness.stored())
    }

    /** All scales were deleted and created again: the scale with this id is not the one the editor's copy belongs to. */
    @Test
    fun scaleChangeFromElsewhere_survivesTheSaveOfARubricOfAnEarlierScaleWithTheSameId() = runTest {
        val openedWithCopy = opened.copy(
            descriptors = persistentListOf(text("grammar", "old-1", "Few slips")),
            deletedScaleLevels = copyOf("old-1", "old-2"),
        )
        val elsewhere = opened.copy(gradeScaleId = "at", descriptors = persistentListOf(text("grammar", "at-1", "Few slips")))
        val harness = harness(elsewhere)

        harness.save(openedWithCopy, openedWithCopy.copy(name = "Renamed"), persistentListOf())

        assertEquals(elsewhere.copy(name = "Renamed"), harness.stored())
    }

    @Test
    fun storedCopyOfAnEarlierScale_isKeptForARubricWhoseTextsAreOnItsGrades() = runTest {
        val openedOld = opened.copy(descriptors = persistentListOf(text("grammar", "old-1", "Few slips")))
        val elsewhere = openedOld.copy(subject = "Their subject", deletedScaleLevels = copyOf("old-1", "old-2"))
        val harness = harness(elsewhere)

        harness.save(openedOld, openedOld.copy(name = "Renamed"), persistentListOf())

        assertEquals(elsewhere.copy(name = "Renamed"), harness.stored())
    }

    /**
     * The levels of the scale that is gone are unknown, so a merge could not tell that the editor moved their texts. With
     * nothing changed elsewhere there is no merge, whatever order the stored texts come in.
     */
    @Test
    fun nothingChangedElsewhere_writesTheEditorsCopy_alsoForAnUnknownOldScale() = runTest {
        val orphaned = opened.copy(
            gradeScaleId = "gone",
            descriptors = persistentListOf(
                text("vocabulary", "gone-1", "Rich"),
                text("grammar", "gone-1", "Few slips"),
                text("removed", "gone-1", "Of a removed criterion"),
            ),
        )
        // Storage drops the text that is not graded and returns the others sorted by criterion; the editor's base does not.
        val harness = harness(orphaned)
        val switched = opened.copy(descriptors = persistentListOf(text("grammar", "de-1", "Few slips / Rich")))

        harness.save(orphaned, switched, persistentListOf())

        assertEquals(switched, harness.stored())

        harness.save(switched, switched.copy(name = "Renamed"), persistentListOf())

        assertEquals(switched.copy(name = "Renamed"), harness.stored())
    }
}
