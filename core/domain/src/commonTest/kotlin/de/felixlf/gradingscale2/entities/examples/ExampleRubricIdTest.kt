package de.felixlf.gradingscale2.entities.examples

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExampleRubricIdTest {
    @Test
    fun `the preinstalled id is stored on devices and never changes`() {
        assertEquals("example-oral-presentation", ExampleRubricId.PREINSTALLED)
        assertTrue(ExampleRubricId.isExample(ExampleRubricId.PREINSTALLED))
    }

    @Test
    fun `an imported copy is an example too`() {
        val id = ExampleRubricId.of("3f0a")

        assertEquals("example-3f0a", id)
        assertTrue(ExampleRubricId.isExample(id))
    }

    @Test
    fun `other ids are no examples`() {
        listOf("builtin-0", "0f8fad5b-d9cb-469f-a165-70867728950e", "my-example-1", "example", "").forEach { id ->
            assertFalse(ExampleRubricId.isExample(id), id)
        }
    }
}
