import assert from 'node:assert/strict';
import { once } from 'node:events';
import { connect } from 'node:net';
import { after, before, beforeEach, describe, test } from 'node:test';
import { startServer, until } from './support.mjs';

const LINE = '{"signal":"shared-content-to-review"}\n';
const UID = 'demo-uid-of-a-teacher';
const REPORT = JSON.stringify({ data: null, delta: { reason: 'demo text which names a pupil', at: 1 } });

describe('service', () => {
  let server;
  before(async () => { server = await startServer(); });
  beforeEach(() => { server.output.stdout = ''; });
  after(() => server.stop());

  const post = (body, path = '') => fetch(`${server.url}${path}`, {
    method: 'POST',
    headers: { 'content-type': 'application/json', 'ce-subject': `refs/shared/v1/reports/demo-share/${UID}`, 'ce-ref': `shared/v1/reports/demo-share/${UID}` },
    body,
  });

  /** The whole output, not a search for the uid: anything more than the fixed line is too much. */
  async function printed(expected) {
    await until('the line', () => server.output.stdout.length >= expected.length);
    assert.deepEqual(server.output, { stdout: expected, stderr: '' });
  }

  test('an event prints the fixed line and nothing of its body, headers or path', async () => {
    assert.equal((await post(REPORT, `reports/demo-share/${UID}?reporter=${UID}`)).status, 204);
    await printed(LINE);
  });

  test('an empty, a broken and a large body are answered the same', async () => {
    for (const body of ['', '{"data":', 'x'.repeat(1024 * 1024)]) {
      server.output.stdout = '';
      assert.equal((await post(body)).status, 204);
      await printed(LINE);
    }
  });

  test('a body which is cut off does not end the service', async () => {
    const socket = connect(server.port, '127.0.0.1');
    socket.on('error', () => {});
    await once(socket, 'connect');
    socket.write('POST / HTTP/1.1\r\nHost: demo\r\nContent-Length: 1000\r\n\r\n{"da');
    await until('the line', () => server.output.stdout !== '');
    socket.destroy();
    assert.equal((await post(REPORT)).status, 204);
    await printed(LINE + LINE);
  });

  test('two events print two lines', async () => {
    assert.deepEqual((await Promise.all([post(REPORT), post(REPORT)])).map(({ status }) => status), [204, 204]);
    await printed(LINE + LINE);
  });

  test('anything but an event is refused without a line', async () => {
    for (const method of ['GET', 'PUT', 'DELETE']) assert.equal((await fetch(server.url, { method })).status, 405, method);
    // The line of a later event shows that the earlier ones had none.
    await post(REPORT);
    await printed(LINE);
  });

  test('ends by itself when Cloud Run asks for it', async () => {
    const other = await startServer();
    assert.equal(await other.stop(), 0);
  });
});
