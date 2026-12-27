package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.rubric.RubricMergeReport
import de.felixlf.gradingscale2.entities.sync.SyncItem

/** The result of [RubricRowMerge], with what the teacher is told about it. */
internal class CombinedRubric(val item: SyncItem.Rubric, val report: RubricMergeReport)
