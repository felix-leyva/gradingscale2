package de.felixlf.gradingscale2.features.rubric.components.share

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.GradeShareBreakdown
import de.felixlf.gradingscale2.entities.rubric.GradeShareCalculator
import kotlinx.collections.immutable.persistentListOf
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Shared share-pie fixtures built through the real calculator (no hand-made offsets). */
internal object GradeShareTestFixtures {
    /** Vocabulary 30 [Range 60, Word choice 40], Grammar 40 [Accents 25, Conjugation 50, Structure 25], Execution 30. */
    val oralExam: GradeShareBreakdown = GradeShareCalculator.breakdown(
        persistentListOf(
            Criterion(
                id = "vocab",
                name = "Vocabulary",
                weight = 30,
                subCriteria = persistentListOf(
                    Criterion(id = "range", name = "Range", weight = 60),
                    Criterion(id = "word-choice", name = "Word choice", weight = 40),
                ),
            ),
            Criterion(
                id = "grammar",
                name = "Grammar",
                weight = 40,
                subCriteria = persistentListOf(
                    Criterion(id = "accents", name = "Accents", weight = 25),
                    Criterion(id = "conjugation", name = "Conjugation", weight = 50),
                    Criterion(id = "structure", name = "Sentence structure", weight = 25),
                ),
            ),
            Criterion(id = "execution", name = "Execution", weight = 30),
        ),
    )

    /**
     * Mains 6/57/37 plus a trailing zero-weight main: the running sum ends at 0.9999999999999999 (inner ring) and
     * the last main's subs 40/60 end there too (outer ring), so the last slice never reaches exactly 1.0.
     */
    val roundingShortOfOne: GradeShareBreakdown = GradeShareCalculator.breakdown(
        persistentListOf(
            Criterion(id = "a", name = "A", weight = 6),
            Criterion(id = "b", name = "B", weight = 57),
            Criterion(
                id = "c",
                name = "C",
                weight = 37,
                subCriteria = persistentListOf(
                    Criterion(id = "c1", name = "C1", weight = 40),
                    Criterion(id = "c2", name = "C2", weight = 60),
                ),
            ),
            Criterion(id = "trailing-zero", name = "Trailing zero", weight = 0),
        ),
    )

    val allZero: GradeShareBreakdown = GradeShareCalculator.breakdown(
        persistentListOf(
            Criterion(id = "content", name = "Content", weight = 0),
            Criterion(
                id = "form",
                name = "Form",
                weight = 0,
                subCriteria = persistentListOf(
                    Criterion(id = "layout", name = "Layout", weight = 60),
                    Criterion(id = "spelling", name = "Spelling", weight = 40),
                ),
            ),
        ),
    )

    /** Centre-relative tap at [fraction] of the circle (0 = 12 o'clock, clockwise) and [radius] px. */
    fun tapAt(fraction: Double, radius: Float): Tap {
        val angle = fraction * 2 * PI
        return Tap(dx = (radius * sin(angle)).toFloat(), dy = (-radius * cos(angle)).toFloat())
    }

    data class Tap(val dx: Float, val dy: Float)
}
