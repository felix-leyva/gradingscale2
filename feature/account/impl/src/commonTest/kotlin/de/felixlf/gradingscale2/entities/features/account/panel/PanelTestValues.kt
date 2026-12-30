package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.usecases.account.SignOutProblem
import kotlinx.collections.immutable.persistentListOf

internal val rowKey = RowKey(SyncCollectionType.Classes, persistentListOf("k"))

internal val notSignedOut: SignOutProblem = SignOutProblem.NotSignedOut(AccountError.Unexpected("sign_out"))
