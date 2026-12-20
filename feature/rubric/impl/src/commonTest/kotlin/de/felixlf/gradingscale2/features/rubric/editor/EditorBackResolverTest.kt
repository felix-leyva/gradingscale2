package de.felixlf.gradingscale2.features.rubric.editor

import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import kotlin.test.Test
import kotlin.test.assertEquals

class EditorBackResolverTest {
    @Test
    fun backResolver_priority() {
        CriteriaTreeLayout.entries.forEach { layout ->
            assertEquals(
                EditorBackAction.CloseOverlay,
                EditorBackResolver.resolve(hasOverlay = true, isDescriptorMode = true, layout = layout),
            )
            assertEquals(
                EditorBackAction.CloseOverlay,
                EditorBackResolver.resolve(hasOverlay = true, isDescriptorMode = false, layout = layout),
            )
            assertEquals(
                EditorBackAction.SendBack,
                EditorBackResolver.resolve(hasOverlay = false, isDescriptorMode = false, layout = layout),
            )
        }
        assertEquals(
            EditorBackAction.LeaveDescriptorMode,
            EditorBackResolver.resolve(hasOverlay = false, isDescriptorMode = true, layout = CriteriaTreeLayout.Phone),
        )
        // A stale flag after resizing to desktop never swallows Back: descriptor mode does not exist there.
        assertEquals(
            EditorBackAction.SendBack,
            EditorBackResolver.resolve(hasOverlay = false, isDescriptorMode = true, layout = CriteriaTreeLayout.Desktop),
        )
    }
}
