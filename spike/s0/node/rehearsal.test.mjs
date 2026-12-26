import assert from 'node:assert/strict';
import { createServer } from 'node:http';
import { test } from 'node:test';
import { checkShortExpiry, revokeSynthetically } from './rehearsal.mjs';

test('the short expiry is refused outside a rehearsal', () => {
  assert.throws(() => checkShortExpiry({ 'short-expiry': true, rehearse: false, agents: 'desktop,web,android' }), /rehearsal only/);
  assert.throws(() => checkShortExpiry({ 'short-expiry': true, rehearse: true, agents: '' }), /--agents/);
  checkShortExpiry({ 'short-expiry': true, rehearse: true, agents: 'web' });
  checkShortExpiry({ rehearse: false, agents: '' });
});

test('each listener gets a revocation for the stream it is on', async (t) => {
  const reports = [];
  const server = createServer(async (request, response) => {
    let body = '';
    for await (const chunk of request) body += chunk;
    reports.push({ path: request.url, ...JSON.parse(body) });
    response.end();
  });
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  t.after(() => server.close());
  await revokeSynthetically({ port: server.address().port, current: (platform) => (platform === 'web' ? 4 : 2) }, ['desktop', 'web']);
  assert.deepEqual(reports.map(({ path, platform, generation, what }) => [path, platform, generation, what]), [
    ['/report', 'desktop', 2, 'auth_revoked'],
    ['/report', 'web', 4, 'auth_revoked'],
  ]);
});
