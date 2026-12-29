package de.felixlf.gradingscale2.entities.usecases.sharing

import app.cash.turbine.test
import arrow.core.Either
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.repositories.FakeGradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.FakeSharedCatalog
import de.felixlf.gradingscale2.entities.repositories.FakeSharedCopyRepository
import de.felixlf.gradingscale2.entities.sharing.CopyScale
import de.felixlf.gradingscale2.entities.sharing.ImportedItem
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.ShareMeta
import de.felixlf.gradingscale2.entities.sharing.SharedContent
import de.felixlf.gradingscale2.entities.sharing.SharedItem
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.entities.sharing.SharingError
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ImportSharedItemUseCaseTest {
    private val shareId = checkNotNull(ShareId.parseOrNull("3q2-7wAAQJmZ8Q2qVb1aWg"))
    private val scale = GradeScale(
        id = "shared-scale",
        gradeScaleName = "German grades",
        totalPoints = 10.0,
        grades = persistentListOf(
            Grade(namedGrade = "1", percentage = 0.875, idOfGradeScale = "shared-scale", nameOfScale = "German grades", uuid = "g1"),
        ),
    )
    private val rubric = Rubric(
        id = "shared-rubric",
        name = "Oral exam",
        gradeScaleId = scale.id,
        criteria = persistentListOf(Criterion("c1", "Content", 1.0)),
        descriptors = persistentListOf(Descriptor("shared-rubric", "c1", "g1", "Fluent")),
    )
    private val item = SharedItem(
        id = shareId,
        meta = ShareMeta(country = "DE", name = "Oral exam", city = "Berlin"),
        content = SharedContent.RubricWithScale(rubric, scale),
        createdAt = 1,
        listed = true,
        by = SharerCode.random(),
    )

    private val catalog = FakeSharedCatalog().apply { items = mapOf(shareId to item) }
    private val scales = FakeGradeScaleRepository()
    private val copies = FakeSharedCopyRepository(scales)
    private var lastId = 0
    private val importItem = ImportSharedItemUseCaseImpl(catalog, scales, copies, { "new-${++lastId}" }, { 42L })

    @Test
    fun theImportedRubric_isStoredWithItsScaleAndOrigin() = runTest {
        val imported = importItem(shareId, "Germany")

        val copy = copies.copies.single()
        val stored = checkNotNull(copy.rubric)
        assertEquals(
            Either.Right(ImportedItem(SharedType.Rubrics, stored.id, shareId.value, "DE", "Berlin", 42)),
            imported,
        )
        assertEquals(assertIs<CopyScale.New>(copy.scale).scale.id, stored.gradeScaleId)
    }

    @Test
    fun aSecondImport_makesASecondRubric_andNoSecondScale() = runTest {
        importItem(shareId, "Germany")
        importItem(shareId, "Germany")

        val (first, second) = copies.copies
        assertEquals(CopyScale.Reused(first.scale.scaleId), second.scale)
        assertTrue(first.itemId != second.itemId)
    }

    @Test
    fun aChangedOrRemovedShare_leavesTheCopyAlone() = runTest {
        importItem(shareId, "Germany")
        val before = copies.copies.single()

        catalog.items = emptyMap()
        val again = importItem(shareId, "Germany")

        assertEquals(Either.Left(ImportSharedError.NotRead(SharingError.NotFound)), again)
        assertEquals(listOf(before), copies.copies)
    }

    @Test
    fun aShareWhichCannotBeRead_writesNothing() = runTest {
        listOf(SharingError.Unreachable, SharingError.NewerApp, SharingError.Unreadable).forEach { error ->
            catalog.failure = error

            assertEquals(Either.Left(ImportSharedError.NotRead(error)), importItem(shareId, "Germany"))
        }
        assertTrue(copies.copies.isEmpty())
    }

    @Test
    fun aFailedWrite_isReported() = runTest {
        copies.insertFails = true

        assertEquals(Either.Left(ImportSharedError.NotSaved), importItem(shareId, "Germany"))
    }

    @Test
    fun ownItemsWhichCannotBeRead_stopTheImport() = runTest {
        copies.readHangs = true

        assertEquals(Either.Left(ImportSharedError.NotSaved), importItem(shareId, "Germany"))
        assertTrue(copies.copies.isEmpty())
    }

    @Test
    fun importedItems_areEmptyWhereSharingIsNotShown() = runTest {
        importItem(shareId, "Germany")

        GetImportedItemsUseCaseImpl(copies, SharingAvailability(isAvailable = false))().test {
            assertTrue(awaitItem().isEmpty())
            awaitComplete()
        }
        GetImportedItemsUseCaseImpl(copies, SharingAvailability(isAvailable = true))().test {
            assertEquals(2, awaitItem().size)
        }
    }
}
