package de.felixlf.gradingscale2.features.rubric.components.levels

/**
 * Short badge text for a grade (OQ-2): the leading token of its name, so "15 (1+)" → "15" and
 * "10 - IV (Sobresaliente)" → "10". On every shipped scale this is at most 3 characters, so the 32 dp circle never
 * clips; the full name stays next to the badge.
 */
internal fun gradeBadgeText(gradeName: String): String = gradeName.trim().substringBefore(' ')
