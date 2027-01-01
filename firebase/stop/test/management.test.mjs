import assert from 'node:assert/strict';
import { describe, test } from 'node:test';
import { databaseIn, managementClient } from '../management.mjs';
import { metadataToken } from '../metadataToken.mjs';
import { SECOND } from './support.mjs';

const API = 'https://firebasedatabase.googleapis.com/v1beta';
const TOKEN = 'demo-token';

/** Answers in turn; `requests` are what the server would have got. */
function fakeFetch(...answers) {
  const requests = [];
  const fetch = async (url, { signal, ...options }) => {
    assert.ok(signal instanceof AbortSignal, 'without a time limit');
    requests.push({ url, ...options });
    const { status = 200, body = {} } = answers.shift() ?? {};
    return new Response(typeof body === 'string' ? body : JSON.stringify(body), { status });
  };
  return { fetch, requests };
}

const clientOf = (fetch, options = {}) => managementClient({ fetch, token: async () => TOKEN, ...options });

describe('management API', () => {
  test('reads and switches one instance', async () => {
    const authorization = `Bearer ${TOKEN}`;
    const json = { authorization, 'content-type': 'application/json' };
    for (const [method, expected] of [
      ['get', { url: `${API}/${SECOND}`, method: 'GET', headers: { authorization } }],
      ['disable', { url: `${API}/${SECOND}:disable`, method: 'POST', headers: json, body: '{}' }],
      ['reenable', { url: `${API}/${SECOND}:reenable`, method: 'POST', headers: json, body: '{}' }],
    ]) {
      const { fetch, requests } = fakeFetch({ body: { state: 'ACTIVE' } });
      assert.deepEqual(await clientOf(fetch)[method](SECOND), { state: 'ACTIVE' });
      assert.deepEqual(requests, [expected]);
    }
  });

  test('sends the quota project only when there is one', async () => {
    const { fetch, requests } = fakeFetch();
    await clientOf(fetch, { quotaProject: 'demo-project' }).get(SECOND);
    await clientOf(fetch).get(SECOND);
    assert.deepEqual(requests.map(({ headers }) => headers['x-goog-user-project']), ['demo-project', undefined]);
    assert.equal(Object.hasOwn(requests[1].headers, 'x-goog-user-project'), false);
  });

  test('lists every region and every page', async () => {
    const { fetch, requests } = fakeFetch({ body: { instances: [{ name: 'a' }], nextPageToken: 'x&y' } }, { body: { instances: [{ name: 'b' }] } });
    assert.deepEqual(await clientOf(fetch).list('demo-project'), [{ name: 'a' }, { name: 'b' }]);
    const list = `${API}/projects/demo-project/locations/-/instances`;
    assert.deepEqual(requests.map(({ url }) => url), [list, `${list}?pageToken=x%26y`]);

    assert.deepEqual(await clientOf(fakeFetch().fetch).list('demo-project'), []);
  });

  test('every other answer is an error with status and body, without the token', async () => {
    for (const status of [400, 403, 404, 429, 500]) {
      for (const [method, argument] of [['get', SECOND], ['disable', SECOND], ['reenable', SECOND], ['list', 'demo-project']]) {
        const { fetch } = fakeFetch({ status, body: 'why it failed' });
        await assert.rejects(clientOf(fetch)[method](argument), (error) => {
          assert.match(error.message, new RegExp(`${status}.*why it failed`));
          assert.ok(!error.message.includes(TOKEN));
          return true;
        });
      }
    }
  });

  test('the database is the last part of a name', () => {
    assert.equal(databaseIn(SECOND), 'demo-x-test');
  });

  test('the token comes from the metadata server', async () => {
    const { fetch, requests } = fakeFetch({ body: { access_token: TOKEN, expires_in: 5 } });
    assert.equal(await metadataToken({ fetch }), TOKEN);
    assert.deepEqual(requests, [{
      url: 'http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/token',
      headers: { 'Metadata-Flavor': 'Google' },
    }]);
    await assert.rejects(metadataToken({ fetch: fakeFetch({ status: 503 }).fetch }), /503/);
  });
});
