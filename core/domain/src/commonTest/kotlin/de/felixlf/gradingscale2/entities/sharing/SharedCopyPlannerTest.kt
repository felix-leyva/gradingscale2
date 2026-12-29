package de.felixlf.gradingscale2.entities.sharing

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricStructureValidator
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SharedCopyPlannerTest {
    private val scale = SharingFixtures.scale
    private val shareId = SharingFixtures.id

    private var lastId = 0
    private val newId: () -> String = { "new-${++lastId}" }

    private fun own(vararg scales: GradeScale, sources: Map<String, String> = emptyMap()) =
        OwnScales(scales.toList().toImmutableList(), sources.toImmutableMap())

    private fun item(content: SharedContent) =
        SharedItem(shareId, SharingFixtures.meta, content, createdAt = 1, listed = true, by = SharingFixtures.code)

    private fun plan(content: SharedContent, own: OwnScales = own()) =
        SharedCopyPlanner.plan(item(content), own, countryName = "Germany", importedAt = 42, newId = newId)

    private fun scaleOf(
        id: String,
        name: String = scale.gradeScaleName,
        totalPoints: Double = scale.totalPoints,
        grades: List<Grade> = scale.grades,
    ) = GradeScale(
        id = id,
        gradeScaleName = name,
        totalPoints = totalPoints,
        grades = grades.map { it.copy(idOfGradeScale = id, nameOfScale = name, uuid = "$id-${it.uuid}") }.toPersistentList(),
    )

    private fun newScaleOf(copy: SharedCopy): GradeScale = assertIs<CopyScale.New>(copy.scale).scale

    @Test
    fun aRubricCopy_hasOnlyNewIds_andItsReferencesFollow() {
        val copy = plan(SharingFixtures.rubricContent)

        val rubric = checkNotNull(copy.rubric)
        val levels = assertIs<LevelMode.Custom>(rubric.levelMode).levels
        val oldIds = SharingFixtures.customRubric.allCriterionIds + "r-1" + "cl-1" + "cl-2"
        val newIds = rubric.allCriterionIds + rubric.id + levels.map { it.id }
        assertTrue(newIds.none { it in oldIds })
        assertEquals(newScaleOf(copy).id, rubric.gradeScaleId)
        assertTrue(RubricStructureValidator.isValid(rubric))
        assertEquals(listOf("Excellent", "Not yet"), levels.map { it.name })
        assertEquals(listOf("Execution", "Vocabulary", "Range", "Choice"), rubric.allCriteria.map { it.name })
        assertEquals(
            listOf("Execution/Excellent/Fluent", "Range/Excellent/Wide \"range\"\nof words", "Range/Not yet/"),
            rubric.descriptorLines(levels.associate { it.id to it.name }),
        )
    }

    private fun Rubric.descriptorLines(levelNames: Map<String, String>): List<String> {
        val criterionNames = allCriteria.associate { it.id to it.name }
        return descriptors.map {
            assertEquals(id, it.rubricId)
            "${criterionNames.getValue(it.criterionId)}/${levelNames.getValue(it.levelKey)}/${it.text}"
        }
    }

    @Test
    fun textsOfAOnePerGradeRubric_followTheGradesOfTheNewScale() {
        val copy = plan(SharingFixtures.onePerGradeContent)

        val newGrades = newScaleOf(copy).sortedGrades
        val rubric = checkNotNull(copy.rubric)
        assertEquals(LevelMode.OnePerGrade, rubric.levelMode)
        assertEquals(listOf(newGrades.first().uuid), rubric.descriptors.map { it.levelKey })
        assertTrue(newGrades.none { grade -> scale.grades.any { it.uuid == grade.uuid } })
    }

    @Test
    fun textsOfUnknownCriteriaAndLevels_areDropped() {
        val rubric = SharingFixtures.onePerGradeRubric.copy(
            descriptors = persistentListOf(
                Descriptor("r-1", "gone", "grade-1", "lost"),
                Descriptor("r-1", "c-vocab", "grade-1", "on a parent"),
                Descriptor("r-1", "c-exec", "gone", "lost"),
                Descriptor("r-1", "c-exec", "grade-6", "kept"),
            ),
        )

        val copy = plan(SharedContent.RubricWithScale(rubric, scale))

        assertEquals(listOf("kept"), checkNotNull(copy.rubric).descriptors.map { it.text })
    }

    @Test
    fun anIdenticalOwnScale_isUsed_behindOtherScales() {
        val nearName = scaleOf("near-name", name = "Deutschland 1–5")
        val nearTotal = scaleOf("near-total", totalPoints = 10.0)
        val nearGrade = scaleOf("near-grade", grades = scale.grades.map { it.copy(percentage = it.percentage * 0.9) })
        val same = scaleOf("same")

        val copy = plan(SharingFixtures.onePerGradeContent, own(nearName, nearTotal, nearGrade, same))

        assertEquals(CopyScale.Reused("same"), copy.scale)
        val rubric = checkNotNull(copy.rubric)
        assertEquals("same", rubric.gradeScaleId)
        assertEquals(listOf("same-grade-1"), rubric.descriptors.map { it.levelKey })
    }

    @Test
    fun theScaleFromTheSameShare_goesBeforeAnIdenticalOne_underAnyName() {
        val identical = scaleOf("identical")
        val fromShare = scaleOf("from-share", name = "Renamed by me")

        val copy = plan(SharingFixtures.onePerGradeContent, own(identical, fromShare, sources = mapOf("from-share" to shareId.value)))

        assertEquals(CopyScale.Reused("from-share"), copy.scale)
    }

    @Test
    fun aSharedScaleShareId_isTheSourceToLookFor() {
        val source = checkNotNull(SharingFixtures.rubricContent.scaleShareId)
        val fromShare = scaleOf("from-share", name = "Renamed by me")

        val copy = plan(SharingFixtures.rubricContent, own(fromShare, sources = mapOf("from-share" to source.value)))

        assertEquals(CopyScale.Reused("from-share"), copy.scale)
    }

    @Test
    fun anEditedOrEmptiedCopy_isNotUsedAgain() {
        val edited = scaleOf("edited", grades = scale.grades.map { it.copy(percentage = it.percentage / 2) })
        val emptied = scaleOf("emptied", grades = emptyList())
        val sources = mapOf("edited" to shareId.value, "emptied" to shareId.value)

        val copy = plan(SharingFixtures.onePerGradeContent, own(edited, emptied, sources = sources))

        val created = assertIs<CopyScale.New>(copy.scale)
        assertEquals(shareId, created.sourceShareId)
        assertEquals("Deutschland 1–6 - Germany", created.scale.gradeScaleName)
    }

    @Test
    fun aBuiltInScale_isUsedUnderAnotherName_butNotWithOtherGrades() {
        val changed = scaleOf("builtin-1", name = "Other", grades = scale.grades.dropLast(1))
        val renamed = scaleOf("builtin-2", name = "Germany 1-6")

        val copy = plan(SharingFixtures.onePerGradeContent, own(changed, renamed))

        assertEquals(CopyScale.Reused("builtin-2"), copy.scale)
    }

    @Test
    fun anOwnScaleUnderAnotherName_isNotTheSame() {
        val copy = plan(SharingFixtures.onePerGradeContent, own(scaleOf("mine", name = "My scale")))

        assertEquals(scale.gradeScaleName, newScaleOf(copy).gradeScaleName)
    }

    @Test
    fun gradesWithOnePercentage_mustComeInTheSameOrder() {
        val tied = persistentListOf(grade("a", "A", 0.5), grade("b", "B", 0.5), grade("f", "F", 0.0))
        val shared = scale.copy(grades = tied)
        val swapped = scaleOf("swapped", grades = listOf(tied[1], tied[0], tied[2]))
        val rubric = SharingFixtures.onePerGradeRubric.copy(descriptors = persistentListOf())

        assertNull(SharedScaleMatch.reusableScale(SharedContent.RubricWithScale(rubric, shared), shareId, own(swapped)))
    }

    @Test
    fun twoEqualGrades_bothKeepTheirText() {
        val twins = persistentListOf(grade("a", "A", 0.5), grade("b", "A", 0.5))
        val rubric = SharingFixtures.onePerGradeRubric.copy(
            descriptors = persistentListOf(
                Descriptor("r-1", "c-exec", "a", "first"),
                Descriptor("r-1", "c-exec", "b", "second"),
            ),
        )

        val copy = plan(SharedContent.RubricWithScale(rubric, scale.copy(grades = twins)))

        val descriptors = checkNotNull(copy.rubric).descriptors
        assertEquals(listOf("first", "second"), descriptors.map { it.text })
        assertEquals(newScaleOf(copy).sortedGrades.map { it.uuid }, descriptors.map { it.levelKey })
    }

    private fun grade(uuid: String, name: String, percentage: Double) =
        Grade(namedGrade = name, percentage = percentage, idOfGradeScale = scale.id, nameOfScale = scale.gradeScaleName, uuid = uuid)

    @Test
    fun aSharedGradeScale_isAlwaysCopied_underAFreeName() {
        val first = scaleOf("first")
        val second = scaleOf("second", name = "Deutschland 1–6 - Germany")
        val third = scaleOf("third", name = "Deutschland 1–6 - Germany (1)")

        val copy = plan(SharingFixtures.scaleContent, own(first, second, third))

        val created = newScaleOf(copy)
        assertNull(copy.rubric)
        assertEquals(SharedType.GradeScales, copy.type)
        assertEquals(created.id, copy.itemId)
        assertEquals("Deutschland 1–6 - Germany (2)", created.gradeScaleName)
        assertEquals(scale.totalPoints, created.totalPoints)
        assertEquals(scale.grades.map { it.namedGrade to it.percentage }, created.grades.map { it.namedGrade to it.percentage })
        assertTrue(created.grades.all { it.idOfGradeScale == created.id && it.nameOfScale == created.gradeScaleName })
    }

    @Test
    fun anIdenticalScale_hasTheNameAndTheGrades() {
        val otherName = scaleOf("other-name", name = "Mine")
        val otherTotal = scaleOf("other-total", totalPoints = 10.0)
        val same = scaleOf("same")

        assertEquals("same", SharedScaleMatch.identicalScale(scale, own(otherName, otherTotal, same))?.id)
        assertNull(SharedScaleMatch.identicalScale(scale, own(otherName, otherTotal)))
    }

    @Test
    fun theOrigin_keepsPlaceAndTime_andTwoImportsShareNoId() {
        val first = plan(SharingFixtures.rubricContent)
        val second = plan(SharingFixtures.rubricContent)

        assertEquals(ShareOrigin(shareId, country = "DE", city = "München", importedAt = 42), first.origin)
        assertNotEquals(first.itemId, second.itemId)
        assertNotEquals(first.scale.scaleId, second.scale.scaleId)
    }
}
