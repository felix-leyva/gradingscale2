# feature/account — the teacher's account

## Map
- `api/` — the eleven entries `composeApp` places: sign-in window, account panel (#121), ways to sign in (#104), delete window, "What sync changed" (#122), the mark on the gear, the row in the settings (#446), notice (deletion not finished, sign-in expired, app too old), sign-in announcement (#121), and for the first sync (#120) its window and the cards of a new device.
- `impl/` — UI models, screens and Koin module.

## Together
Sign-in screens (#103), with Google on Android and web (#102) and several ways to sign in to one account (#104), on top of the `AccountService` port in `core:domain`. Linked into `composeApp` behind the release switch (#225): only its `AccountHost` may place the entries, and with the switch off, as in 2.0 and in desktop and iOS releases, nothing of this is drawn or created. The Android and web release commands turn it on. The window promises "Sync your devices", so no release with the switch goes out before all of sync is there (#117, #121) and what follows is true. Sign-in must also be set up for the real project (#100). Google on iPhone is not built.

## Before a release has the switch on (#123)
- #138: shares published before signing in (anonymous session) are handed over to the account once the owner of the data is written, which needs #116. Until the hand-over has run, deleting the account does not see them.
- The sync engine (#115, #116, #117): no worker runs while `AccountDeletionDao.isDeletionPending(localData)`; a missing epoch is not a new epoch (the online copy may just have been deleted, and downloading the empty tree would remove local data); before it adopts data, #116 asks for the marker (`isAccountDeleting`) and `isDeletionPending`.
