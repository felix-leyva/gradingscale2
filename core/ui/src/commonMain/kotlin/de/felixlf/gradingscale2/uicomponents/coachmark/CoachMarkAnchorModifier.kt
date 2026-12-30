package de.felixlf.gradingscale2.uicomponents.coachmark

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.UnplacedAwareModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.relocation.bringIntoView
import androidx.compose.ui.unit.toSize

/**
 * The element that the help mark of [target] explains (#351). Whoever moves, replaces, renames or removes it updates the
 * mark in the same change: see `core/ui/AGENTS.md`.
 *
 * @param isReady false while the element has nothing to explain yet, like a selector without its scales.
 */
fun Modifier.coachMarkAnchor(target: CoachMarkTarget, isReady: Boolean = true): Modifier =
    this then CoachMarkAnchorElement(target, isReady)

private data class CoachMarkAnchorElement(
    private val target: CoachMarkTarget,
    private val isReady: Boolean,
) : ModifierNodeElement<CoachMarkAnchorNode>() {
    override fun create() = CoachMarkAnchorNode(target, isReady)

    override fun update(node: CoachMarkAnchorNode) = node.update(target, isReady)

    override fun InspectorInfo.inspectableProperties() {
        name = "coachMarkAnchor"
        properties["target"] = target
        properties["isReady"] = isReady
    }
}

/** A node, because only a node hears that it lost its place: a hidden pane stays composed, with its last position. */
private class CoachMarkAnchorNode(
    target: CoachMarkTarget,
    isReady: Boolean,
) : Modifier.Node(),
    GlobalPositionAwareModifierNode,
    UnplacedAwareModifierNode,
    CompositionLocalConsumerModifierNode {
    private val anchor = CoachMarkAnchor(target, isReady) { bringIntoView() }
    private var anchors: CoachMarkAnchors? = null

    fun update(target: CoachMarkTarget, isReady: Boolean) {
        anchor.target = target
        anchor.isReady = isReady
    }

    override fun onAttach() {
        anchors = currentValueOf(LocalCoachMarks)?.anchors?.also { it.add(anchor) }
    }

    override fun onDetach() {
        anchors?.remove(anchor)
        anchors = null
        anchor.boundsInRoot = null
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        anchor.boundsInRoot = Rect(coordinates.positionInRoot(), coordinates.size.toSize())
    }

    override fun onUnplaced() {
        anchor.boundsInRoot = null
    }
}
