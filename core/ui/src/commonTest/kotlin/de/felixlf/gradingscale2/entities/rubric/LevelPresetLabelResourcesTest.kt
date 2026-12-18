package de.felixlf.gradingscale2.entities.rubric

import kotlin.test.Test
import kotlin.test.assertEquals

class LevelPresetLabelResourcesTest {

    @Test
    fun everyPresetLabelResolvesToDistinctStringResource() {
        val resources = LevelPresetLabel.entries.map { it.labelRes }
        assertEquals(LevelPresetLabel.entries.size, resources.toSet().size)
    }

    @Test
    fun everyPresetHasLabelsMatchingItsCount() {
        for (preset in LevelPreset.entries) {
            assertEquals(preset.count, preset.labels.size)
            assertEquals(preset.count, preset.labels.map { it.labelRes }.toSet().size)
        }
    }
}
