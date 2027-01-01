// The ack, the device entry and what may stand beside a value (architecture 6.1 and 6.4).
import { acceptance, refusal } from '../runner.mjs';
import { NOW, acceptedTerms, batch, contents, family, push, pushed, rowKey, tombstone, upsert, userPath } from '../sync.mjs';

const ack = (change = {}) => ({ seq: 1, batch: 'b', at: NOW, ...change });

const deviceEntry = (change = {}) => ({ name: 'Phone', kind: 'phone', lastSeen: NOW, ...change });

/** Each attempt as [what, node under `meta`, value], sent alone and for a device id of its own unless it names one. */
const metaCase = (name, node, value, faults, controls) => {
  const send = async (client, attempts, result) => {
    const results = [];
    for (const [i, [what, change, device = `d${i}`]] of attempts.entries()) {
      results.push(result(what, await push(client, 'A', { [`meta/${node}/${device}`]: value(change) })));
    }
    return results;
  };
  return {
    group: 'meta',
    name,
    real: null,
    refused: (client) => send(client, faults, refusal),
    control: (client) => send(client, controls, acceptance),
  };
};

const wrongIds = ['12', 'a!b', 'a b', 'ä', 'a'.repeat(129)].map((id) => [`the id ${id.slice(0, 9)} (${id.length})`, {}, id]);

const rightIds = ['1a', 'a1', '1-2', '_', 'a'.repeat(128), '3f2504e0-4f89-41d3-9a0c-0305e82c3301'].map((id) => [`the id ${id.slice(0, 9)} (${id.length})`, {}, id]);

const isObject = (value) => typeof value === 'object' && value !== null && !('.sv' in value);

/** Every copy of `value` in which one node, at any depth, carries `priority`, as [path of the node, copy]. */
function withPriority(value, priority, path = '') {
  if (!isObject(value)) return [[path, { '.value': value, '.priority': priority }]];
  const below = Object.entries(value).flatMap(([name, child]) =>
    withPriority(child, priority, `${path}/${name}`).map(([where, copy]) => [where, { ...value, [name]: copy }]),
  );
  return [[path, { ...value, '.priority': priority }], ...below];
}

/** A request whose paths are whole nodes, because a path that ends in `.priority` answers 400 in a `PATCH`. */
async function wholeNodes(client) {
  const { keys, parents } = family();
  const meta = await batch(client, 'A', []);
  const rows = Object.entries(keys).map(([collection, key]) => [
    `rows/${key}`,
    {
      c: collection,
      s: 1,
      rev: 1,
      updatedAt: NOW,
      by: 'd1',
      ...Object.fromEntries((parents[collection] ?? []).map((parent, i) => [`p${i + 1}`, parent])),
      v: {
        ...contents[collection],
        ...(collection === 'criterionGrades' ? { exactPercent: 0.5 } : {}),
        ...(collection === 'gradeScales' || collection === 'rubrics' ? { sourceShareId: 's' } : {}),
        later: 1,
      },
    },
  ]);
  const deleted = rowKey('students');
  return {
    'meta/lastWrite': NOW,
    'meta/epoch': 1,
    ...acceptedTerms(),
    'meta/acks/d1': ack({ seq: meta['meta/acks/d1/seq'], epoch: 1 }),
    'meta/devices/d1': deviceEntry({ later: 1 }),
    ...Object.fromEntries(rows),
    ...tombstone(deleted, { rev: 1 }),
  };
}

