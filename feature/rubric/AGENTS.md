# feature/rubric — rubrics, evaluations, grading

## Map
- `api/` — routes and screen entries: the contract for `composeApp`.
- `impl/` — all screens and logic of rubrics, evaluations and grading (the largest module).

## Together
Only `composeApp` uses them. It also passes in the windows of `classes`, so the two features do not depend on each other.
