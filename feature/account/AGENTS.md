# feature/account — the teacher's account

## Map
- `api/` — the four entries `composeApp` places: sign-in window, title bar button, rail item, expired notice.
- `impl/` — UI models, screens and Koin module.

## Together
Sign-in screens (#103), with Google on Android and web (#102), on top of the `AccountService` port in `core:domain`. Linked into `composeApp` behind the release switch (#225): only its `AccountHost` may place the entries, and with the switch off, as in every release, nothing of this is drawn or created. The window promises "Sync your devices", so the switch must stay off until sync and account deletion work (#116, #120, #123). Sign-in must also be set up for the real project (#100). Google on iPhone is not built.
