package de.felixlf.gradingscale2.entities.features.sharing

import arrow.core.left
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.sharing.SharedContent
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ShareContentRuleTest {
    private val scale = ShareFixtures.scale
    private val rubric = ShareFixtures.rubric
    private val details = ShareFixtures.details

    private fun rubricOf(item: ShareItem, details: ShareDetails = this.details) =
        (ShareContentRule.of(item, details).getOrNull() as SharedContent.RubricWithScale)

    @Test
    fun rubric_goesOutUnderTheSharedNameAndSubject() {
        val shared = rubricOf(ShareFixtures.item, details.copy(name = " Oral exam ", subject = " Spanish ")).rubric

        assertEquals("Oral exam", shared.name)
        assertEquals("Spanish", shared.subject)
        assertNull(rubricOf(ShareFixtures.item, details.copy(subject = "  ")).rubric.subject)
    }

    @Test
    fun rubric_leavesTextsTheTeacherCannotSeeAtHome() {
        assertEquals(listOf(ShareFixtures.shownText), rubricOf(ShareFixtures.item).rubric.descriptors.toList())
    }

    @Test
    fun rubric_withoutDescriptors_whenTurnedOff() {
        val shared = rubricOf(ShareFixtures.item, details.copy(includeDescriptors = false))

        assertEquals(emptyList(), shared.rubric.descriptors.toList())
        assertEquals(rubric.criteria, shared.rubric.criteria)
        assertEquals(scale, shared.scale)
    }

    @Test
    fun rubric_withCustomLevels_keepsTheTextsOnThoseLevelsOnly() {
        val levels = persistentListOf(CustomLevel("good", "Good", 0.5), CustomLevel("poor", "Poor", 0.0))
        val onGrade = Descriptor("rubric", "grammar", "g1", "text on a grade")
        val onLevel = Descriptor("rubric", "grammar", "good", "text on a level")
        val custom = rubric.copy(levelMode = LevelMode.Custom(levels), descriptors = persistentListOf(onGrade, onLevel))

        assertEquals(listOf(onLevel), rubricOf(ShareItem.Rubric(custom, scale)).rubric.descriptors.toList())
    }

    @Test
    fun rubric_doesNotTakeTheLevelsKeptForADeletedScaleAlong() {
        val leftover = rubric.copy(deletedScaleLevels = persistentListOf(CustomLevel("g1", "1", 0.9)))

        assertEquals(emptyList(), rubricOf(ShareItem.Rubric(leftover, scale)).rubric.deletedScaleLevels.toList())
    }

    @Test
    fun scale_goesOutUnderTheSharedName_alsoInItsGrades() {
        val shared = ShareContentRule.of(ShareItem.Scale(scale), ShareDetails(name = " German 1-6 ")).getOrNull()

        assertEquals("German 1-6", shared?.scale?.gradeScaleName)
        assertEquals(listOf("German 1-6", "German 1-6"), shared?.scale?.grades?.map { it.nameOfScale })
        assertEquals(listOf("g1", "g6"), shared?.scale?.grades?.map { it.uuid })
    }

    @Test
    fun copy_keepsItsContent_whenTheOriginalChanges() {
        val shared = rubricOf(ShareFixtures.item).rubric

        val remaining = rubric.criteria.removingAt(1).toPersistentList()
        val onlyLanguage = persistentListOf(remaining.first().copy(weight = 1.0))
        val changed = ShareItem.Rubric(rubric.copy(criteria = onlyLanguage), scale)

        assertEquals(listOf("language", "grammar"), shared.criteria.map { it.id })
        assertEquals(listOf("language"), rubricOf(changed).rubric.criteria.map { it.id })
    }

    @Test
    fun draft_cannotBeShared() {
        assertEquals(ShareBlocker.Draft.left(), ShareContentRule.of(ShareItem.Rubric(rubric.copy(isDraft = true), scale), details))
    }

    @Test
    fun rubricWithoutItsScale_cannotBeShared() {
        val withoutScale = ShareItem.Rubric(rubric, null)
        val otherScale = ShareItem.Rubric(rubric, scale.copy(id = "other"))
        val recreated = scale.copy(grades = scale.grades.map { it.copy(uuid = "new-" + it.uuid) }.toPersistentList())

        listOf(withoutScale, otherScale, ShareItem.Rubric(rubric, recreated)).forEach {
            assertEquals(ShareBlocker.NoScale.left(), ShareContentRule.of(it, details))
        }
    }

    @Test
    fun damagedRubric_cannotBeShared() {
        val disorderedLevels = persistentListOf(CustomLevel("poor", "Poor", 0.0), CustomLevel("good", "Good", 0.5))
        val damaged = rubric.copy(levelMode = LevelMode.Custom(disorderedLevels))

        assertEquals(ShareBlocker.Damaged.left(), ShareContentRule.of(ShareItem.Rubric(damaged, scale), details))
    }

    @Test
    fun scaleWithoutGrades_cannotBeShared() {
        val empty = ShareItem.Scale(scale.copy(grades = persistentListOf()))

        assertEquals(ShareBlocker.NoGrades.left(), ShareContentRule.of(empty, details))
    }
}
