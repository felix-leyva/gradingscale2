package de.felixlf.gradingscale2.entities.usecases.sharing

import arrow.core.None
import arrow.core.some
import de.felixlf.gradingscale2.entities.sharing.SharingRules
import de.felixlf.gradingscale2.entities.usecases.FakePreferencesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SharingRulesUseCasesTest {
    private val preferences = FakePreferencesRepository()
    private val getAccepted = GetAcceptedSharingRulesUseCaseImpl(preferences)
    private val accept = AcceptSharingRulesUseCaseImpl(preferences)

    @Test
    fun acceptingStoresTheVersionOfThisBuild() = runTest {
        preferences.sharingRules.value = SharingRules.VERSION - 1
        assertEquals(SharingRules.VERSION - 1, getAccepted().first())

        assertEquals(Unit.some(), accept())

        assertEquals(SharingRules.VERSION, getAccepted().first())
    }

    @Test
    fun aFailedWriteAcceptsNothing() = runTest {
        preferences.shouldFail = true

        assertEquals(None, accept())

        assertEquals(null, getAccepted().first())
    }
}
