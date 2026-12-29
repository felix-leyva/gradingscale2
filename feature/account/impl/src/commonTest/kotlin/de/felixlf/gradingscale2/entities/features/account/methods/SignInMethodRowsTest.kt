package de.felixlf.gradingscale2.entities.features.account.methods

import de.felixlf.gradingscale2.entities.features.account.common.googleMethod
import de.felixlf.gradingscale2.entities.features.account.common.passwordMethod
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.SignInMethod
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

class SignInMethodRowsTest {
    private val appleMethod = SignInMethod(AccountProvider.Apple, null)

    private fun addedGoogle(canAdd: Boolean = false, canRemove: Boolean = false) =
        SignInMethodRow(AccountProvider.Google, googleMethod.email, isAdded = true, canAdd = canAdd, canRemove = canRemove)

    private fun addedPassword(canRemove: Boolean) =
        SignInMethodRow(AccountProvider.Password, passwordMethod.email, isAdded = true, canAdd = false, canRemove = canRemove)

    private fun missing(provider: AccountProvider, canAdd: Boolean) =
        SignInMethodRow(provider, email = null, isAdded = false, canAdd = canAdd, canRemove = false)

    @Test
    fun `the only way cannot be removed and the other one can be added`() {
        assertEquals(
            listOf(addedGoogle(), missing(AccountProvider.Password, canAdd = true)),
            signInMethodRows(persistentListOf(googleMethod), canSignInWithGoogle = true, canAddGoogle = true),
        )
    }

    @Test
    fun `of two ways either can be removed, listed in a fixed order`() {
        assertEquals(
            listOf(addedGoogle(canRemove = true), addedPassword(canRemove = true)),
            signInMethodRows(persistentListOf(passwordMethod, googleMethod), canSignInWithGoogle = true, canAddGoogle = true),
        )
    }

    @Test
    fun `where Google does not work the password stays, or nobody could sign in here`() {
        assertEquals(
            listOf(addedGoogle(canRemove = true), addedPassword(canRemove = false)),
            signInMethodRows(persistentListOf(googleMethod, passwordMethod), canSignInWithGoogle = false, canAddGoogle = false),
        )
    }

    @Test
    fun `where Google does not work it is not listed unless it is added`() {
        assertEquals(
            listOf(addedPassword(canRemove = false)),
            signInMethodRows(persistentListOf(passwordMethod), canSignInWithGoogle = false, canAddGoogle = false),
        )
    }

    @Test
    fun `where Google cannot be added its row only says so`() {
        assertEquals(
            listOf(missing(AccountProvider.Google, canAdd = false), addedPassword(canRemove = false)),
            signInMethodRows(persistentListOf(passwordMethod), canSignInWithGoogle = true, canAddGoogle = false),
        )
    }

    @Test
    fun `Apple is listed only if added and does not count as a way that works here`() {
        assertEquals(
            listOf(
                missing(AccountProvider.Google, canAdd = true),
                SignInMethodRow(AccountProvider.Apple, email = null, isAdded = true, canAdd = false, canRemove = true),
                addedPassword(canRemove = false),
            ),
            signInMethodRows(persistentListOf(appleMethod, passwordMethod), canSignInWithGoogle = true, canAddGoogle = true),
        )
    }
}
