// triggers.txt and the service together, with the real rules. The filters, region and roles of Eventarc are not here:
// only the trial of README.md proves them.
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { after, before, describe, test } from 'node:test';
import { setTimeout as delay } from 'node:timers/promises';
import { emulatorClient, loadRules } from '../../test/support/emulator.mjs';
import {
  allowPublish, codeOf, publication, published, removal, report, reportPerson, share, SHARED,
} from '../../test/support/sharing.mjs';
import { NOW } from '../../test/support/sync.mjs';
import { register, startEmulator } from './emulator.mjs';
import { fileOf, startServer, until } from './support.mjs';

const NAMESPACE = 'demo-gradingscale-report-mail';
/** More than the 1000 functions which one write may trigger. */
const MANY = 1500;
/** Events arrive a few milliseconds after the write; a line too many gets this long to show. */
const SETTLE_MS = 400;

const triggers = readFileSync(fileOf('triggers.txt'), 'utf8').trimEnd().split('\n').map((line) => {
  const [name, event, path] = line.split(' ');
  return { name, event, path };
});

describe('triggers', () => {
  const client = emulatorClient(NAMESPACE, 'demo');
  let server;
  let emulator;
  let control;
  let crowded;
  let reporters = 0;

  const accepted = async (request) => {
    const { status, body } = await request;
    assert.equal(status, 200, JSON.stringify(body));
  };
  const asOwner = (body) => accepted(client.send('PATCH', SHARED, { headers: { authorization: 'Bearer owner' }, body }));
  const lines = () => server.lines().length;
  const waiting = (role) => published(client, role, { anonymous: true });
  const stopSharing = (role, id) => accepted(share(client, role, removal(client.uid(role), id)));
  const publishAgain = async (role, id) => {
    await stopSharing(role, id);
    await published(client, role, { id });
  };

  /** What `takeDown` of ../../review/database.mjs sends. */
  const takeDown = (role, id) => asOwner({ ...removal(client.uid(role), id), [`reports/${id}`]: null, [`personReports/${id}`]: null });

  /** Waits until `setUp` has printed its lines, so that none of them counts for what follows. */
  async function afterSetUp(expected, setUp) {
    const start = lines();
    const result = await setUp();
    await until(`${expected} lines of the set-up`, () => lines() >= start + expected);
    await delay(SETTLE_MS);
    assert.equal(lines() - start, expected, 'lines of the set-up');
    return result;
  }

  /** Exactly one line for `action`. */
  const printsOne = (action) => afterSetUp(1, action);

  /** No line for `action`: the one of a report sent after it is the only one, which also shows that the way is open. */
  async function printsNone(action) {
    const start = lines();
    await action();
    await accepted(report(client, `Control${reporters += 1}`, control));
    await until('the line of the control report', () => lines() > start);
    await delay(SETTLE_MS);
    assert.equal(lines() - start, 1, 'lines of the action and the control report');
  }

  before(async () => {
    server = await startServer();
    emulator = await startEmulator(server.port);
    process.env.FIREBASE_DATABASE_EMULATOR_HOST = emulator.host;
    await loadRules(NAMESPACE);
    control = await published(client, 'ControlSharer');
    crowded = await published(client, 'CrowdedSharer');
    // Before the triggers exist: afterwards this one write would itself trigger too many.
    const reports = Array.from({ length: MANY }, (_, index) => [`demo-${index}`, { reason: 'other', at: NOW }]);
    await client.seed(`${SHARED}/reports/${crowded}`, Object.fromEntries(reports));
    for (const trigger of triggers) await register(emulator.host, NAMESPACE, trigger);
  });
  after(async () => {
    await emulator?.stop();
    await server?.stop();
  });

  test('a report', async () => {
    const id = await published(client, 'A');
    await printsOne(() => accepted(report(client, 'B', id)));
  });

  test('a report about the person', async () => {
    const id = await published(client, 'A');
    await printsOne(() => accepted(reportPerson(client, 'B', id, { by: codeOf(client, 'A') })));
  });

  test('a report by the same user after the share was published again', async () => {
    const id = await published(client, 'A');
    await afterSetUp(1, () => accepted(report(client, 'B', id)));
    await publishAgain('A', id);
    await printsOne(() => accepted(report(client, 'B', id)));
  });

  test('a report about the person by the same user after the share was published again', async () => {
    const id = await published(client, 'A');
    const send = () => accepted(reportPerson(client, 'B', id, { by: codeOf(client, 'A') }));
    await afterSetUp(1, send);
    await publishAgain('A', id);
    await printsOne(send);
  });

  test('a share without account, once although it is written in many places', async () => {
    const id = await printsOne(() => waiting('Guest'));
    assert.ok(await client.peek(`${SHARED}/pending/${id}`));
  });

  test('a share without account which is withdrawn at once', async () => {
    const id = await printsOne(async () => {
      const made = await waiting('Guest');
      await stopSharing('Guest', made);
      return made;
    });
    assert.equal(await client.peek(`${SHARED}/pending/${id}`), null);
  });

  test('nothing for a share with an account, nor when it is withdrawn', async () => {
    await printsNone(async () => stopSharing('A', await published(client, 'A')));
  });

  test('nothing when a waiting and reported share is withdrawn', async () => {
    const id = await afterSetUp(2, async () => {
      const made = await waiting('Guest');
      await accepted(report(client, 'B', made));
      return made;
    });
    await printsNone(() => stopSharing('Guest', id));
  });

  test('nothing for an approval', async () => {
    const id = await afterSetUp(1, () => waiting('Guest'));
    const { type, ...entry } = await client.peek(`${SHARED}/pending/${id}`);
    await printsNone(() => asOwner({
      [`index/${type}/${id}`]: entry, [`items/${id}/listed`]: true, [`pending/${id}`]: null, [`owners/${id}`]: client.uid('Guest'),
    }));
  });

  test('nothing for the dismissal of one report and of all', async () => {
    const id = await published(client, 'A');
    const by = codeOf(client, 'A');
    await afterSetUp(5, async () => {
      for (const role of ['B', 'C', 'D']) await accepted(report(client, role, id));
      for (const role of ['B', 'C']) await accepted(reportPerson(client, role, id, { by }));
    });
    const [b, c, d] = ['B', 'C', 'D'].map(client.uid);
    await printsNone(() => asOwner({ [`reports/${id}/${b}`]: null }));
    await printsNone(() => asOwner({
      [`reports/${id}/${c}`]: null, [`reports/${id}/${d}`]: null, [`personReports/${id}/${b}`]: null, [`personReports/${id}/${c}`]: null,
    }));
    assert.equal(await client.peek(`${SHARED}/reports/${id}`), null);
  });

  test('nothing for a takedown', async () => {
    const id = await afterSetUp(3, async () => {
      const made = await waiting('Guest');
      await accepted(report(client, 'B', made));
      await accepted(reportPerson(client, 'B', made, { by: codeOf(client, 'Guest') }));
      return made;
    });
    await printsNone(() => takeDown('Guest', id));
  });

  // With an event for deleted reports the database refuses this write, and the share could not be taken down.
  test('a takedown with more reports than one write may trigger functions', async () => {
    await printsNone(() => takeDown('CrowdedSharer', crowded));
    assert.equal(await client.peek(`${SHARED}/items/${crowded}`), null);
    assert.equal(await client.peek(`${SHARED}/reports/${crowded}`), null);
  });

  test('nothing for the time of the last publication, nor for synchronised data', async () => {
    await allowPublish(client, 'A');
    const { [`rate/${client.uid('A')}`]: rate } = await publication(client, 'A');
    await printsNone(async () => {
      await accepted(client.send('PUT', `${SHARED}/rate/${client.uid('A')}`, { token: client.token('A'), body: rate }));
      await client.seed(`/users/${client.uid('A')}/v1/demo`, { c: 'demo' });
    });
  });
});
