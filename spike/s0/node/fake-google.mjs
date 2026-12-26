// Rehearsal only: the three Auth calls the real check makes, with unsigned tokens the emulator accepts,
// and what the CLI asks Google for before a data command or a deploy.
import { createServer } from 'node:http';
import { randomUUID } from 'node:crypto';
import { readFileSync, writeFileSync } from 'node:fs';
import { token } from '../../../firebase/test/support/emulator.mjs';

const port = Number(process.env.S0_AUTH_PORT ?? 9199);
const users = new Map();
// `database:get` drops `?ns=` for a local URL; the lookup right before it says which instance was meant.
let lookedUp = null;

// To rehearse a failing deploy: `<state>/fail-deploys` holds how many of the next uploads to refuse.
function mustFail() {
  const file = `${process.env.S0_STATE_DIR}/fail-deploys`;
  try {
    const left = Number(readFileSync(file, 'utf8'));
    if (left > 0) writeFileSync(file, String(left - 1));
    return left > 0;
  } catch {
    return false;
  }
}

const uidOf = (idToken) => JSON.parse(Buffer.from(idToken.split('.')[1], 'base64url').toString()).sub;

createServer(async (request, response) => {
  let body = '';
  for await (const chunk of request) body += chunk;
  const reply = (status, value) => {
    response.writeHead(status, { 'Content-Type': 'application/json' });
    response.end(JSON.stringify(value));
  };
  const path = new URL(request.url, 'http://localhost').pathname;
  // The CLI cannot deploy to the emulator itself: it appends the path behind the `?ns=` of the URL. The
  // rules are handed on from here, so the deploy that is rehearsed is the one the real run makes.
  const rules = /^\/\?ns=([a-z0-9-]+)\/\.settings\/rules\.json(\?dryRun=true)?$/.exec(request.url);
  if (rules && request.method === 'PUT') {
    const [, name, dryRun = ''] = rules;
    if (mustFail()) {
      console.log(`rules refused on purpose for ${name}`);
      return reply(500, { error: 'rehearsed failure' });
    }
    const answer = await fetch(`http://127.0.0.1:9000/.settings/rules.json?ns=${name}${dryRun.replace('?', '&')}`, {
      method: 'PUT',
      headers: { Authorization: 'Bearer owner' },
      body,
    });
    console.log(`rules ${dryRun ? 'checked' : 'deployed'} on ${name}: ${answer.status}`);
    return reply(answer.status, await answer.json());
  }
  const instance = /^\/v1beta\/projects\/([^/]+)\/locations\/[^/]+\/instances\/([^/]+)$/.exec(path);
  if (instance) {
    const [, project, name] = instance;
    lookedUp = name;
    return reply(200, {
      name: `projects/${project}/locations/us-central1/instances/${name}`,
      project,
      databaseUrl: `http://127.0.0.1:9000?ns=${name}`,
      type: 'USER_DATABASE',
      state: 'ACTIVE',
    });
  }
  if (path.endsWith('.json')) {
    const address = new URL(request.url, 'http://127.0.0.1:9000');
    if (!address.searchParams.has('ns')) address.searchParams.set('ns', lookedUp);
    const answer = await fetch(address, {
      method: request.method,
      headers: { Authorization: request.headers.authorization ?? '' },
      body: ['GET', 'HEAD'].includes(request.method) ? undefined : body,
    });
    response.writeHead(answer.status, { 'Content-Type': 'application/json' });
    return response.end(await answer.text());
  }
  if (path === '/oauth2/v3/token') return reply(200, { access_token: 'owner', expires_in: 3600, token_type: 'Bearer' });
  if (path.endsWith(':testIamPermissions')) return reply(200, { permissions: JSON.parse(body).permissions });
  if (/^\/v1\/projects\/[^/]+\/services\//.test(path)) return reply(200, { state: 'ENABLED' });
  const project = /^\/v1(beta1)?\/projects\/([^/:]+)$/.exec(path)?.[2];
  if (project) {
    return reply(200, { projectId: project, projectNumber: '1', resources: { realtimeDatabaseInstance: `${project}-default-rtdb` } });
  }
  if (path === '/users') return reply(200, [...users.values()].filter((user) => !user.deleted).length);
  if (path === '/v1/accounts:signUp') {
    const uid = `u${randomUUID().slice(0, 8)}`;
    const refreshToken = `refresh-${randomUUID()}`;
    users.set(refreshToken, { uid, deleted: false });
    return reply(200, { idToken: token(uid, 'anonymous'), refreshToken, localId: uid, expiresIn: '3600' });
  }
  if (path === '/v1/token') {
    const refreshToken = new URLSearchParams(body).get('refresh_token');
    const user = users.get(refreshToken);
    if (!user || user.deleted) return reply(400, { error: { message: 'USER_NOT_FOUND' } });
    return reply(200, { id_token: token(user.uid, 'anonymous'), refresh_token: refreshToken, user_id: user.uid, expires_in: '3600' });
  }
  if (path === '/v1/accounts:delete') {
    const uid = uidOf(JSON.parse(body).idToken);
    const user = [...users.values()].find((candidate) => candidate.uid === uid);
    if (!user || user.deleted) return reply(400, { error: { message: 'USER_NOT_FOUND' } });
    user.deleted = true;
    return reply(200, {});
  }
  console.log(`unknown: ${request.method} ${path}`);
  return reply(404, { error: { message: 'UNKNOWN' } });
}).listen(port, '127.0.0.1', () => console.log(`fake Auth and management API on 127.0.0.1:${port}`));
