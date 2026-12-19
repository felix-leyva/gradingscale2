package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.rubric.LevelsDraft

/** Pure derived memoisation of [LevelsStepModelBuilder.build]; [names] is passed by LevelsStep, which also reduces. */
@Composable
internal fun rememberLevelsStepModel(
    gradeScale: GradeScale,
    draft: LevelsDraft,
    names: LevelDefaultNames = rememberLevelDefaultNames(),
): LevelsStepModel = remember(gradeScale, draft, names) { LevelsStepModelBuilder.build(gradeScale, draft, names) }
