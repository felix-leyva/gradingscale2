package de.felixlf.gradingscale2.entities.sharing

import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Every text which becomes public, each with the word only there. */
class BlockedWordPublishTest {
    private val meta = SharingFixtures.meta
    private val content = SharingFixtures.rubricContent
    private val rubric = SharingFixtures.customRubric

    private fun error(content: SharedContent = this.content, meta: ShareMeta = this.meta) =
        SharedRequests.prepare(SharingFixtures.share(content, meta)).leftOrNull()

    private fun blocked(place: SharedTextPlace) = SharingError.BlockedWord("shit", place)

    @Test
    fun theFixture_passes() {
        assertNull(error())
    }

    @Test
    fun theTextsOfTheForm() {
        listOf(
            meta.copy(name = "shit"),
            meta.copy(city = "shit"),
            meta.copy(subject = "shit"),
            meta.copy(sharedBy = "shit"),
            meta.copy(language = "shit"),
        ).forEach { assertEquals(blocked(SharedTextPlace.Form), error(meta = it), it.toString()) }
    }

    @Test
    fun theTextsOfTheScale() {
        val scale = SharingFixtures.scale
        val named = scale.copy(gradeScaleName = "shit")
        val graded = scale.copy(grades = scale.grades.map { it.copy(namedGrade = "shit") }.toPersistentList())

        assertEquals(blocked(SharedTextPlace.Scale), error(content.copy(scale = named)))
        assertEquals(blocked(SharedTextPlace.Scale), error(content.copy(scale = graded)))
        assertEquals(blocked(SharedTextPlace.Scale), error(SharedContent.Scale(graded)))
    }

    @Test
    fun theTextsOfTheRubric_withSubCriteriaLevelsAndDescriptors() {
        val levels = (rubric.levelMode as LevelMode.Custom).levels
        val main = rubric.criteria.first { it.subCriteria.isNotEmpty() }
        val renamedSub = main.copy(subCriteria = main.subCriteria.map { it.copy(name = "shit") }.toPersistentList())

        listOf(
            rubric.copy(name = "shit"),
            rubric.copy(subject = "shit"),
            rubric.copy(criteria = rubric.criteria.map { it.copy(name = "shit") }.toPersistentList()),
            rubric.copy(criteria = rubric.criteria.map { if (it == main) renamedSub else it }.toPersistentList()),
            rubric.copy(levelMode = LevelMode.Custom(levels.map { it.copy(name = "shit") }.toPersistentList())),
            rubric.copy(descriptors = rubric.descriptors.map { it.copy(text = "shit") }.toPersistentList()),
        ).forEach { assertEquals(blocked(SharedTextPlace.Rubric), error(content.copy(rubric = it)), it.toString()) }
    }

    @Test
    fun aDescriptorWhichIsLeftOut_doesNotCount() {
        val first: Descriptor = rubric.descriptors.first()
        val withWord = rubric.copy(descriptors = persistentListOf(first.copy(text = "shit")))

        assertEquals(blocked(SharedTextPlace.Rubric), error(content.copy(rubric = withWord)))
        assertNull(error(content.copy(rubric = withWord.copy(descriptors = persistentListOf()))))
    }
}
