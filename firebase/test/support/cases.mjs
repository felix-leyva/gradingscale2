/**
 * Each refusal with its control, defined once, so the real server is asked exactly what CI asks
 * and no refusal passes because the request was broken for another reason.
 *
 * A case is { group, name, real, arrange(client), refused(client, context), control(client, context) }.
 * `real` names the rules the real server must run for it ('unmodified' or 'adapted', where the
 * anonymous clause is true), or is null when it runs on the emulator only. The order matters on the
 * real server, where the users are shared: `epoch` can be written once per user.
 */
import { identity } from './cases/identity.mjs';
import { atomicity } from './cases/atomicity.mjs';
import { versions } from './cases/versions.mjs';
import { schema } from './cases/schema.mjs';
import { parents } from './cases/parents.mjs';
import { deletion } from './cases/deletion.mjs';
import { keys } from './cases/keys.mjs';
import { publish } from './cases/publish.mjs';
import { limits } from './cases/limits.mjs';
import { ownership } from './cases/ownership.mjs';
import { switches } from './cases/switches.mjs';
import { foreign } from './cases/foreign.mjs';
import { shape } from './cases/shape.mjs';
import { bypass } from './cases/bypass.mjs';

export const cases = [
  ...identity,
  ...atomicity,
  ...versions,
  ...schema,
  ...parents,
  ...deletion,
  ...keys,
  ...publish,
  ...limits,
  ...ownership,
  ...switches,
  ...foreign,
  ...shape,
  ...bypass,
];
