package de.felixlf.gradingscale2.entities.features.classes.common

import arrow.core.Either
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.classes.common.ClassesTestFixtures.summaries
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.usecases.classes.DeleteClassError
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ClassCreatorTest {
    private val creations = mutableListOf<Pair<String, String?>>()
    private val deletions = mutableListOf<String>()
    private val snackbars = mutableListOf<RecordedSnackbar>()
    private var createResult: Option<String> = Some("new1")
    private var deleteResult: Either<DeleteClassError, SchoolClass> = SchoolClass("new1", "10b").right()
    private val sources = CopySourceOptions.of(summaries())

    private val sut = ClassCreator(
        createClass = { name, copyFrom ->
            creations += name to copyFrom
            createResult
        },
        deleteClass = { id ->
            deletions += id
            deleteResult
        },
        showTextSnackbar = snackbars.recorder(),
        texts = FakeClassesTexts,
    )

    @Test
    fun create_empty_passesRawName_snackbarTrimmed_withUndo() = runTest {
        assertEquals(Some("new1"), sut.create(" 10b ", null, sources))

        assertEquals(listOf<Pair<String, String?>>(" 10b " to null), creations)
        assertEquals(listOf("classCreated:10b:-"), snackbars.texts)
        assertNotNull(snackbars.single().onUndo)
    }

    @Test
    fun create_copy_namesSourceWithItsStudentCount() = runTest {
        sut.create("10b", "9b", sources)

        assertEquals(listOf<Pair<String, String?>>("10b" to "9b"), creations)
        assertEquals(listOf("classCreated:10b:9b:2"), snackbars.texts)
    }

    @Test
    fun create_failure_showsCreateFailed_withoutUndo() = runTest {
        createResult = None
        assertEquals(None, sut.create("10b", null, sources))

        assertEquals(listOf("createFailed"), snackbars.texts)
        assertNull(snackbars.single().onUndo)
    }

    @Test
    fun create_withoutAnnounce_noSuccessSnackbar() = runTest {
        assertEquals(Some("new1"), sut.create("10b", null, sources, announce = false))

        assertEquals(1, creations.size)
        assertEquals(emptyList(), snackbars.texts)
    }

    @Test
    fun create_withoutAnnounce_failureIsStillShown() = runTest {
        createResult = None
        assertEquals(None, sut.create("10b", null, sources, announce = false))

        assertEquals(listOf("createFailed"), snackbars.texts)
    }

    @Test
    fun create_undo_deletesNewClass() = runTest {
        sut.create("10b", null, sources)
        snackbars.single().onUndo!!.invoke()

        assertEquals(listOf("new1"), deletions)
        assertEquals(1, snackbars.size)
    }

    @Test
    fun create_undoFails_showsUndoFailed() = runTest {
        deleteResult = DeleteClassError.WriteFailed.left()
        sut.create("10b", null, sources)
        snackbars.single().onUndo!!.invoke()

        assertEquals(listOf("classCreated:10b:-", "undoFailed"), snackbars.texts)
    }
}
