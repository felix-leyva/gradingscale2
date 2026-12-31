package de.felixlf.gradingscale2.features.weightedgradecalculator

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.text.TextLayoutResult

private const val ROUNDING_PX = 1f

/** A `Text` as it was laid out, for the layout tests of the cards. */
internal class CardText(val node: SemanticsNode, val layout: TextLayoutResult) {
    val text: String = layout.layoutInput.text.text

    /**
     * Neither of the two usual questions works here: isLineEllipsized stays false on the desktop, and hasVisualOverflow
     * is true for every short Text, whose result is laid out again at the full width it was offered.
     */
    val isCut: Boolean = layout.multiParagraph.didExceedMaxLines ||
        (0 until layout.lineCount).any { layout.getLineRight(it) - layout.getLineLeft(it) > node.size.width + ROUNDING_PX } ||
        layout.multiParagraph.height > node.size.height + ROUNDING_PX

    val isClipped: Boolean = node.boundsInRoot.width < node.size.width || node.boundsInRoot.height < node.size.height

    /** A colon or a "+" belongs to its word too, so only a space or a hyphen may end a line. */
    val splitsWord: Boolean = (0 until layout.lineCount - 1).any { line ->
        val end = layout.getLineEnd(line)
        end in 1 until text.length && !text[end - 1].isWhitespace() && text[end - 1] != '-' && !text[end].isWhitespace()
    }
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.cardTexts(): List<CardText> =
    onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
        .fetchSemanticsNodes()
        .map { node ->
            val layouts = mutableListOf<TextLayoutResult>()
            runOnUiThread { node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) }
            CardText(node, layouts.single())
        }
