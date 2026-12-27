package de.felixlf.gradingscale2.entities.sharing

import arrow.core.getOrElse
import arrow.core.left
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SharePreparationTest {
    private val meta = SharingFixtures.meta

    private fun prepare(meta: ShareMeta = this.meta, content: SharedContent = SharingFixtures.rubricContent) =
        SharedRequests.prepare(SharingFixtures.share(content, meta))

    private fun problem(meta: ShareMeta) = prepare(meta).leftOrNull()

    private fun invalid(problem: ShareProblem) = SharingError.Invalid(problem)

    @Test
    fun the_country_is_two_capital_letters() {
        listOf("", "D", "DEU", "de", "D1", " DE").forEach {
            assertEquals(invalid(ShareProblem.Country), problem(meta.copy(country = it)), it)
        }
    }

    @Test
    fun a_name_is_needed_and_at_most_120_characters_long() {
        assertEquals(invalid(ShareProblem.Name), problem(meta.copy(name = "  ")))
        assertEquals(invalid(ShareProblem.Name), problem(meta.copy(name = "a".repeat(121))))
        assertNull(problem(meta.copy(name = " " + "a".repeat(120) + " ")))
        assertNull(problem(meta.copy(name = "a")))
    }

    @Test
    fun the_other_texts_have_their_limits() {
        assertNull(problem(meta.copy(city = "a".repeat(80), subject = "a".repeat(80), sharedBy = "a".repeat(80))))
        assertEquals(invalid(ShareProblem.City), problem(meta.copy(city = "a".repeat(81))))
        assertEquals(invalid(ShareProblem.Subject), problem(meta.copy(subject = "a".repeat(81))))
        assertEquals(invalid(ShareProblem.SharedBy), problem(meta.copy(sharedBy = "a".repeat(81))))
        assertNull(problem(meta.copy(language = "a".repeat(35))))
        assertEquals(invalid(ShareProblem.Language), problem(meta.copy(language = "a".repeat(36))))
    }

    @Test
    fun texts_are_trimmed_and_blank_ones_left_out() {
        val prepared = prepare(meta.copy(name = " Oral ", city = " ", subject = "", sharedBy = null, language = " de "))
            .getOrElse { error("$it") }

        assertEquals(ShareMeta(country = "DE", name = "Oral", language = "de"), prepared.meta)
    }

    @Test
    fun drafts_and_scales_without_grades_are_refused() {
        val draft = SharingFixtures.rubricContent.copy(rubric = SharingFixtures.customRubric.copy(isDraft = true))
        val emptyScale = SharedContent.Scale(SharingFixtures.scale.copy(grades = persistentListOf()))

        assertEquals(invalid(ShareProblem.Rubric).left(), prepare(content = draft))
        assertEquals(invalid(ShareProblem.Scale).left(), prepare(content = emptyScale))
    }

    @Test
    fun a_payload_over_the_server_limit_is_too_large() {
        fun withText(length: Int) = SharingFixtures.rubricContent.copy(
            rubric = SharingFixtures.customRubric.copy(
                descriptors = persistentListOf(SharingFixtures.customRubric.descriptors.first().copy(text = "a".repeat(length))),
            ),
        )
        val overhead = SharedPayloadCodec.encode(withText(0)).length

        assertNull(prepare(content = withText(200_000 - overhead)).leftOrNull())
        assertEquals(SharingError.TooLarge.left(), prepare(content = withText(200_001 - overhead)))
    }
}
