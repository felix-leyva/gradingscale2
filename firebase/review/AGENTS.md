# firebase/review/: the owner's review script

Node command line for shares that wait for review, reports and takedown (sharing 4). It uses the Admin SDK,
which **bypasses `../database.rules.json`**: the script keeps the server invariants itself. `README.md` is for
the person who runs it.

| Path | Content |
|---|---|
| `review.mjs` | Arguments, prompts, confirmation and the four commands |
| `database.mjs` | Target and key checks, queue, hold, approve, takedown |
| `show.mjs` | Database text made safe for a terminal |
| `test/` | `node:test` against the emulator, one group and namespace per file; shares are made with `../test/support/sharing.mjs` |

Run `npm ci` here, then the line at the end of `README.md`. CI runs it in `.github/workflows/rules.yml`.

## Rules for changing it

- **A new path under `/shared/v1` that belongs to an item goes into `takeDown`**, with a test.
- **The hold depends on the rules.** It moves `owners/{id}` to `!review!<uid>`, which freezes a share only while
  every client write to an item or its entries checks `owners/{id}` or `!data.exists()`. A rule that allows a
  write on another ground breaks approve.
- **`owners/{id}` and every other value are client-written text.** Print through `show.mjs`; build a path from a
  value only after checking that it is one key.
- **Never read `items` whole.** Anyone can fill it with payloads of 200,000 characters.
- **Every database operation goes through `answered()`**, so a run exits instead of writing late.
- The search entry is built from the item, never copied from `pending`, and without `nameKey`, `cityKey` or
  `subjectKey`: the app computes them.

## Dependencies

`firebase-admin` only, pinned, without optional packages or install scripts (`.npmrc`). The `overrides` in
`package.json` hold two `@firebase/database*` packages at versions that run on Node 22; newer ones require
Node 24. Remove the overrides when the script and CI move to Node 24.

## Never

No instance URL, instance name, key or token in this folder: the repository is public. Tests use the emulator
and `demo-` names only.
