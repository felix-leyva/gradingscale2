package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.None
import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.FakeCriterionGradeDao
import de.felixlf.gradingscale2.entities.repositories.FakeRubricDao
import de.felixlf.gradingscale2.entities.repositories.FakeRubricStateHolder
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.MockGradeScaleDao
import de.felixlf.gradingscale2.entities.repositories.RepositoryScopeFactory
import de.felixlf.gradingscale2.entities.repositories.RubricRepositoryImpl
import de.felixlf.gradingscale2.entities.rubric.RubricPart
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** An open editor looks at what somebody else stored (#122). */
class CombineWithStoredRubricUseCaseTest {
    private val german = GradeScale(
        id = "de",
        gradeScaleName = "de",
        totalPoints = 10.0,
        grades = persistentListOf(
            Grade(namedGrade = "1", percentage = 0.5, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-1"),
            Grade(namedGrade = "2", percentage = 0.0, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-2"),
        ),
    )

    private inner class Harness(scope: TestScope) {
        private val state = FakeRubricStateHolder()
        private val rubrics = RubricRepositoryImpl(FakeRubricDao(state), RepositoryScopeFactory { scope.backgroundScope })
        private val scales = GradeScaleRepositoryImpl(MockGradeScaleDao(persistentListOf(german)), scope.backgroundScope)
        private val upsert = UpsertRubricUseCaseImpl(rubrics) { "generated" }
        private val grades = CriterionGradeRepositoryImpl(FakeCriterionGradeDao(state))
        val combine = CombineWithStoredRubricUseCaseImpl(rubrics, scales)
        val save = SaveEditedRubricUseCaseImpl(rubrics, grades, upsert, scales)

        suspend fun store(rubric: Rubric) = assertTrue(upsert(rubric).isSome())

        suspend fun stored(): Rubric? = rubrics.getRubricById("r-1").first()

        suspend fun look(base: Rubric, edited: Rubric, beforeTyping: Rubric = base): CombinedRubric =
            combine(base, edited, beforeTyping).getOrElse { error("Nothing is stored") }
    }

    private fun text(criterionId: String, levelKey: String, text: String) = Descriptor("r-1", criterionId, levelKey, text)

    private val opened = Rubric(
        id = "r-1",
        name = "Oral exam",
        gradeScaleId = "de",
        criteria = persistentListOf(Criterion("vocabulary", "vocabulary", 0.6), Criterion("grammar", "grammar", 0.4)),
        descriptors = persistentListOf(text("grammar", "de-1", "Few slips"), text("vocabulary", "de-1", "Rich")),
    )

    private fun copyOf(vararg gradeIds: String) =
        persistentListOf(*gradeIds.map { CustomLevel(id = it, name = it, startPercent = 0.0) }.toTypedArray())

    @Test
    fun nothingNew_keepsTheEditorsCopy_andReportsNothing() = runTest {
        val harness = Harness(this).apply { store(opened) }
        val edited = opened.copy(name = "Typed")

        val combined = harness.look(opened, edited)

        assertEquals(edited, combined.merged)
        assertTrue(combined.report.isEmpty)
    }

    @Test
    fun aChangeFromElsewhere_isTaken_andWritesNothing() = runTest {
        val elsewhere = opened.copy(name = "Theirs", subject = "French")
        val harness = Harness(this).apply { store(elsewhere) }

        val combined = harness.look(opened, opened.copy(name = "Typed"))

        assertEquals("Typed" to "French", combined.merged.let { it.name to it.subject })
        assertEquals(elsewhere.subject, combined.stored.subject)
        assertEquals<Set<RubricPart>>(setOf(RubricPart.Subject), combined.report.taken)
        assertEquals("Theirs", harness.stored()?.name)
    }

    /** #372: the typed name was saved, so [opened] with it is the base. Storage has another one now. */
    @Test
    fun aPartThatIsBeingTyped_staysAlthoughItWasSaved_andIsReportedAsOverruled() = runTest {
        val saved = opened.copy(name = "Typed")
        val harness = Harness(this).apply { store(opened.copy(name = "Theirs", subject = "French")) }

        val combined = harness.look(base = saved, edited = saved, beforeTyping = opened)

        assertEquals("Typed" to "French", combined.merged.let { it.name to it.subject })
        assertEquals<Set<RubricPart>>(setOf(RubricPart.Subject), combined.report.taken)
        assertEquals<Set<RubricPart>>(setOf(RubricPart.Name), combined.report.overruled)
        assertEquals("Theirs", harness.look(base = saved, edited = saved).merged.name, "nobody types any more")
    }

    /** What storage has now is what the editor had before the typing: for the editor that is news, too. */
    @Test
    fun theOldNameStoredAgain_doesNotReplaceTheTypedOne_andIsReported() = runTest {
        val saved = opened.copy(name = "Typed")
        val harness = Harness(this).apply { store(opened) }

        val combined = harness.look(base = saved, edited = saved, beforeTyping = opened)

        assertEquals("Typed", combined.merged.name)
        assertEquals<Set<RubricPart>>(setOf(RubricPart.Name), combined.report.overruled)
    }

    /** The look and the save are one rule: an editor that took the change in saves the same as one that did not see it. */
    @Test
    fun savingAfterTheLook_storesTheSame_asSavingWithoutIt() = runTest {
        val elsewhere = opened.copy(criteria = persistentListOf(Criterion("grammar", "grammar", 1.0)), subject = "French")
        val edited = opened.copy(name = "Typed")
        val blind = Harness(this).apply { store(elsewhere) }
        blind.save(opened, edited, persistentListOf())
        val seeing = Harness(this).apply { store(elsewhere) }
        val combined = seeing.look(opened, edited)

        seeing.save(combined.stored, combined.merged, persistentListOf())

        assertEquals(blind.stored(), seeing.stored())
        assertEquals("Typed", seeing.stored()?.name)
    }

    /** The scale was deleted and created again. Its old copy says nothing about the levels of today. */
    @Test
    fun anOldCopyOfLevels_isNoNews_andDropsNoText() = runTest {
        val elsewhere = opened.copy(subject = "French", deletedScaleLevels = copyOf("old-1", "old-2"))
        val harness = Harness(this).apply { store(elsewhere) }

        val combined = harness.look(opened, opened)

        assertEquals<Set<RubricPart>>(setOf(RubricPart.Subject), combined.report.taken)
        assertEquals(opened.descriptors.toSet(), combined.merged.descriptors.toSet())
        assertTrue(combined.merged.deletedScaleLevels.isEmpty())
    }

    @Test
    fun aRubricThatIsNotStored_givesNothing() = runTest {
        val harness = Harness(this).apply { store(opened.copy(id = "r-2")) }

        assertEquals(None, harness.combine(opened, opened, opened))
    }
}