export const meta = [
  metaCase(
    'an ack is bounded',
    'acks',
    ack,
    [
      ...wrongIds,
      ['seq 0', { seq: 0 }],
      ['seq 1.5', { seq: 1.5 }],
      ['a batch of 129', { batch: 'b'.repeat(129) }],
      ['a batch that is a number', { batch: 1 }],
      ['an unknown field', { later: 1 }],
      ['no time', { at: undefined }],
    ],
    [...rightIds, ['a batch of 128', { batch: 'b'.repeat(128) }], ['no batch', { batch: undefined }]],
  ),
  metaCase(
    'a device entry is bounded and carries the server time',
    'devices',
    deviceEntry,
    [
      ...wrongIds,
      ['a name of 101', { name: 'n'.repeat(101) }],
      ['a name that is a number', { name: 1 }],
      ['a kind of 41', { kind: 'k'.repeat(41) }],
      ['a kind that is a number', { kind: 1 }],
      ['no lastSeen', { lastSeen: undefined }],
      ['an old lastSeen', { lastSeen: 1 }],
      ['an unknown text of 1001', { later: 'x'.repeat(1001) }],
      ['an unknown object', { later: { a: 1 } }],
    ],
    [
      ...rightIds,
      ['a name of 100', { name: 'n'.repeat(100) }],
      ['a kind of 40', { kind: 'k'.repeat(40) }],
      ['only lastSeen', { name: undefined, kind: undefined }],
      ['an unknown text of 1000', { later: 'x'.repeat(1000) }],
      ['an unknown number', { later: 1 }],
      ['an unknown boolean', { later: true }],
    ],
  ),
  {
    group: 'meta',
    name: 'a device entry is renamed with a new time and can be deleted',
    real: null,
    arrange: (client) => push(client, 'A', { 'meta/devices/d1': deviceEntry() }),
    refused: async (client) => {
      const entry = `${userPath(client, 'A')}/meta/devices/d1`;
      const attempt = async (fault, response) => refusal(fault, response, { intact: (await client.peek(entry))?.name === 'Phone' });
      return [
        await attempt('the name alone', await push(client, 'A', { 'meta/devices/d1/name': 'Tablet' })),
        await attempt('lastSeen removed', await push(client, 'A', { 'meta/devices/d1/lastSeen': null })),
        await attempt('renamed by another user', await client.send('PUT', entry, { token: client.token('B'), body: deviceEntry({ name: 'Mine' }) })),
        await attempt('deleted by another user', await client.send('DELETE', entry, { token: client.token('B') })),
        await attempt('deleted signed out', await client.send('DELETE', entry)),
      ];
    },
    control: async (client) => [
      acceptance('renamed', await push(client, 'A', { 'meta/devices/d1/name': 'Tablet', 'meta/devices/d1/lastSeen': NOW })),
      acceptance('deleted', await push(client, 'A', { 'meta/devices/d1': null }), {
        holds: (await client.peek(`${userPath(client, 'A')}/meta/devices`)) === null,
      }),
    ],
  },
  {
    group: 'meta',
    name: 'no field of an ack can be removed, except the batch',
    real: null,
    arrange: (client) => pushed(client, 'A', [upsert(rowKey('classes'))]),
    refused: async (client) => [
      refusal('seq alone', await push(client, 'A', { 'meta/acks/d1/seq': null })),
      refusal('seq with a new time', await push(client, 'A', { 'meta/acks/d1/seq': null, 'meta/acks/d1/at': NOW })),
      refusal('at', await push(client, 'A', { 'meta/acks/d1/seq': 2, 'meta/acks/d1/at': null })),
      refusal('epoch', await push(client, 'A', { 'meta/acks/d1/seq': 2, 'meta/acks/d1/at': NOW, 'meta/acks/d1/epoch': null })),
    ],
    control: async (client) => [
      acceptance('the batch', await push(client, 'A', { 'meta/acks/d1/seq': 2, 'meta/acks/d1/at': NOW, 'meta/acks/d1/batch': null })),
    ],
  },
  {
    group: 'meta',
    name: 'no node of a push takes a priority',
    real: null,
    refused: async (client) => {
      const body = await wholeNodes(client);
      const results = [];
      for (const [path, value] of Object.entries(body)) {
        for (const [where, copy] of withPriority(value, 1)) {
          results.push(refusal(`${path}${where}`, await push(client, 'A', { ...body, [path]: copy })));
        }
      }
      return results;
    },
    // The same form without a priority, so that the form itself is not what is refused.
    control: async (client) => {
      const body = await wholeNodes(client);
      const plain = Object.entries(body).map(([path, value]) => [path, isObject(value) ? value : { '.value': value }]);
      return [acceptance('the same nodes', await push(client, 'A', Object.fromEntries(plain)))];
    },
  },
  {
    group: 'meta',
    name: 'the deletion marker takes no priority',
    real: null,
    refused: async (client) => {
      const results = [];
      for (const [where, copy] of withPriority({ deleting: NOW }, 1)) results.push(refusal(`marker${where}`, await mark(client, copy)));
      return results;
    },
    control: async (client) => [acceptance('without', await mark(client, { deleting: { '.value': NOW } }))],
  },
];

function mark(client, body) {
  return client.send('PUT', `/accountState/${client.uid('A')}`, { token: client.token('A'), body });
}
