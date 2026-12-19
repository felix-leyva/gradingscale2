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
                weight = 0.3,
                subCriteria = persistentListOf(
                    Criterion(id = "range", name = "Range", weight = 0.6),
                    Criterion(id = "word-choice", name = "Word choice", weight = 0.4),
                ),
            ),
            Criterion(
                id = "grammar",
                name = "Grammar",
                weight = 0.4,
                subCriteria = persistentListOf(
                    Criterion(id = "accents", name = "Accents", weight = 0.25),
                    Criterion(id = "conjugation", name = "Conjugation", weight = 0.5),
                    Criterion(id = "structure", name = "Sentence structure", weight = 0.25),
                ),
            ),
            Criterion(id = "execution", name = "Execution", weight = 0.3),
        ),
    )

    /**
     * Mains 0.33/0.56/0.11 plus a trailing zero-weight main: the running sum ends at 0.9999999999999999 (inner ring)
     * and the last main's subs 0.4/0.6 end there too (outer ring), so the last slice never reaches exactly 1.0.
     */
    val roundingShortOfOne: GradeShareBreakdown = GradeShareCalculator.breakdown(
        persistentListOf(
            Criterion(id = "a", name = "A", weight = 0.33),
            Criterion(id = "b", name = "B", weight = 0.56),
            Criterion(
                id = "c",
                name = "C",
                weight = 0.11,
                subCriteria = persistentListOf(
                    Criterion(id = "c1", name = "C1", weight = 0.4),
                    Criterion(id = "c2", name = "C2", weight = 0.6),
                ),
            ),
            Criterion(id = "trailing-zero", name = "Trailing zero", weight = 0.0),
        ),
    )

    val allZero: GradeShareBreakdown = GradeShareCalculator.breakdown(
        persistentListOf(
            Criterion(id = "content", name = "Content", weight = 0.0),
            Criterion(
                id = "form",
                name = "Form",
                weight = 0.0,
                subCriteria = persistentListOf(
                    Criterion(id = "layout", name = "Layout", weight = 0.6),
                    Criterion(id = "spelling", name = "Spelling", weight = 0.4),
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
