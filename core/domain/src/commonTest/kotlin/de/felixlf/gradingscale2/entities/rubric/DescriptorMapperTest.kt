package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DescriptorMapperTest {

    private fun germanScale(): GradeScale = GradeScale(
        id = "de",
        gradeScaleName = "German grades 1–6",
        totalPoints = 100.0,
        grades = persistentListOf(
            Grade(namedGrade = "1", percentage = 0.92, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-1"),
            Grade(namedGrade = "2", percentage = 0.81, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-2"),
            Grade(namedGrade = "3", percentage = 0.67, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-3"),
            Grade(namedGrade = "4", percentage = 0.50, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-4"),
            Grade(namedGrade = "5", percentage = 0.30, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-5"),
            Grade(namedGrade = "6", percentage = 0.00, idOfGradeScale = "de", nameOfScale = "de", uuid = "de-6"),
        ),
    )

    private fun points0To15Scale(): GradeScale {
        val thresholds = listOf(
            15 to 0.95, 14 to 0.90, 13 to 0.85, 12 to 0.80,
            11 to 0.75, 10 to 0.70, 9 to 0.65, 8 to 0.60,
            7 to 0.55, 6 to 0.50, 5 to 0.45, 4 to 0.40,
            3 to 0.33, 2 to 0.27, 1 to 0.20, 0 to 0.00,
        )
        return GradeScale(
            id = "pts",
            gradeScaleName = "Points 0–15",
            totalPoints = 15.0,
            grades = thresholds.map { (pts, pct) ->
                Grade(
                    namedGrade = pts.toString(),
                    percentage = pct,
                    idOfGradeScale = "pts",
                    nameOfScale = "pts",
                    uuid = "pts-$pts",
                )
            }.toPersistentList(),
        )
    }

    @Test
    fun mapsGerman1To6DescriptorsToPoints0To15ByMidpoint() {
        val de = germanScale()
        val pts = points0To15Scale()

        val sourceDescriptors = persistentListOf(
            Descriptor("r1", "range", "de-1", "Text 1"),
            Descriptor("r1", "range", "de-2", "Text 2"),
            Descriptor("r1", "range", "de-3", "Text 3"),
            Descriptor("r1", "range", "de-4", "Text 4"),
            Descriptor("r1", "range", "de-5", "Text 5"),
            Descriptor("r1", "range", "de-6", "Text 6"),
        )

        val mapped = DescriptorMapper.mapToScale(sourceDescriptors, fromScale = de, toScale = pts)
        val byKey = mapped.associate { it.levelKey to it.text }

        assertEquals(16, mapped.size)
        // Spec §5.4 + DesktopEditor.dc.html:
        // 15 (97.5%) & 14 (92%) -> grade 1
        assertEquals("Text 1", byKey["pts-15"])
        assertEquals("Text 1", byKey["pts-14"])
        // 13 (87%) & 12 (82%) -> grade 2
        assertEquals("Text 2", byKey["pts-13"])
        assertEquals("Text 2", byKey["pts-12"])
        // 11 (77%), 10 (72%), 9 (67%) -> grade 3
        assertEquals("Text 3", byKey["pts-11"])
        assertEquals("Text 3", byKey["pts-10"])
        assertEquals("Text 3", byKey["pts-9"])
        // 8 (62%), 7 (57%), 6 (52%) -> grade 4
        assertEquals("Text 4", byKey["pts-8"])
        assertEquals("Text 4", byKey["pts-7"])
        assertEquals("Text 4", byKey["pts-6"])
        // 5 (47%), 4 (42%), 3 (36%) -> grade 5
        assertEquals("Text 5", byKey["pts-5"])
        assertEquals("Text 5", byKey["pts-4"])
        assertEquals("Text 5", byKey["pts-3"])
        // 2 (29.5% < 30%), 1 (23%), 0 (9.5%) -> grade 6
        assertEquals("Text 6", byKey["pts-2"])
        assertEquals("Text 6", byKey["pts-1"])
        assertEquals("Text 6", byKey["pts-0"])
    }

    @Test
    fun mapsReversePointsToGermanAndHandlesCustomLevelsAndBlanks() {
        val de = germanScale()
        val pts = points0To15Scale()

        val ptsDescriptors = (0..15).map { p ->
            Descriptor("r1", "c1", "pts-$p", "P$p")
        }.toImmutableList()
        val toDe = DescriptorMapper.mapToScale(ptsDescriptors, fromScale = pts, toScale = de).associate { it.levelKey to it.text }
        // Each point goes to the grade that covers its middle, so all 16 texts are kept, from the better to the weaker one.
        assertEquals("P15\n\nP14", toDe["de-1"]) // 14 is 92 % in the middle: exactly the start of grade 1
        assertEquals("P13\n\nP12", toDe["de-2"])
        assertEquals("P11\n\nP10\n\nP9", toDe["de-3"]) // 9 is 67 % in the middle: exactly the start of grade 3
        assertEquals("P8\n\nP7\n\nP6", toDe["de-4"])
        assertEquals("P5\n\nP4\n\nP3", toDe["de-5"])
        assertEquals("P2\n\nP1\n\nP0", toDe["de-6"]) // 2 is 29.5 % in the middle, below the 30 % of grade 5

        // OnePerGrade -> Custom and blank descriptors skipped
        val deLevels = Levels.forGradeScale(de)
        val customLevels = Levels.forCustomLevels(
            persistentListOf(
                CustomLevel("L1", "Excellent", 0.85),
                CustomLevel("L2", "Good", 0.6),
                CustomLevel("L3", "Not yet", 0.0),
            ),
        )
        val partialDe = persistentListOf(
            Descriptor("r1", "c1", "de-1", "Top"),
            Descriptor("r1", "c1", "de-3", "   "),
            Descriptor("r1", "c2", "de-6", "Low"),
        )
        val mappedCustom = DescriptorMapper.mapDescriptors(partialDe, deLevels, customLevels)
        assertEquals(
            listOf(
                Descriptor("r1", "c1", "L1", "Top"),
                Descriptor("r1", "c2", "L3", "Low"),
            ),
            mappedCustom,
        )

        // Unsorted sourceLevels, tie-breaking on equal startPercent, and fallback below min startPercent
        val reversedDe = deLevels.reversed().toImmutableList()
        val mappedFromReversed = DescriptorMapper.mapDescriptors(partialDe, reversedDe, customLevels)
        assertEquals(mappedCustom, mappedFromReversed)

        val tiedSources = persistentListOf(
            RubricLevel("a", "A", 0.95, 0.95),
            RubricLevel("a-plus", "A+", 0.95, 1.0),
            RubricLevel("f", "F", 0.0, 0.94),
        )
        val highTarget = RubricLevel("t-high", "Top", 0.96, 1.0)
        assertEquals("a-plus", DescriptorMapper.findSourceLevel(highTarget, tiedSources)?.key)

        val truncatedSources = persistentListOf(
            RubricLevel("s1", "High", 0.6, 1.0),
            RubricLevel("s2", "Mid", 0.2, 0.59),
        )
        val lowTarget = RubricLevel("t-low", "Low", 0.0, 0.19)
        assertEquals("s2", DescriptorMapper.findSourceLevel(lowTarget, truncatedSources)?.key)

        // Duplicate blank after non-blank does not drop written text; multiple rubrics stay isolated
        val duplicateAndMultiRubric = persistentListOf(
            Descriptor("r1", "c1", "de-1", "First written"),
            Descriptor("r1", "c1", "de-1", ""),
            Descriptor("r2", "c1", "de-1", "Other rubric"),
        )
        val mappedMulti = DescriptorMapper.mapDescriptors(duplicateAndMultiRubric, deLevels, customLevels)
        assertEquals(
            listOf(
                Descriptor("r1", "c1", "L1", "First written"),
                Descriptor("r2", "c1", "L1", "Other rubric"),
            ),
            mappedMulti,
        )

        // Empty inputs
        assertNull(DescriptorMapper.findSourceLevel(customLevels[0], persistentListOf()))
        assertTrue(DescriptorMapper.mapDescriptors(persistentListOf(), deLevels, customLevels).isEmpty())
        assertTrue(DescriptorMapper.mapDescriptors(partialDe, persistentListOf(), customLevels).isEmpty())
        assertTrue(DescriptorMapper.mapDescriptors(partialDe, deLevels, persistentListOf()).isEmpty())
    }

    @Test
    fun findSourceLevelToleratesUlpBelowSourceStartAndMapsFractionalThirds() {
        // Target [0.15, 0.0]: the last midpoint is (0.0 + 0.13999999999999999) / 2, one ulp below 0.07.
        val targets = Levels.forCustomLevels(persistentListOf(CustomLevel("T1", "High", 0.15), CustomLevel("T2", "Low", 0.0)))
        assertEquals(0.06999999999999999, targets[1].midpoint)
        val sources = Levels.forCustomLevels(persistentListOf(CustomLevel("S1", "High", 0.07), CustomLevel("S2", "Low", 0.0)))
        // Unsorted sources with a tied start: the wider level wins the tie.
        val unsortedSources = persistentListOf(sources[1], RubricLevel("tie", "Tie", 0.07, 0.07), sources[0])
        assertEquals("S1", DescriptorMapper.findSourceLevel(targets[1], unsortedSources)?.key)
        assertEquals("S1", DescriptorMapper.findSourceLevel(targets[0], unsortedSources)?.key)
        // A midpoint exactly EPSILON below a source start still maps to it (inclusive tolerance).
        val edgeTarget = RubricLevel("edge", "Edge", 0.0, 1.0, midpoint = 0.5 - 1e-9)
        val halves = persistentListOf(RubricLevel("lo", "Lo", 0.0, 0.49), RubricLevel("hi", "Hi", 0.5, 1.0))
        assertEquals("hi", DescriptorMapper.findSourceLevel(edgeTarget, halves)?.key)

        // Custom thirds source -> German one-per-grade target.
        val thirds = Levels.forCustomLevels(
            persistentListOf(
                CustomLevel("A", "Top", 2.0 / 3.0),
                CustomLevel("B", "Mid", 1.0 / 3.0),
                CustomLevel("C", "Low", 0.0),
            ),
        )
        val deLevels = Levels.forGradeScale(germanScale())
        assertEquals(
            listOf("A", "A", "A", "B", "B", "C"),
            deLevels.map { DescriptorMapper.findSourceLevel(it, thirds.reversed().toImmutableList())?.key },
        )
        val mapped = DescriptorMapper.mapDescriptors(
            persistentListOf(Descriptor("r1", "c1", "B", "Middle"), Descriptor("r1", "c1", "A", "Top")),
            thirds,
            deLevels,
        )
        assertEquals(listOf("Top", "Top", "Top", "Middle", "Middle"), mapped.map { it.text })
        assertEquals(listOf("de-1", "de-2", "de-3", "de-4", "de-5"), mapped.map { it.levelKey })
    }

    @Test
    fun mergeMappedDescriptorsPreservesOriginalsAndEmptyCellsOnRoundTripSwitch() {
        val deLevels = Levels.forGradeScale(germanScale())
        val ptsLevels = Levels.forGradeScale(points0To15Scale())

        val initialDe = persistentListOf(
            Descriptor("r1", "c1", "de-1", "Orig 1"),
            Descriptor("r1", "c1", "de-2", "Orig 2"),
            Descriptor("r1", "c1", "de-3", "Orig 3"),
            Descriptor("r1", "c1", "de-4", "Orig 4"),
            Descriptor("r1", "c1", "de-5", "Orig 5"),
            Descriptor("r1", "c1", "de-6", "Orig 6"),
        )

        // Switch 1-6 -> 0-15: keeps original 1-6 texts and adds mapped 0-15 texts
        val afterSwitchToPts = DescriptorMapper.mergeMappedDescriptors(initialDe, deLevels, ptsLevels).descriptors
        assertEquals(22, afterSwitchToPts.size)
        assertEquals("Orig 1", afterSwitchToPts.first { it.levelKey == "de-1" }.text)
        assertEquals("Orig 1", afterSwitchToPts.first { it.levelKey == "pts-14" }.text)

        // User edits pts-14 on 0-15, adds new criterion c2 on 0-15, then switches back 0-15 -> 1-6:
        // c1's original 1-6 texts remain intact while new criterion c2 maps onto 1-6.
        val editedWithNewCriterion = (
            afterSwitchToPts.map {
                if (it.levelKey == "pts-14") it.copy(text = "Edited 14 pts") else it
            } + Descriptor("r1", "c2", "pts-15", "New criterion top")
            ).toImmutableList()
        val afterSwitchBack = DescriptorMapper.mergeMappedDescriptors(editedWithNewCriterion, ptsLevels, deLevels).descriptors
        assertEquals("Orig 1", afterSwitchBack.first { it.criterionId == "c1" && it.levelKey == "de-1" }.text)
        assertEquals("Edited 14 pts", afterSwitchBack.first { it.criterionId == "c1" && it.levelKey == "pts-14" }.text)
        assertEquals("New criterion top", afterSwitchBack.first { it.criterionId == "c2" && it.levelKey == "de-1" }.text)

        // Round-trip 0-15 -> 1-6 -> 0-15 with blank pts-14 does NOT bleed pts-15 text into pts-14
        val startOnPts = persistentListOf(
            Descriptor("r1", "c1", "pts-15", "Perfect"),
            Descriptor("r1", "c1", "pts-14", ""),
        )
        val ptsToDe = DescriptorMapper.mergeMappedDescriptors(startOnPts, ptsLevels, deLevels).descriptors
        val ptsRoundTrip = DescriptorMapper.mergeMappedDescriptors(ptsToDe, deLevels, ptsLevels).descriptors
        assertEquals("Perfect", ptsRoundTrip.first { it.levelKey == "pts-15" }.text)
        assertEquals("", ptsRoundTrip.first { it.levelKey == "pts-14" }.text)

        // Round-trip 1-6 -> custom -> 1-6 keeps Sentence structure's empty de-5 and de-6 empty
        val sentenceStructure = persistentListOf(
            Descriptor("r1", "structure", "de-1", "D1"),
            Descriptor("r1", "structure", "de-2", "D2"),
            Descriptor("r1", "structure", "de-3", "D3"),
            Descriptor("r1", "structure", "de-4", "D4"),
            Descriptor("r1", "structure", "de-5", ""),
            Descriptor("r1", "structure", "de-6", ""),
        )
        val customLevels = Levels.forCustomLevels(
            persistentListOf(
                CustomLevel("L1", "High", 0.8),
                CustomLevel("L2", "Mid", 0.3),
                CustomLevel("L3", "Low", 0.0),
            ),
        )
        val toCustom = DescriptorMapper.mergeMappedDescriptors(sentenceStructure, deLevels, customLevels).descriptors
        val backToDe = DescriptorMapper.mergeMappedDescriptors(toCustom, customLevels, deLevels).descriptors
        assertEquals("", backToDe.first { it.levelKey == "de-5" }.text)
        assertEquals("", backToDe.first { it.levelKey == "de-6" }.text)

        // When nothing maps (e.g. empty target levels), returns existing list unchanged
        val nothing = DescriptorMapper.mergeMappedDescriptors(initialDe, deLevels, persistentListOf())
        assertEquals(DescriptorMerge(initialDe, persistentMapOf()), nothing)

        // When all target levels already have entries, the edited one included, returns existing list unchanged
        val editedPts = afterSwitchToPts.map { if (it.levelKey == "pts-14") it.copy(text = "Edited") else it }.toImmutableList()
        assertEquals(DescriptorMerge(editedPts, persistentMapOf()), DescriptorMapper.mergeMappedDescriptors(editedPts, deLevels, ptsLevels))
        assertEquals(DescriptorMerge(editedPts, persistentMapOf()), DescriptorMapper.mergeMappedDescriptors(editedPts, ptsLevels, deLevels))

        // Copies that nobody edited go when they are left; the originals stay.
        val back = DescriptorMapper.mergeMappedDescriptors(afterSwitchToPts, ptsLevels, deLevels)
        assertEquals(DescriptorMerge(initialDe, persistentMapOf()), back)
    }

    /** The scales of the app as they are: the suggested levels of KMK start at 80, 60 and 40 %. */
    @Test
    fun levelsThatNobodyTakes_goToTheLevelThatCoversTheirMiddle() {
        val grundschule = Levels.forGradeScale(ShippedScaleFixtures.grundschule)
        val kmk = Levels.forGradeScale(ShippedScaleFixtures.kmk)
        val kmkSuggestion = Levels.forCustomLevels(Levels.preset(ShippedScaleFixtures.kmk) { it.name })
        val ownSuggestion = Levels.forCustomLevels(Levels.preset(ShippedScaleFixtures.grundschule) { it.name })

        assertEquals(
            listOf("1\n\n2", "3", "4\n\n5", "6"),
            mappedTexts(grundschule, kmkSuggestion),
        )
        assertEquals(
            listOf(
                "15 (1+)\n\n14 (1)",
                "13 (1-)\n\n12 (2+)",
                "11 (2)\n\n10 (2-)\n\n9 (3+)",
                "8 (3)\n\n7 (3-)\n\n6 (4+)",
                "5 (4)\n\n4 (4-)\n\n3 (5+)\n\n2 (5)\n\n1 (5-)",
                "0 (6)",
            ),
            mappedTexts(kmk, grundschule),
        )
        assertEquals(listOf("1\n\n2", "3\n\n4", "5", "6"), mappedTexts(grundschule, ownSuggestion))
    }

    /** The name of every source level as its text; both lists and the descriptors come in any order. */
    private fun mappedTexts(source: ImmutableList<RubricLevel>, target: ImmutableList<RubricLevel>): List<String?> {
        val descriptors = source.map { Descriptor("r1", "c1", it.key, it.name) }
        val inOrder = DescriptorMapper.mapDescriptors(descriptors.toImmutableList(), source, target).associate { it.levelKey to it.text }
        val shuffled = DescriptorMapper.mapDescriptors(
            descriptors.reversed().toImmutableList(),
            source.shuffled(Random(5)).toImmutableList(),
            target.reversed().toImmutableList(),
        ).associate { it.levelKey to it.text }
        assertEquals(inOrder, shuffled)
        return target.map { inOrder[it.key] }
    }

    @Test
    fun blankAndUnknownEntries_areNeverJoinedAndCriteriaStayApart() {
        val grundschule = Levels.forGradeScale(ShippedScaleFixtures.grundschule)
        val suggestion = Levels.forCustomLevels(Levels.preset(ShippedScaleFixtures.kmk) { it.name })
        val descriptors = persistentListOf(
            Descriptor("r0", "c1", "grundschule-1", "Other rubric"),
            Descriptor("r1", "c0", "grundschule-2", "Other criterion"),
            Descriptor("r1", "c1", "stale", "Stale"),
            Descriptor("r1", "only stale", "stale", "Stale"),
            Descriptor("r1", "c1", "grundschule-4", "4"),
            Descriptor("r1", "c1", "grundschule-1", "1"),
            Descriptor("r1", "c1", "grundschule-2", " "),
        )

        val merge = DescriptorMapper.mergeMappedDescriptors(descriptors, grundschule, suggestion)

        // Grade 2 covers the middle of L1 but has no text, so the text of grade 1 fills the cell and nothing is joined.
        assertEquals(
            descriptors + listOf(
                Descriptor("r0", "c1", "L1", "Other rubric"),
                Descriptor("r1", "c0", "L1", "Other criterion"),
                Descriptor("r1", "c1", "L1", "1"),
                Descriptor("r1", "c1", "L3", "4"),
            ),
            merge.descriptors,
        )
        assertEquals(mapOf("c1" to 0, "c0" to 0), merge.joinedCounts)
    }

    @Test
    fun joinedCounts_countTheAddedTextsOfEachCriterion() {
        val kmk = Levels.forGradeScale(ShippedScaleFixtures.kmk)
        val grundschule = Levels.forGradeScale(ShippedScaleFixtures.grundschule)
        val descriptors = kmk.map { Descriptor("r1", "all", it.key, it.name) } +
            Descriptor("r1", "one", kmk[0].key, "Top") +
            Descriptor("r1", "done", kmk[0].key, "Top") +
            Descriptor("r1", "done", grundschule[0].key, "Written before")

        val merge = DescriptorMapper.mergeMappedDescriptors(descriptors.toImmutableList(), kmk, grundschule)

        assertEquals(mapOf("all" to 10, "one" to 0), merge.joinedCounts)
    }

    /** Texts were written on Niedersachsen only; what the teacher typed and deleted on Grundschule is no text to restore. */
    @Test
    fun onlyBlankEntriesOnTheTarget_theCriterionGetsItsTextsAlsoWhenTheyWereClearedByHand() {
        val grundschule = Levels.forGradeScale(ShippedScaleFixtures.grundschule)
        val nds = Levels.forGradeScale(ShippedScaleFixtures.nds)
        val written = listOf(Descriptor("r1", "c1", "nds-1", "Top"), Descriptor("r1", "c1", "nds-6", "Low"))
        val restored = listOf(Descriptor("r1", "c2", "nds-1", "Copy"), Descriptor("r1", "c2", "grundschule-1", "Original"))
        val emptyBeside = Descriptor("r1", "c2", "grundschule-2", "")
        val cleared = listOf(Descriptor("r1", "c1", "grundschule-1", ""), Descriptor("r1", "c1", "grundschule-3", " "))
        // Not on the levels that are shown now, so nobody cleared it there.
        val blankElsewhere = Descriptor("r1", "c1", "nds-2", "")

        val merge = DescriptorMapper.mergeMappedDescriptors(
            (cleared + restored + emptyBeside + written + blankElsewhere).toImmutableList(),
            sourceLevels = nds,
            targetLevels = grundschule,
        )

        assertEquals(
            restored + emptyBeside + written + blankElsewhere +
                listOf(Descriptor("r1", "c1", "grundschule-1", "Top"), Descriptor("r1", "c1", "grundschule-6", "Low")),
            merge.descriptors,
        )
        assertEquals(mapOf("c1" to 0), merge.joinedCounts)
    }

    /** With entries on both sides only the ones that were left and that nobody edited are removed, per criterion. */
    @Test
    fun untouchedCopies_areComparedPerCriterion() {
        val grundschule = Levels.forGradeScale(ShippedScaleFixtures.grundschule)
        val nds = Levels.forGradeScale(ShippedScaleFixtures.nds)
        val originals = listOf("cleared", "added", "same").map { Descriptor("r1", it, "grundschule-1", "Top") } +
            Descriptor("r1", "same", "grundschule-2", "")
        val copies = listOf(
            Descriptor("r1", "cleared", "nds-1", ""),
            Descriptor("r1", "added", "nds-1", "Top"),
            Descriptor("r1", "added", "nds-2", "New"),
        )
        val same = Descriptor("r1", "same", "nds-1", "Top")

        val merge = DescriptorMapper.mergeMappedDescriptors((originals + copies + same).toImmutableList(), nds, grundschule)

        assertEquals(DescriptorMerge((originals + copies).toImmutableList(), persistentMapOf()), merge)
    }
}
