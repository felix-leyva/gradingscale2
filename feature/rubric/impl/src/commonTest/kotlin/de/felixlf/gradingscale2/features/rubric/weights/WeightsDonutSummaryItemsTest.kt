package de.felixlf.gradingscale2.features.rubric.weights

import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightCriterionItem
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WeightsDonutSummaryItemsTest {

    @Test
    fun summaryItems_keepRowOrder_whenWeightsUnsorted() {
        val items = persistentListOf(
            item(id = "grammar", name = "Grammar", weightPercent = 40),
            item(id = "vocab", name = "Vocabulary", weightPercent = 30),
            item(id = "exec", name = "Execution", weightPercent = 30, isLocked = true),
        )

        val summary = weightsDonutSummaryItems(items)

        assertEquals(
            listOf(
                WeightsDonutSummaryItem(name = "Grammar", isNameMissing = false, weightPercent = 40, isLocked = false),
                WeightsDonutSummaryItem(name = "Vocabulary", isNameMissing = false, weightPercent = 30, isLocked = false),
                WeightsDonutSummaryItem(name = "Execution", isNameMissing = false, weightPercent = 30, isLocked = true),
            ),
            summary,
        )
    }

    @Test
    fun summaryItems_flagBlankAndWhitespaceNames_withoutReplacingThem() {
        val items = persistentListOf(
            item(id = "named", name = "Named", weightPercent = 34),
            item(id = "empty", name = "", weightPercent = 33),
            item(id = "spaces", name = "   ", weightPercent = 33),
        )

        val summary = weightsDonutSummaryItems(items)

        assertEquals(listOf(false, true, true), summary.map { it.isNameMissing })
        assertEquals(listOf("Named", "", "   "), summary.map { it.name })
    }

    @Test
    fun summaryItems_carryLockState_andBoundaryPercents() {
        val lockedDistractor = item(id = "locked", name = "Locked", weightPercent = 0, isLocked = true)
        val unlockedTarget = item(id = "target", name = "Target", weightPercent = 100, isLocked = false)

        val summary = weightsDonutSummaryItems(persistentListOf(lockedDistractor, unlockedTarget))

        assertEquals(WeightsDonutSummaryItem(name = "Locked", isNameMissing = false, weightPercent = 0, isLocked = true), summary[0])
        assertEquals(WeightsDonutSummaryItem(name = "Target", isNameMissing = false, weightPercent = 100, isLocked = false), summary[1])
    }

    @Test
    fun summaryItems_emptyList_returnsEmpty() {
        assertTrue(weightsDonutSummaryItems(persistentListOf()).isEmpty())

        val single = weightsDonutSummaryItems(persistentListOf(item(id = "sole", name = "Sole", weightPercent = 100)))
        assertEquals(listOf(WeightsDonutSummaryItem(name = "Sole", isNameMissing = false, weightPercent = 100, isLocked = false)), single)
    }

    private fun item(
        id: String,
        name: String,
        weightPercent: Int,
        isLocked: Boolean = false,
    ): WeightCriterionItem = WeightCriterionItem(
        id = id,
        name = name,
        weightPercent = weightPercent,
        weightFraction = weightPercent / 100.0,
        fieldText = weightPercent.toString(),
        isLocked = isLocked,
        canChange = !isLocked,
        isSoleUnlocked = false,
        showSoleUnlockedNote = false,
        canToggleLock = true,
        maxAllowedPercent = 100,
        lockedOthersPercent = 0,
        isFocused = false,
        feedback = null,
    )
}
