package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.lifecycle.SavedStateHandle
import androidx.savedstate.read
import androidx.savedstate.savedState
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardSnapshot
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardTestFixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** In jvmTest because Android host tests have no working Bundle. */
class WizardSavedStateTest {
    private val essay = WizardTestFixtures.writtenSession(step = WizardStep.Levels).let { WizardSnapshot(it.draft, it.step) }

    @Test
    fun `The text is created only when the state is saved`() {
        var reads = 0
        val handle = SavedStateHandle()

        WizardSavedState.register(handle) {
            reads++
            essay
        }
        assertEquals(0, reads)

        assertEquals(essay, WizardSavedState.restore(handle.saveAndRecreate()))
        assertEquals(1, reads)
    }

    @Test
    fun `A wizard that became empty replaces the state saved before`() {
        var snapshot: WizardSnapshot? = essay
        val handle = SavedStateHandle()
        WizardSavedState.register(handle) { snapshot }
        val recreated = handle.saveAndRecreate()
        assertEquals(essay, WizardSavedState.restore(recreated))
        WizardSavedState.register(recreated) { snapshot }

        snapshot = null

        assertNull(WizardSavedState.restore(recreated.saveAndRecreate()))
    }

    @Test
    fun `Nothing saved and unreadable state both start empty`() {
        val unreadable = savedState { putString("snapshot", "{\"draft\":1}") }

        assertNull(WizardSavedState.restore(SavedStateHandle()))
        assertNull(WizardSavedState.restore(SavedStateHandle(mapOf("createRubricWizard" to unreadable))))
        assertNull(WizardSavedState.restore(SavedStateHandle(mapOf("createRubricWizard" to savedState()))))
    }

    private fun SavedStateHandle.saveAndRecreate(): SavedStateHandle =
        SavedStateHandle(savedStateProvider().saveState().read { toMap() })
}
