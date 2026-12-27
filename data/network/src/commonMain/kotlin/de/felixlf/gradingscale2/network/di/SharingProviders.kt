package de.felixlf.gradingscale2.network.di

import de.felixlf.gradingscale2.BuildBaseUrls
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.network.AuthTokenProvider
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.network.sharing.UnconfiguredSharedCatalog
import de.felixlf.gradingscale2.network.sharing.rtdbSharedCatalog

internal fun provideAccountFeatures(): AccountFeatures = AccountFeatures(isEnabled = BuildBaseUrls.ACCOUNT_FEATURES)

internal fun provideSharingAvailability(features: AccountFeatures): SharingAvailability =
    sharingAvailabilityOf(features, BuildBaseUrls.SHARED_URL)

internal fun provideSharedCatalog(
    features: AccountFeatures,
    accounts: AccountService,
    anonymous: AuthTokenProvider,
): SharedCatalog = sharedCatalogOf(features, BuildBaseUrls.SHARED_URL, accounts, anonymous)

internal fun sharingAvailabilityOf(features: AccountFeatures, sharedUrl: String): SharingAvailability =
    SharingAvailability(isAvailable = features.isEnabled && sharedUrl.isNotBlank())

internal fun sharedCatalogOf(
    features: AccountFeatures,
    sharedUrl: String,
    accounts: AccountService,
    anonymous: AuthTokenProvider,
): SharedCatalog =
    if (sharingAvailabilityOf(features, sharedUrl).isAvailable) {
        rtdbSharedCatalog(sharedUrl.trim(), accounts, anonymous)
    } else {
        UnconfiguredSharedCatalog
    }
