package de.felixlf.gradingscale2.entities.features.account.setup

/** How far an answer is. Until it is [Sent], a closed window means "cancel"; afterwards nothing takes it back. */
internal enum class AnswerStage { None, LeavingScreens, Sent }
