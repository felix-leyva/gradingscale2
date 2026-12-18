package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Stable
import de.felixlf.gradingscale2.entities.models.rubric.Criterion

@Stable
internal interface CriteriaTreeRowCallbacksProvider {
    fun mainCallbacks(criterion: Criterion): MainCriterionRowCallbacks

    fun subCallbacks(
        parentId: String,
        criterion: Criterion,
    ): SubCriterionRowCallbacks

    fun onAddSubClick(parentId: String)

    companion object {
        private val NoOpDrag = CriteriaDragCallbacks({}, {}, {}, {}, {}, {})
        private val NoOpMain = MainCriterionRowCallbacks({}, {}, {}, {}, NoOpDrag)
        private val NoOpSub = SubCriterionRowCallbacks({}, {}, {}, NoOpDrag)

        val NoOp: CriteriaTreeRowCallbacksProvider = object : CriteriaTreeRowCallbacksProvider {
            override fun mainCallbacks(criterion: Criterion): MainCriterionRowCallbacks = NoOpMain

            override fun subCallbacks(
                parentId: String,
                criterion: Criterion,
            ): SubCriterionRowCallbacks = NoOpSub

            override fun onAddSubClick(parentId: String) = Unit
        }
    }
}
