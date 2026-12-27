package de.felixlf.gradingscale2.network.di

import de.felixlf.gradingscale2.BuildBaseUrls
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import de.felixlf.gradingscale2.entities.sync.transport.AccountDeletionServer
import de.felixlf.gradingscale2.network.sync.RtdbAccountDeletionServer
import de.felixlf.gradingscale2.network.sync.UnconfiguredAccountDeletionServer
import de.felixlf.gradingscale2.network.sync.syncHttpClient

internal fun provideAccountDeletionServer(features: AccountFeatures, accounts: AccountService): AccountDeletionServer =
    accountDeletionServerOf(features, BuildBaseUrls.SHARED_URL, accounts)

internal fun accountDeletionServerOf(features: AccountFeatures, sharedUrl: String, accounts: AccountService): AccountDeletionServer =
    if (features.isEnabled && sharedUrl.isNotBlank()) {
        RtdbAccountDeletionServer(syncHttpClient, sharedUrl.trim(), accounts)
    } else {
        UnconfiguredAccountDeletionServer
    }
