# Uploading the example rubrics

`exampleRubrics.v1.json` holds the example rubrics of the Import tab (#350). Only the owner uploads it, never an agent. The
app can be released before: until then it says that there are no examples yet, or that they could not be loaded.

Do all steps for development first, then again for production. In the commands, `<project>` is the id of the Firebase
project and `<database>` the name of the database instance. **Confirm the instance name in the Firebase console before each
command that writes.** Without `--instance` the default database is meant, so always give it.

Run everything in the root of the repository, signed in with `npx firebase-tools@15.11.0 login`.

## 1. Check the file

`ExampleRubricDataTest` has to pass (`./gradlew :composeApp:jvmTest --tests '*ExampleRubricDataTest'`; CI runs it too).

## 2. Save what is there now

```bash
npx firebase-tools@15.11.0 database:get /exampleRubrics --project <project> --instance <database> -o <backup file>
```

Keep the backup file outside the repository. It holds `null` when nothing was uploaded before.

### Compare it with the file (mandatory)

Other work changes this node too, and step 4 replaces it whole:

```bash
diff <(jq -S .v1 <backup file>) <(jq -S . firebase/catalogue/exampleRubrics.v1.json)
```

Only the changes you intend may show (with a backup that holds `null`: the whole file). **If the live node holds anything
that the file lacks, STOP** and bring it into the file first.

## 3. Rules

A signed-in session has to be allowed to read `/exampleRubrics`; nobody may write.

- **Development:** the database whose name ends in `-test`. Publish the rules of the repository with
  `node deployRules.mjs --env development` (see `../review/README.md`).
- **Production:** copy the present rules of the instance that serves the catalogue from the console into a file outside the
  repository. If they already let a signed-in session read `/exampleRubrics`, change nothing. Otherwise add only this to
  them, inside `"rules"`:

  ```json
  "exampleRubrics": { ".read": "auth != null" }
  ```

  **Never publish the `database.rules.json` of this repository to the default database.** It serves the released old app,
  which reads without signing in. Its own rules are: `/countriesAndGrades` and `/gradeScales` readable by everybody,
  `/exampleRubrics` by signed-in sessions, no write. `deployRules.mjs` refuses that database; a raw `firebase deploy` and
  the console do not.

## 4. Data

```bash
npx firebase-tools@15.11.0 database:set /exampleRubrics/v1 firebase/catalogue/exampleRubrics.v1.json \
  --project <project> --instance <database>
```

This replaces the node `/exampleRubrics/v1` and nothing else. Look at the path and the instance in the question of the
command before you confirm it.

**Once the app reads the database in `europe-west1`:** upload to the default database first, because released versions read
it. Then copy from there and compare, with the addresses of `../review/README.md` ("Copy the public catalogue"):
`node catalogue.mjs copy --env production`, then `node catalogue.mjs compare --env production`.

**Grade scales** (`/countriesAndGrades`, `/gradeScales`) are not in this file. Change them entry by entry, starting from a
fresh backup, never with a `set` of a whole node.

## 5. Check

In the app, open Import, then "Rubrics": all five examples have to show in English, German and Spanish, and one has to open
and import. Import, then "Grade scales" has to work as before.

## Undo

Set the backup again:

```bash
npx firebase-tools@15.11.0 database:set /exampleRubrics <backup file> --project <project> --instance <database>
```

If the backup is `null`, remove the node instead:

```bash
npx firebase-tools@15.11.0 database:remove /exampleRubrics --project <project> --instance <database>
```
