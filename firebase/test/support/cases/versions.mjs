// One `now`, rev, seq, epoch and the burn (architecture 4.2).
import { acceptance, refusal } from '../runner.mjs';
import { NOW, batch, push, pushed, rowKey, upsert, userPath } from '../sync.mjs';

const fresh = () => [upsert(rowKey('classes'))];

const attempt = async (client, fault, body) => refusal(fault, await push(client, 'A', body));

export const versions = [
  {
    group: 'versions',
    name: 'every timestamp is the server time of the request',
    real: 'adapted',
    arrange: async (client) => ({ key: rowKey('classes'), body: await batch(client, 'A', []) }),
    refused: async (client, { key, body }) => {
      const literal = Date.now();
      const valid = { ...body, ...upsert(key) };
      return [
        await attempt(client, 'literal row updatedAt', { ...valid, [`rows/${key}/updatedAt`]: literal }),
        await attempt(client, 'literal lastWrite', { ...valid, 'meta/lastWrite': literal }),
        await attempt(client, 'literal ack at', { ...valid, 'meta/acks/d1/at': literal }),
      ];
    },
    control: async (client, { key, body }) => {
      const response = await push(client, 'A', { ...body, ...upsert(key) });
      const user = userPath(client, 'A');
      const [row, meta] = await Promise.all([client.peek(`${user}/rows/${key}`), client.peek(`${user}/meta`)]);
      const holds = row?.updatedAt === meta?.lastWrite && meta?.lastWrite === meta?.acks?.d1?.at;
      return [acceptance('row updatedAt, lastWrite and ack at are one value', response, { holds })];
    },
  },
  {
    group: 'versions',
    name: 'rev goes up by exactly one',
    real: 'adapted',
    arrange: async (client) => {
      const key = rowKey('classes');
      await pushed(client, 'A', [upsert(key)]);
      return { key };
    },
    refused: async (client, { key }) => [
      await attempt(client, 'stale rev (same)', await batch(client, 'A', [upsert(key, { rev: 1 })])),
      await attempt(client, 'rev skipped (+2)', await batch(client, 'A', [upsert(key, { rev: 3 })])),
    ],
    control: async (client, { key }) => [
      acceptance('rev +1', await push(client, 'A', await batch(client, 'A', [upsert(key, { rev: 2 })]))),
    ],
  },
  {
    group: 'versions',
    name: 'seq only goes up',
    real: 'adapted',
    arrange: async (client) => {
      await pushed(client, 'A', fresh());
      const body = await pushed(client, 'A', fresh());
      return { last: body['meta/acks/d1/seq'] };
    },
    refused: async (client, { last }) => [
      await attempt(client, 'a lower seq', await batch(client, 'A', fresh(), { seq: last - 1 })),
      await attempt(client, 'a repeated seq', await batch(client, 'A', fresh(), { seq: last })),
    ],
    control: async (client, { last }) => [
      acceptance('seq +1', await push(client, 'A', await batch(client, 'A', fresh(), { seq: last + 1 }))),
    ],
  },
  {
    group: 'versions',
    name: 'the ack carries the current epoch',
    real: 'adapted',
    arrange: (client) => pushed(client, 'A', fresh()),
    refused: async (client) => [await attempt(client, 'wrong epoch', await batch(client, 'A', fresh(), { epoch: 2 }))],
    control: async (client) => [acceptance('current epoch', await push(client, 'A', await batch(client, 'A', fresh())))],
  },
  {
    group: 'versions',
    name: 'a row never comes without its ack and the doorbell',
    real: 'adapted',
    arrange: async (client) => ({ body: await batch(client, 'A', fresh()) }),
    refused: async (client, { body }) => [
      await attempt(client, 'missing ack', Object.fromEntries(Object.entries(body).filter(([path]) => !path.startsWith('meta/acks/')))),
      await attempt(client, 'missing lastWrite', Object.fromEntries(Object.entries(body).filter(([path]) => path !== 'meta/lastWrite'))),
    ],
    control: async (client, { body }) => [acceptance('with both', await push(client, 'A', body))],
  },
  {
    group: 'versions',
    name: 'after a burn the late batch is refused and ack.batch names the burn',
    real: 'adapted',
    arrange: async (client) => {
      await pushed(client, 'A', fresh());
      const late = await batch(client, 'A', fresh());
      const name = `burn-${late['meta/acks/d1/batch']}`;
      const burn = await push(client, 'A', {
        'meta/acks/d1/seq': late['meta/acks/d1/seq'],
        'meta/acks/d1/batch': name,
        'meta/acks/d1/at': NOW,
      });
      return { late, name, burn };
    },
    refused: async (client, { late }) => [await attempt(client, 'the late copy', late)],
    control: async (client, { name, burn }) => {
      const ack = await client.peek(`${userPath(client, 'A')}/meta/acks/d1`);
      return [
        acceptance('the ack names the burn', burn, { holds: ack.batch === name }),
        acceptance('the rebuilt batch', await push(client, 'A', await batch(client, 'A', fresh()))),
      ];
    },
  },
  {
    group: 'versions',
    name: 'the doorbell and the ack take no other values',
    real: null,
    arrange: async (client) => ({ next: (await pushed(client, 'A', fresh()))['meta/acks/d1/seq'] + 1 }),
    refused: async (client, { next }) => [
      await attempt(client, 'a literal doorbell alone', { 'meta/lastWrite': 1 }),
      await attempt(client, 'a seq that is text', { 'meta/acks/d1/seq': `${next}`, 'meta/acks/d1/at': NOW }),
      await attempt(client, 'a text seq of a new device', { 'meta/acks/d7': { seq: '1', batch: 'b', at: NOW, epoch: 1 } }),
    ],
    control: async (client, { next }) => [
      acceptance('server time', await push(client, 'A', { 'meta/lastWrite': NOW })),
      acceptance('a number', await push(client, 'A', { 'meta/acks/d1/seq': next, 'meta/acks/d1/at': NOW })),
      acceptance('a new device', await push(client, 'A', { 'meta/acks/d7': { seq: 1, batch: 'b', at: NOW, epoch: 1 } })),
    ],
  },
  {
    group: 'versions',
    name: 'a row carries its envelope',
    real: null,
    arrange: async (client) => {
      await client.seed('/config/sync/minWriteSchema', null);
      return { key: rowKey('classes'), body: await batch(client, 'A', []) };
    },
    refused: async (client, { key, body }) => {
      const valid = { ...body, ...upsert(key) };
      const without = (field) => Object.fromEntries(Object.entries(valid).filter(([path]) => path !== `rows/${key}/${field}`));
      return [
        await attempt(client, 'no c', without('c')),
        await attempt(client, 'no s', without('s')),
        await attempt(client, 'an s that is text', { ...valid, [`rows/${key}/s`]: '1' }),
        await attempt(client, 's 0', { ...valid, [`rows/${key}/s`]: 0 }),
        await attempt(client, 's 1.5', { ...valid, [`rows/${key}/s`]: 1.5 }),
        await attempt(client, 'no by', without('by')),
        await attempt(client, 'no rev', without('rev')),
        await attempt(client, 'an unknown field', { ...valid, [`rows/${key}/later`]: 1 }),
      ];
    },
    control: async (client, { key, body }) => [
      acceptance('complete', await push(client, 'A', { ...body, ...upsert(key) })),
      acceptance('s 2', await push(client, 'A', await batch(client, 'A', [upsert(key, { rev: 2, s: 2 })]))),
    ],
  },
  {
    group: 'versions',
    name: 'a row needs the epoch, a burn and the doorbell do not',
    real: null,
    arrange: async (client) => {
      const { 'meta/epoch': epoch, 'meta/acks/d1/epoch': ackEpoch, ...body } = await batch(client, 'A', fresh());
      return { body };
    },
    refused: async (client, { body }) => [await attempt(client, 'a batch without an epoch', body)],
    control: async (client) => [
      acceptance('a burn', await push(client, 'A', { 'meta/acks/d1/seq': 1, 'meta/acks/d1/at': NOW })),
      acceptance('the doorbell', await push(client, 'A', { 'meta/lastWrite': NOW })),
      acceptance('a batch with the epoch', await push(client, 'A', await batch(client, 'A', fresh()))),
    ],
  },
  {
    group: 'versions',
    name: 'a burn also needs the ack time',
    real: 'adapted',
    arrange: async (client) => ({ next: (await pushed(client, 'A', fresh()))['meta/acks/d1/seq'] + 1 }),
    refused: async (client, { next }) => [await attempt(client, 'only a higher seq', { 'meta/acks/d1/seq': next })],
    control: async (client, { next }) => [
      acceptance('seq and at', await push(client, 'A', { 'meta/acks/d1/seq': next, 'meta/acks/d1/at': NOW })),
    ],
  },
  {
    group: 'versions',
    name: 'the ack and the doorbell cannot be deleted',
    real: 'adapted',
    arrange: async (client) => {
      await pushed(client, 'A', fresh());
      // A batch that never arrived and was burnt: with the ack gone it would be accepted after all.
      const late = await batch(client, 'A', fresh());
      await push(client, 'A', { 'meta/acks/d1/seq': late['meta/acks/d1/seq'], 'meta/acks/d1/at': NOW });
      return { late };
    },
    // Each path alone: in one batch the refusal of one would hide the other.
    refused: async (client, { late }) => [
      await attempt(client, 'the ack deleted', { 'meta/acks/d1': null }),
      await attempt(client, 'the doorbell deleted', { 'meta/lastWrite': null }),
      await attempt(client, 'the burnt batch', late),
    ],
    control: async (client) => [acceptance('the next batch', await push(client, 'A', await batch(client, 'A', fresh())))],
  },
];
