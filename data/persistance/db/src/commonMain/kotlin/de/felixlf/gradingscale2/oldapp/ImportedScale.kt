package de.felixlf.gradingscale2.oldapp

import kotlinx.collections.immutable.ImmutableList

internal data class ImportedScale(val id: String, val name: String, val grades: ImmutableList<OldGrade>)
