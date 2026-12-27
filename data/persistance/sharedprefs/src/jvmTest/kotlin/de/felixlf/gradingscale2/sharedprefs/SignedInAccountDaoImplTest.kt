package de.felixlf.gradingscale2.sharedprefs

import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SignedInAccountDaoImplTest {

    @Test
    fun marker_round_trip() = runTest {
        val tempDir = Files.createTempDirectory("prefs-account")
        try {
            val directory = tempDir.toAbsolutePath().toString()
            tempDir.resolve("preferences.json").toFile().writeText("""{"lastSelectedGradeScaleId":"s","gradingAutoAdvance":false}""")
            val account = Account("uid-1", "teacher@school.org", AccountProvider.Google, isEmailConfirmed = true)
            val sut = SignedInAccountDaoImpl(createJvmPreferenceStore(directory))
            assertNull(sut.getSignedInAccount().first())

            assertTrue(sut.setSignedInAccount(account).isSome())

            val reopened = createJvmPreferenceStore(directory)
            assertEquals(account, SignedInAccountDaoImpl(reopened).getSignedInAccount().first())
            val preferences = PreferencesDaoImpl(reopened)
            assertEquals("s", preferences.getLastSelectedGradeScaleId().first())
            assertEquals(false, preferences.getGradingAutoAdvance().first())

            assertTrue(SignedInAccountDaoImpl(reopened).setSignedInAccount(null).isSome())
            assertNull(SignedInAccountDaoImpl(createJvmPreferenceStore(directory)).getSignedInAccount().first())
            assertEquals("s", PreferencesDaoImpl(createJvmPreferenceStore(directory)).getLastSelectedGradeScaleId().first())
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }
}
