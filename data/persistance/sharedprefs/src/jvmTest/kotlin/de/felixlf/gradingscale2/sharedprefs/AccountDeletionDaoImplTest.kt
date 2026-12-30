package de.felixlf.gradingscale2.sharedprefs

import arrow.core.None
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.models.account.SharesChoice
import de.felixlf.gradingscale2.entities.sharing.ShareId
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountDeletionDaoImplTest {
    private val account = Account("uid-1", "teacher@school.org", AccountProvider.Password, isEmailConfirmed = false)

    private fun daoTest(block: suspend (directory: File) -> Unit) = runTest {
        val directory = Files.createTempDirectory("prefs-deletion").toFile()
        try {
            block(directory)
        } finally {
            directory.deleteRecursively()
        }
    }

    private fun reopened(directory: File) = createJvmPreferenceStore(directory.absolutePath)

    @Test
    fun every_stage_survives_a_restart_and_leaves_the_rest_alone() = daoTest { directory ->
        assertTrue(SignedInAccountDaoImpl(reopened(directory)).setSignedInAccount(account).isSome())
        assertTrue(PreferencesDaoImpl(reopened(directory)).setLastSelectedGradeScaleId("s").isSome())

        AccountDeletionStage.entries.forEachIndexed { index, stage ->
            val pending = PendingAccountDeletion("uid-1", removesLocalData = index % 2 == 0, stage = stage)
            assertTrue(AccountDeletionDaoImpl(reopened(directory)).setPendingDeletion(pending).isSome())

            val sut = AccountDeletionDaoImpl(reopened(directory))
            assertEquals(pending, sut.getPendingDeletion().first())
        }
        assertTrue(AccountDeletionDaoImpl(reopened(directory)).setPendingDeletion(null).isSome())

        val sut = AccountDeletionDaoImpl(reopened(directory))
        assertNull(sut.getPendingDeletion().first())
        assertEquals(account, SignedInAccountDaoImpl(reopened(directory)).getSignedInAccount().first())
        assertEquals("s", PreferencesDaoImpl(reopened(directory)).getLastSelectedGradeScaleId().first())
    }

    @Test
    fun every_choice_about_shared_items_survives_a_restart() = daoTest { directory ->
        val ids = listOf("shareshareshareshare-1", "shareshareshareshare-2").mapNotNull(ShareId::parseOrNull)
        val choices = listOf(SharesChoice.Keep, SharesChoice.Stop(persistentSetOf()), SharesChoice.Stop(ids.toImmutableSet()))

        choices.forEach { choice ->
            val pending = PendingAccountDeletion("uid-1", removesLocalData = true, AccountDeletionStage.Online, choice)
            assertTrue(AccountDeletionDaoImpl(reopened(directory)).setPendingDeletion(pending).isSome())

            assertEquals(pending, AccountDeletionDaoImpl(reopened(directory)).getPendingDeletion().first(), "$choice")
        }
    }

    @Test
    fun a_question_of_the_app_survives_a_restart() = daoTest { directory ->
        val question = PendingAccountDeletion("u", removesLocalData = false, AccountDeletionStage.Local, isDeletedElsewhere = true)
        assertTrue(AccountDeletionDaoImpl(reopened(directory)).setPendingDeletion(question).isSome())

        assertEquals(question, AccountDeletionDaoImpl(reopened(directory)).getPendingDeletion().first())
    }

    /** Before #121 each record was of a deletion that the teacher had begun and answered here. */
    @Test
    fun a_record_of_an_older_version_is_no_question_of_the_app() = daoTest { directory ->
        directory.resolve("preferences.json").writeText(
            """{"lastSelectedGradeScaleId":"s","pendingAccountDeletion":{"uid":"u","removesLocalData":false,"stage":"Local"}}""",
        )

        val expected = PendingAccountDeletion("u", removesLocalData = false, stage = AccountDeletionStage.Local)
        assertEquals(expected, AccountDeletionDaoImpl(reopened(directory)).getPendingDeletion().first())
        assertEquals(false, expected.isDeletedElsewhere)
    }

    /** A record from before #138: nothing was shown then, so it must neither remove items unasked nor keep them silently. */
    @Test
    fun a_record_without_the_fields_stops_sharing_with_nothing_shown() = daoTest { directory ->
        directory.resolve("preferences.json").writeText(
            """{"lastSelectedGradeScaleId":"s","pendingAccountDeletion":{"uid":"u","removesLocalData":false,"stage":"Account"}}""",
        )

        val pending = AccountDeletionDaoImpl(reopened(directory)).getPendingDeletion().first()

        assertEquals(SharesChoice.Stop(persistentSetOf()), pending?.shares)
    }

    @Test
    fun an_id_that_is_none_is_left_out() = daoTest { directory ->
        directory.resolve("preferences.json").writeText(
            """{"lastSelectedGradeScaleId":"s","pendingAccountDeletion":{"uid":"u","removesLocalData":false,"stage":"Online",""" +
                """"sharesToStop":["short","shareshareshareshare-2","no/path/no/path/no/pat"]}}""",
        )

        val pending = AccountDeletionDaoImpl(reopened(directory)).getPendingDeletion().first()

        val valid = listOfNotNull(ShareId.parseOrNull("shareshareshareshare-2")).toImmutableSet()
        assertEquals(SharesChoice.Stop(valid), pending?.shares)
        assertEquals(1, valid.size)
    }

    @Test
    fun a_file_without_the_key_has_no_deletion() = daoTest { directory ->
        directory.resolve("preferences.json").writeText("""{"lastSelectedGradeScaleId":"s","gradingAutoAdvance":false}""")

        assertNull(AccountDeletionDaoImpl(reopened(directory)).getPendingDeletion().first())
        assertEquals("s", PreferencesDaoImpl(reopened(directory)).getLastSelectedGradeScaleId().first())
    }

    @Test
    fun an_unknown_stage_starts_again_at_the_server() = daoTest { directory ->
        directory.resolve("preferences.json").writeText(
            """{"lastSelectedGradeScaleId":"s","pendingAccountDeletion":{"uid":"u","removesLocalData":true,"stage":"Later"}}""",
        )

        val expected = PendingAccountDeletion("u", removesLocalData = true, stage = AccountDeletionStage.Online)
        assertEquals(expected, AccountDeletionDaoImpl(reopened(directory)).getPendingDeletion().first())
        assertEquals("s", PreferencesDaoImpl(reopened(directory)).getLastSelectedGradeScaleId().first())
    }

    @Test
    fun the_last_selected_scale_can_be_forgotten() = daoTest { directory ->
        assertTrue(PreferencesDaoImpl(reopened(directory)).setLastSelectedGradeScaleId("s").isSome())

        assertTrue(PreferencesDaoImpl(reopened(directory)).setLastSelectedGradeScaleId(null).isSome())

        assertNull(PreferencesDaoImpl(reopened(directory)).getLastSelectedGradeScaleId().first())
    }

    /** A step may only follow a stored stage, so a failed write must neither throw nor look stored. */
    @Test
    fun a_write_that_fails_is_none() = daoTest { directory ->
        val sut = AccountDeletionDaoImpl(reopened(directory))
        assertNull(sut.getPendingDeletion().first())
        directory.resolve("preferences.json").deleteRecursively()
        directory.resolve("preferences.json").resolve("in-the-way").mkdirs()

        assertEquals(None, sut.setPendingDeletion(PendingAccountDeletion("u", true, AccountDeletionStage.Online)))
        assertNull(sut.getPendingDeletion().first())
    }
}
