package de.felixlf.gradingscale2.uicomponents.coachmark

import androidx.compose.ui.geometry.Rect

/**
 * The part of the layer that stays clear, seen from the layer's own corner; null if the target is not inside it.
 *
 * @param topRoom more than [room], because the label of an outlined field stands on its upper line.
 */
internal fun coachMarkCutOut(targetInRoot: Rect, layerInRoot: Rect, room: Float, topRoom: Float): Rect? = Rect(
    left = targetInRoot.left - room,
    top = targetInRoot.top - topRoom,
    right = targetInRoot.right + room,
    bottom = targetInRoot.bottom + room,
).intersect(layerInRoot).takeUnless { it.isEmpty }?.translate(-layerInRoot.topLeft)
