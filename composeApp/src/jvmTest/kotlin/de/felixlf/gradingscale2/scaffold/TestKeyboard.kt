package de.felixlf.gradingscale2.scaffold

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.platform.PlatformWindowInsetsProviderNode

/** An open keyboard for everything inside: `imePadding` asks the nodes around it, not LocalPlatformWindowInsets. */
@OptIn(InternalComposeUiApi::class)
internal data class TestKeyboard(private val height: Int) : ModifierNodeElement<TestKeyboard.Node>() {
    override fun create() = Node(height)

    override fun update(node: Node) = Unit

    class Node(private val height: Int) : PlatformWindowInsetsProviderNode() {
        override fun calculatePlatformInsets(ancestorWindowInsets: PlatformWindowInsets) = object : PlatformWindowInsets {
            override val ime = PlatformInsets(bottom = height)
        }
    }
}

internal fun Modifier.testKeyboard(height: Int): Modifier = if (height == 0) this else then(TestKeyboard(height))
