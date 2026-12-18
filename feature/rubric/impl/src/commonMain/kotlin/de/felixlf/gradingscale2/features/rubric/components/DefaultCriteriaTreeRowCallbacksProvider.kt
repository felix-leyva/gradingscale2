package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Stable
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList

@Stable
internal class DefaultCriteriaTreeRowCallbacksProvider(
    private val state: CriteriaTreeState,
    private val getDefaultSubName: () -> String,
    private val getCreateId: () -> String,
    private val onDeleteResult: (DeleteResult) -> Unit,
    private val getLatestCriteria: () -> PersistentList<Criterion>,
    private val getLatestVisibleRows: () -> ImmutableList<CriteriaTreeRow>,
    private val getLatestCallbacks: () -> CriteriaTreeCallbacks,
) : CriteriaTreeRowCallbacksProvider {

    override fun mainCallbacks(criterion: Criterion): MainCriterionRowCallbacks {
        val criterionId = criterion.id
        return MainCriterionRowCallbacks(
            onToggleExpand = { state.toggleExpanded(criterionId) },
            onNameChange = { updatedName -> renameMain(criterionId, updatedName) },
            onWeightClick = { openMainWeightEditor(criterionId) },
            onDeleteClick = { requestMainDelete(criterionId, criterion) },
            dragCallbacks = mainDragCallbacks(criterionId),
        )
    }

    override fun subCallbacks(
        parentId: String,
        criterion: Criterion,
    ): SubCriterionRowCallbacks {
        val subId = criterion.id
        return SubCriterionRowCallbacks(
            onNameChange = { updatedName -> renameSub(subId, updatedName) },
            onWeightClick = { openSubWeightEditor(subId) },
            onDeleteClick = { requestSubDelete(subId, parentId, criterion) },
            dragCallbacks = subDragCallbacks(subId),
        )
    }

    override fun onAddSubClick(parentId: String) {
        val current = getLatestCriteria()
        val mainIndex = current.indexOfFirst { it.id == parentId }
        if (mainIndex >= 0) {
            getLatestCallbacks().onCriteriaChange(
                CriteriaTreeOperations.addSubCriterion(
                    criteria = current,
                    mainIndex = mainIndex,
                    newId = getCreateId(),
                    defaultName = getDefaultSubName(),
                ),
            )
        }
    }

    private fun renameMain(
        criterionId: String,
        updatedName: String,
    ) {
        val current = getLatestCriteria()
        val index = current.indexOfFirst { it.id == criterionId }
        if (index >= 0) {
            getLatestCallbacks().onCriteriaChange(
                CriteriaTreeOperations.renameMainCriterion(current, index, updatedName),
            )
        }
    }

    private fun openMainWeightEditor(criterionId: String) {
        val index = getLatestCriteria().indexOfFirst { it.id == criterionId }
        if (index >= 0) {
            getLatestCallbacks().onWeightClick(
                WeightEditRequest.MainCriteria(criterionId = criterionId, focusedIndex = index),
            )
        }
    }

    private fun requestMainDelete(
        criterionId: String,
        fallbackCriterion: Criterion,
    ) {
        val targetCriterion = getLatestCriteria().firstOrNull { it.id == criterionId } ?: fallbackCriterion
        requestCriteriaDelete(
            target = CriterionDeleteTarget(criterion = targetCriterion),
            confirmDelete = getLatestCallbacks().confirmDelete,
            getLatestCriteria = getLatestCriteria,
            getLatestCollapsedIds = { state.effectiveCollapsedIds(getLatestCriteria()) },
            onDeleted = onDeleteResult,
        )
    }

    private fun renameSub(
        subId: String,
        updatedName: String,
    ) {
        val current = getLatestCriteria()
        val location = CriteriaTreeLookup.findSubLocation(current, subId) ?: return
        getLatestCallbacks().onCriteriaChange(
            CriteriaTreeOperations.renameSubCriterion(current, location.mainIndex, location.subIndex, updatedName),
        )
    }

    private fun openSubWeightEditor(subId: String) {
        val current = getLatestCriteria()
        val location = CriteriaTreeLookup.findSubLocation(current, subId) ?: return
        getLatestCallbacks().onWeightClick(
            WeightEditRequest.SubCriteria(
                parentCriterionId = current[location.mainIndex].id,
                parentIndex = location.mainIndex,
                focusedIndex = location.subIndex,
            ),
        )
    }

    private fun requestSubDelete(
        subId: String,
        fallbackParentId: String,
        fallbackCriterion: Criterion,
    ) {
        val current = getLatestCriteria()
        val location = CriteriaTreeLookup.findSubLocation(current, subId)
        val parentId = if (location != null) current[location.mainIndex].id else fallbackParentId
        val targetCriterion = if (location != null) {
            current[location.mainIndex].subCriteria[location.subIndex]
        } else {
            fallbackCriterion
        }
        requestCriteriaDelete(
            target = CriterionDeleteTarget(criterion = targetCriterion, parentCriterionId = parentId),
            confirmDelete = getLatestCallbacks().confirmDelete,
            getLatestCriteria = getLatestCriteria,
            getLatestCollapsedIds = { state.effectiveCollapsedIds(getLatestCriteria()) },
            onDeleted = onDeleteResult,
        )
    }

    private fun mainDragCallbacks(criterionId: String): CriteriaDragCallbacks = CriteriaDragCallbacks(
        onMoveUp = { moveMainBy(criterionId, delta = -1) },
        onMoveDown = { moveMainBy(criterionId, delta = 1) },
        onDragStart = {
            val index = getLatestCriteria().indexOfFirst { it.id == criterionId }
            if (index >= 0) {
                state.beginDrag(
                    rowKey = "main-$criterionId",
                    drag = ActiveCriteriaDrag.Main(mainIndex = index, criterionId = criterionId),
                )
            }
        },
        onDragDelta = ::handleDragDelta,
        onDragEnd = ::handleDragEnd,
        onDragCancel = { state.cancelDrag() },
    )

    private fun subDragCallbacks(subId: String): CriteriaDragCallbacks = CriteriaDragCallbacks(
        onMoveUp = { moveSubBy(subId, delta = -1) },
        onMoveDown = { moveSubBy(subId, delta = 1) },
        onDragStart = {
            val location = CriteriaTreeLookup.findSubLocation(getLatestCriteria(), subId) ?: return@CriteriaDragCallbacks
            state.beginDrag(
                rowKey = "sub-$subId",
                drag = ActiveCriteriaDrag.Sub(
                    mainIndex = location.mainIndex,
                    subIndex = location.subIndex,
                    criterionId = subId,
                ),
            )
        },
        onDragDelta = ::handleDragDelta,
        onDragEnd = ::handleDragEnd,
        onDragCancel = { state.cancelDrag() },
    )

    private fun moveMainBy(
        criterionId: String,
        delta: Int,
    ) {
        val current = getLatestCriteria()
        val index = current.indexOfFirst { it.id == criterionId }
        val targetIndex = index + delta
        if (index >= 0 && targetIndex in current.indices) {
            getLatestCallbacks().onCriteriaChange(
                CriteriaTreeOperations.moveMainCriterion(current, index, targetIndex),
            )
        }
    }

    private fun moveSubBy(
        subId: String,
        delta: Int,
    ) {
        val current = getLatestCriteria()
        val location = CriteriaTreeLookup.findSubLocation(current, subId) ?: return
        val targetSubIndex = location.subIndex + delta
        if (targetSubIndex in current[location.mainIndex].subCriteria.indices) {
            getLatestCallbacks().onCriteriaChange(
                CriteriaTreeOperations.moveSubCriterion(
                    criteria = current,
                    fromMainIndex = location.mainIndex,
                    fromSubIndex = location.subIndex,
                    toMainIndex = location.mainIndex,
                    toSubIndex = targetSubIndex,
                ),
            )
        }
    }

    private fun handleDragDelta(deltaY: Float) {
        state.updateDrag(
            deltaY = deltaY,
            visibleRows = getLatestVisibleRows(),
            criteria = getLatestCriteria(),
        )
    }

    private fun handleDragEnd() {
        state.finishDrag(getLatestCriteria())?.let(getLatestCallbacks().onCriteriaChange)
    }
}
