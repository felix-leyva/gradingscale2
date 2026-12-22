package de.felixlf.gradingscale2.entities.features.rubric.editor

/** Why a rubric without any evaluation cannot get one: grading it could store nothing. */
internal enum class EvaluationBlocker {
    NoGradeScale,
    NoValidLevels,
}
