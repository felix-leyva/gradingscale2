package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.rubric.DescriptorCell

/** Genuine one-shot impulses only; navigation is executed by the route via the entry callbacks. */
internal sealed interface CreateRubricUIEvent {
    data class FocusDescriptor(val cell: DescriptorCell) : CreateRubricUIEvent

    data class RubricSaved(val rubricId: String) : CreateRubricUIEvent

    data object Closed : CreateRubricUIEvent
}
