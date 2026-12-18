package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.runtime.Immutable
import de.felixlf.gradingscale2.entities.models.rubric.Criterion

@Immutable
internal sealed interface CriteriaTreeRow {
    val key: String
    val mainIndex: Int

    @Immutable
    data class Main(
        override val mainIndex: Int,
        val totalMainCount: Int,
        val criterion: Criterion,
        val isExpanded: Boolean,
    ) : CriteriaTreeRow {
        override val key: String = "main-${criterion.id}"
    }

    @Immutable
    data class Sub(
        override val mainIndex: Int,
        val subIndex: Int,
        val totalSubCount: Int,
        val parentId: String,
        val criterion: Criterion,
    ) : CriteriaTreeRow {
        override val key: String = "sub-${criterion.id}"
    }

    @Immutable
    data class AddSub(
        override val mainIndex: Int,
        val parentId: String,
        val parentName: String,
        val hasSubCriteria: Boolean,
    ) : CriteriaTreeRow {
        override val key: String = "add-$parentId"
    }
}
