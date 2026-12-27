# feature/account — the teacher's account

## Map
- `api/` — the four entries `composeApp` will place: sign-in window, title bar button, rail item, expired notice.
- `impl/` — UI models, screens and Koin module.

## Together
Sign-in screens (#103), with Google on Android and web (#102), on top of the `AccountService` port in `core:domain`. Not linked into `composeApp` yet: the window promises "Sync your devices", so it appears together with the first working sync, sign-out and account deletion (#116, #120, #121, #123). Until then no app module depends on it. Sign-in must also be set up for the real project (#100). Google on iPhone is not built.
