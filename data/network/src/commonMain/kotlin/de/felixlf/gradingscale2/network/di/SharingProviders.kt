package de.felixlf.gradingscale2.network.di

import de.felixlf.gradingscale2.BuildBaseUrls
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.network.AuthTokenProvider
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import de.felixlf.gradingscale2.entities.sharing.AccountShares
import de.felixlf.gradingscale2.entities.sharing.AnonymousShares
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.network.sharing.UnconfiguredAccountShares
import de.felixlf.gradingscale2.network.sharing.UnconfiguredAnonymousShares
import de.felixlf.gradingscale2.network.sharing.UnconfiguredSharedCatalog
import de.felixlf.gradingscale2.network.sharing.rtdbAccountShares
import de.felixlf.gradingscale2.network.sharing.rtdbAnonymousShares
import de.felixlf.gradingscale2.network.sharing.rtdbSharedCatalog

internal fun provideAccountFeatures(): AccountFeatures = AccountFeatures(isEnabled = BuildBaseUrls.ACCOUNT_FEATURES)

internal fun provideSharingAvailability(features: AccountFeatures): SharingAvailability =
    sharingAvailabilityOf(features, BuildBaseUrls.SHARED_URL)

internal fun provideSharedCatalog(
    features: AccountFeatures,
    accounts: AccountService,
    anonymous: AuthTokenProvider,
): SharedCatalog = sharedCatalogOf(features, BuildBaseUrls.SHARED_URL, accounts, anonymous)

internal fun provideAccountShares(features: AccountFeatures, accounts: AccountService): AccountShares =
    accountSharesOf(features, BuildBaseUrls.SHARED_URL, accounts)

internal fun provideAnonymousShares(
    features: AccountFeatures,
    accounts: AccountService,
    anonymous: AuthTokenProvider,
): AnonymousShares = anonymousSharesOf(features, BuildBaseUrls.SHARED_URL, accounts, anonymous)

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

internal fun accountSharesOf(features: AccountFeatures, sharedUrl: String, accounts: AccountService): AccountShares =
    if (sharingAvailabilityOf(features, sharedUrl).isAvailable) {
        rtdbAccountShares(sharedUrl.trim(), accounts)
    } else {
        UnconfiguredAccountShares
    }

internal fun anonymousSharesOf(
    features: AccountFeatures,
    sharedUrl: String,
    accounts: AccountService,
    anonymous: AuthTokenProvider,
): AnonymousShares =
    if (sharingAvailabilityOf(features, sharedUrl).isAvailable) {
        rtdbAnonymousShares(sharedUrl.trim(), accounts, anonymous)
    } else {
        UnconfiguredAnonymousShares
    }
