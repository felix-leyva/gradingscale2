package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.SharesChoice
import de.felixlf.gradingscale2.entities.sharing.AccountShares
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedByAccount
import de.felixlf.gradingscale2.entities.sharing.SharingError
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class StopSharingStepTest {
    private class Scripted(
        var items: List<Int> = emptyList(),
        var leftovers: List<Int> = emptyList(),
        var listError: SharingError? = null,
        var failures: Map<Int, SharingError> = emptyMap(),
        var retireError: SharingError? = null,
        override val isConfigured: Boolean = true,
    ) : AccountShares {
        val calls = mutableListOf<String>()

        override suspend fun list(uid: String): Either<SharingError, SharedByAccount> {
            calls += "list $uid"
            return listError?.left()
                ?: SharedByAccount(items.map(::shareId).toImmutableSet(), leftovers.map(::shareId).toImmutableSet()).right()
        }

        override suspend fun stop(uid: String, id: ShareId): Either<SharingError, Unit> {
            val number = id.value.last().digitToInt()
            calls += "stop $number"
            return failures[number]?.left() ?: Unit.right()
        }

        override suspend fun retireSharer(uid: String): Either<SharingError, Unit> {
            calls += "retire $uid"
            return retireError?.left() ?: Unit.right()
        }
    }

    private suspend fun Scripted.run(choice: SharesChoice) = StopSharingStep(this).run("uid", choice)

    private fun toConfirm(vararg numbers: Int) = DeleteAccountProblem.SharesToConfirm(numbers.map(::shareId).toImmutableSet()).left()

    @Test
    fun `a build without sharing sends no request`() = runTest {
        listOf(stopping(1), SharesChoice.Keep).forEach { choice ->
            val shares = Scripted(items = listOf(1), isConfigured = false)

            assertEquals(Unit.right(), shares.run(choice))

            assertEquals(emptyList(), shares.calls)
        }
    }

    @Test
    fun `keeping them only retires the sharer`() = runTest {
        val shares = Scripted(items = listOf(1), leftovers = listOf(7))

        assertEquals(Unit.right(), shares.run(SharesChoice.Keep))

        assertEquals(listOf("retire uid"), shares.calls)
    }

    @Test
    fun `a sharer that cannot be retired leaves the deletion unfinished, whatever was chosen`() = runTest {
        listOf(
            SharingError.Unreachable to AccountError.Offline,
            SharingError.SignInNeeded to AccountError.SessionExpired,
            SharingError.Rejected to AccountError.Unexpected("sharer-not-retired"),
        ).forEach { (error, cause) ->
            listOf(stopping(), SharesChoice.Keep).forEach { choice ->
                assertEquals(DeleteAccountProblem.Unfinished(cause).left(), Scripted(retireError = error).run(choice), "$error")
            }
        }
    }

    @Test
    fun `what was shown is removed, also if some of it is gone already`() = runTest {
        listOf(listOf(1, 2), listOf(2), emptyList()).forEach { now ->
            val shares = Scripted(items = now)

            assertEquals(Unit.right(), shares.run(stopping(1, 2)), "$now")

            assertEquals(listOf("list uid") + now.map { "stop $it" } + "retire uid", shares.calls)
        }
    }

    @Test
    fun `with an item that was not shown nothing is removed, also no leftover`() = runTest {
        listOf(
            stopping(1, 2) to listOf(1, 2, 3),
            stopping(1, 2) to listOf(1, 3),
            stopping() to listOf(1),
        ).forEach { (choice, now) ->
            val shares = Scripted(items = now, leftovers = listOf(7))

            assertEquals(toConfirm(*now.toIntArray()), shares.run(choice))

            assertEquals(listOf("list uid"), shares.calls)
        }
    }

    @Test
    fun `a held item does not keep the others online`() = runTest {
        val shares = Scripted(items = listOf(1, 2, 3), leftovers = listOf(7), failures = mapOf(2 to SharingError.Rejected))

        assertEquals(DeleteAccountProblem.SharesNotStopped.left(), shares.run(stopping(1, 2, 3)))

        assertEquals(listOf("list uid", "stop 1", "stop 2", "stop 3"), shares.calls)
    }

    @Test
    fun `offline or signed out ends at once`() = runTest {
        listOf(
            SharingError.Unreachable to AccountError.Offline,
            SharingError.SignInNeeded to AccountError.SessionExpired,
        ).forEach { (error, cause) ->
            val shares = Scripted(items = listOf(1, 2, 3), failures = mapOf(2 to error))

            assertEquals(DeleteAccountProblem.Unfinished(cause).left(), shares.run(stopping(1, 2, 3)))

            assertEquals(listOf("list uid", "stop 1", "stop 2"), shares.calls)
        }
    }

    /** "Some shared items could not be removed" would claim that there are some. */
    @Test
    fun `a list that cannot be read removes nothing and claims nothing about items`() = runTest {
        listOf(
            SharingError.Unreachable to AccountError.Offline,
            SharingError.SignInNeeded to AccountError.SessionExpired,
            SharingError.Rejected to AccountError.Unexpected("shares-not-listed"),
            SharingError.Unreadable to AccountError.Unexpected("shares-not-listed"),
        ).forEach { (error, cause) ->
            val shares = Scripted(items = listOf(1), listError = error)

            assertEquals(DeleteAccountProblem.Unfinished(cause).left(), shares.run(stopping(1)))

            assertEquals(listOf("list uid"), shares.calls)
        }
    }

    @Test
    fun `leftovers go after the items and never hold up the deletion`() = runTest {
        listOf(SharingError.Rejected, SharingError.Unreachable, SharingError.SignInNeeded).forEach { error ->
            val shares = Scripted(items = listOf(1), leftovers = listOf(7, 8), failures = mapOf(7 to error))

            assertEquals(Unit.right(), shares.run(stopping(1)), "$error")

            assertEquals(listOf("list uid", "stop 1", "stop 7", "stop 8", "retire uid"), shares.calls)
        }
    }
}
