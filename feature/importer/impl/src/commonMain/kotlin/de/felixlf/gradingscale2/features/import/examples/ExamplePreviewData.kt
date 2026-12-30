package de.felixlf.gradingscale2.features.import.examples

import de.felixlf.gradingscale2.entities.examples.ExampleRubric
import kotlinx.collections.immutable.persistentListOf

/** Two of the real examples, shortened. For previews, renders and tests of the screen only. */
internal object ExamplePreviewData {
    private val levels = persistentListOf(
        ExampleRubric.Level("Excellent", 85),
        ExampleRubric.Level("Good", 65),
        ExampleRubric.Level("Basic", 45),
        ExampleRubric.Level("Not yet", 0),
    )

    val oralPresentation = ExampleRubric(
        order = 1,
        name = "Oral presentation",
        levels = levels,
        criteria = persistentListOf(
            ExampleRubric.Criterion(
                name = "Content and accuracy",
                weight = 60,
                texts = persistentListOf(
                    "Correct, complete and well chosen; explains how things connect",
                    "Correct and sufficient, with small gaps",
                    "Main ideas, with errors or little depth",
                    "Serious errors or off topic",
                ),
            ),
            ExampleRubric.Criterion(
                name = "Contact with the audience",
                weight = 40,
                texts = persistentListOf(
                    "Looks at the audience, keeps their attention and reacts",
                    "Often looks at the audience",
                    "Seldom looks at the audience",
                    "Does not address the audience",
                ),
            ),
        ),
    )

    val examples = persistentListOf(oralPresentation, oralPresentation.copy(order = 2, name = "Argumentative text"))
}
