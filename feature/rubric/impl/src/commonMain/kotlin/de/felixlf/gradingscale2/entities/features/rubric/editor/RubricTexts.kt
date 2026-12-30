package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.DescriptorCell

internal fun Descriptor.cell(): DescriptorCell = DescriptorCell(criterionId, levelKey)

internal fun Rubric.textsByCell(): Map<DescriptorCell, String> = descriptors.associate { it.cell() to it.text }
