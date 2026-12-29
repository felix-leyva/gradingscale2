package de.felixlf.gradingscale2.sync.setup

import kotlinx.collections.immutable.ImmutableMap

/** The rubrics of scale [fromId] move to [toId]; [gradeIds] are the level keys of "one per grade" rubrics, old to new. */
internal class ScaleMove(val fromId: String, val toId: String, val gradeIds: ImmutableMap<String, String>)
