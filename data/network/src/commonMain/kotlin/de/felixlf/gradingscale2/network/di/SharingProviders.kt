package de.felixlf.gradingscale2.network.di

import de.felixlf.gradingscale2.BuildBaseUrls
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.network.AuthTokenProvider
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.network.sharing.UnconfiguredSharedCatalog
import de.felixlf.gradingscale2.network.sharing.rtdbSharedCatalog

internal fun provideSharingAvailability(): SharingAvailability = sharingAvailabilityOf(BuildBaseUrls.SHARED_URL)

internal fun provideSharedCatalog(accounts: AccountService, anonymous: AuthTokenProvider): SharedCatalog =
    sharedCatalogOf(BuildBaseUrls.SHARED_URL, accounts, anonymous)

internal fun sharingAvailabilityOf(sharedUrl: String): SharingAvailability =
    SharingAvailability(isAvailable = sharedUrl.isNotBlank())

internal fun sharedCatalogOf(sharedUrl: String, accounts: AccountService, anonymous: AuthTokenProvider): SharedCatalog =
    if (sharingAvailabilityOf(sharedUrl).isAvailable) {
        rtdbSharedCatalog(sharedUrl.trim(), accounts, anonymous)
    } else {
        UnconfiguredSharedCatalog
    }
