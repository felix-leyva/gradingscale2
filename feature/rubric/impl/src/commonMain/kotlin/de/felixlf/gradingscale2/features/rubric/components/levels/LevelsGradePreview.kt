package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.rubric.LevelsDraft

/** Container for the host's desktop aside (#18 places it): builds the model, delegates to the stateless content. */
@Composable
internal fun LevelsGradePreview(
    gradeScale: GradeScale,
    draft: LevelsDraft,
    modifier: Modifier = Modifier,
) {
    val model = rememberLevelsStepModel(gradeScale, draft)
    LevelsGradePreviewContent(scaleName = model.scaleName, rows = model.gradePreview, modifier = modifier)
}
