/**
 * Each refusal with its control, defined once, so no refusal passes because the request was broken for
 * another reason.
 *
 * A case is { group, name, real, arrange(client), refused(client, context), control(client, context) }.
 * `real` records how spike S0 also ran the case on a real instance: under the rules as committed
 * ('unmodified') or with the anonymous clause replaced by `true` ('adapted'); null means emulator only.
 * Nothing here reads it. The users were shared between cases there, so the order of `cases` mattered.
 */
import { identity } from './cases/identity.mjs';
import { atomicity } from './cases/atomicity.mjs';
import { versions } from './cases/versions.mjs';
import { schema } from './cases/schema.mjs';
import { parents } from './cases/parents.mjs';
import { deletion } from './cases/deletion.mjs';
import { keys } from './cases/keys.mjs';
import { content } from './cases/content.mjs';
import { meta } from './cases/meta.mjs';
import { studentTerms } from './cases/studentTerms.mjs';
import { publish } from './cases/publish.mjs';
import { limits } from './cases/limits.mjs';
import { ownership } from './cases/ownership.mjs';
import { switches } from './cases/switches.mjs';
import { foreign } from './cases/foreign.mjs';
import { shape } from './cases/shape.mjs';
import { bypass } from './cases/bypass.mjs';
import { entries } from './cases/entries.mjs';
import { queries } from './cases/queries.mjs';
import { catalogue } from './cases/catalogue.mjs';
import { exampleRubrics } from './cases/exampleRubrics.mjs';
import { bannedCases } from './cases/banned.mjs';
import { maintenance } from './cases/maintenance.mjs';
import { sharer } from './cases/sharer.mjs';
import { terms } from './cases/terms.mjs';
import { personReports } from './cases/personReports.mjs';

export const cases = [
  ...identity,
  ...atomicity,
  ...versions,
  ...schema,
  ...parents,
  ...deletion,
  ...keys,
  ...content,
  ...meta,
  ...studentTerms,
  ...publish,
  ...limits,
  ...ownership,
  ...switches,
  ...foreign,
  ...shape,
  ...bypass,
  ...entries,
  ...queries,
  ...catalogue,
  ...exampleRubrics,
  ...bannedCases,
  ...maintenance,
  ...sharer,
  ...terms,
  ...personReports,
];
