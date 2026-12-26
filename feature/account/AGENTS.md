# feature/account — the teacher's account

## Map
- `impl/` — UI models of signing in and of the account button.

## Together
Sign-in screens (#103) on top of the `AccountService` port in `core:domain`. Not linked into `composeApp` yet: only the desktop binds `AccountService`, and sign-in is not set up for the real project (#100). No app module depends on it until then.
