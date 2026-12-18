package de.felixlf.gradingscale2.features.rubric.components.share

import androidx.compose.ui.graphics.Color
import de.felixlf.gradingscale2.entities.rubric.CriterionShare
import de.felixlf.gradingscale2.theme.RubricColors

/** Parent hue for mains and a per-sibling tint of it for subs, reusing the criteria tree's colour roles. */
internal fun RubricColors.shareColor(share: CriterionShare): Color = when (share) {
    is CriterionShare.Main -> criterionColor(share.mainIndex)
    is CriterionShare.Sub -> subCriterionColor(
        parentSiblingIndex = share.mainIndex,
        subIndex = share.subIndex,
        subCount = share.subCount,
    )
}
