// The sharer code: one per user, claimed once, retired with the account (sharing-moderation.md).
import { acceptance, refusal } from '../runner.mjs';
import { SHARED, allowPublish, claim, codeOf, markDeleted, newShareId, publication, published, removal, retirement, share } from '../sharing.mjs';

const without = (body, ...paths) => Object.fromEntries(Object.entries(body).filter(([path]) => !paths.includes(path)));

/** A publish of `role` under a new id, changed by `change` before it goes. */
const send = async (client, role, options = {}, change = (body) => body) => {
  await allowPublish(client, role);
  return share(client, role, change(await publication(client, role, options)), options.session);
};

const read = (client, role, path) => client.send('GET', `${SHARED}/${path}`, { token: client.token(role) });

const stored = (client, path) => client.peek(`${SHARED}/${path}`);

export const sharer = [
  {
    group: 'sharer',
    name: 'the first publish claims a code, the later ones use it',
    real: null,
    refused: async (client) => {
      const [uid, code] = [client.uid('A'), codeOf(client, 'A')];
      return [
        refusal('no claim', await send(client, 'A', {}, (body) => without(body, `publishers/${uid}`, `publisherUids/${code}`))),
        refusal('half a claim: no uid of the code', await send(client, 'A', {}, (body) => without(body, `publisherUids/${code}`))),
        refusal('half a claim: no code of the uid', await send(client, 'A', {}, (body) => without(body, `publishers/${uid}`))),
        refusal('an item under another code than the claimed one', await send(client, 'A', { by: newShareId() })),
        // Both sides of the comparison are missing here, so only the required field refuses it.
        refusal('neither a claim nor a code', await send(client, 'A', { meta: { by: undefined }, searchable: false }, (body) => without(body, `publishers/${uid}`, `publisherUids/${code}`))),
      ];
    },
    control: async (client) => {
      const [uid, code] = [client.uid('A'), codeOf(client, 'A')];
      const first = await send(client, 'A');
      const holds = (await stored(client, `publishers/${uid}`)) === code && (await stored(client, `publisherUids/${code}`)) === uid;
      return [
        acceptance('with the claim', first, { holds }),
        acceptance('again with the same code', await send(client, 'A')),
        acceptance('an anonymous session, with a code of its own', await send(client, 'B', { session: 'anonymous' })),
      ];
    },
  },
  {
    group: 'sharer',
    name: 'nobody publishes under the code of another user',
    real: null,
    arrange: async (client) => {
      await published(client, 'A');
      await published(client, 'B');
    },
    refused: async (client) => {
      const [mine, theirs] = [client.uid('B'), codeOf(client, 'A')];
      return [
        refusal('in the item', await send(client, 'B', { by: theirs })),
        refusal('by a user without a code', await send(client, 'C', { by: theirs })),
        refusal('claimed too', await send(client, 'C', { by: theirs }, (body) => ({
          ...without(body, `publisherUids/${codeOf(client, 'C')}`), ...claim(client.uid('C'), theirs),
        }))),
        refusal('the taken code alone', await share(client, 'C', { [`publishers/${client.uid('C')}`]: theirs })),
        refusal('the code pointed at oneself', await share(client, 'C', { [`publisherUids/${theirs}`]: client.uid('C') })),
        refusal('instead of the own one', await share(client, 'B', { [`publishers/${mine}`]: theirs })),
      ];
    },
    control: async (client) => [acceptance('under the own code', await send(client, 'B')), acceptance('a first code', await send(client, 'C'))],
  },
  {
    group: 'sharer',
    name: 'a user has one code, which never changes',
    real: null,
    arrange: async (client) => {
      await published(client, 'A');
      await published(client, 'B');
    },
    refused: async (client) => {
      const [uid, code, second] = [client.uid('A'), codeOf(client, 'A'), newShareId()];
      return [
        refusal('a second code', await share(client, 'A', claim(uid, second))),
        refusal('a second code beside the first', await share(client, 'A', { [`publisherUids/${second}`]: uid })),
        refusal('the code given to another user', await share(client, 'A', { [`publisherUids/${code}`]: client.uid('C') })),
        refusal('for another user', await share(client, 'A', claim(client.uid('C'), second))),
        refusal('the own code for another user', await share(client, 'A', { [`publishers/${client.uid('C')}`]: code })),
        refusal('the uid of the code only', await share(client, 'A', { [`publisherUids/${second}`]: client.uid('C') })),
        refusal('both removed', await share(client, 'A', { [`publishers/${uid}`]: null, [`publisherUids/${code}`]: null })),
      ];
    },
    control: async (client) => [acceptance('a first code, without an item', await share(client, 'C', claim(client.uid('C'), codeOf(client, 'C'))))],
  },
  {
    group: 'sharer',
    name: 'a code is 22 characters of base64url',
    real: null,
    refused: async (client) => {
      const results = [];
      for (const [fault, code] of [
        ['21 characters', newShareId().slice(1)],
        ['23 characters', `${newShareId()}x`],
        ['a character outside base64url', `${newShareId().slice(1)}!`],
      ]) results.push(refusal(fault, await share(client, 'A', claim(client.uid('A'), code))));
      // Set by hand, since no client can claim it: the item refuses it for itself.
      await client.seed(`${SHARED}/publishers/${client.uid('B')}`, 'short');
      results.push(refusal('in an item', await send(client, 'B', { by: 'short' })));
      return results;
    },
    control: async (client) => [acceptance('22 with - and _', await share(client, 'A', claim(client.uid('A'), `${newShareId().slice(2)}-_`)))],
  },
  {
    group: 'sharer',
    name: 'only its user reads which code is theirs',
    real: null,
    arrange: async (client) => ({ id: await published(client, 'A') }),
    refused: async (client) => [
      refusal('read by another user', await read(client, 'B', `publishers/${client.uid('A')}`)),
      refusal('all of them', await read(client, 'A', 'publishers')),
      refusal('the uid behind the own code', await read(client, 'A', `publisherUids/${codeOf(client, 'A')}`)),
      refusal('every uid', await read(client, 'A', 'publisherUids')),
      refusal('without a token', await client.send('GET', `${SHARED}/publishers/${client.uid('A')}`)),
    ],
    control: async (client) => {
      const response = await read(client, 'A', `publishers/${client.uid('A')}`);
      return [acceptance('the own code', response, { holds: response.body === codeOf(client, 'A') })];
    },
  },
  {
    group: 'sharer',
    name: 'the code of an item never changes',
    real: null,
    arrange: async (client) => ({ id: await published(client, 'A') }),
    refused: async (client, { id }) => [
      refusal('in the item', await share(client, 'A', { [`items/${id}/meta/by`]: newShareId() })),
      refusal('in the search entry', await share(client, 'A', { [`index/rubrics/${id}/by`]: newShareId() })),
    ],
    control: async (client, { id }) => [
      acceptance('stop sharing leaves the code', await share(client, 'A', removal(client.uid('A'), id)), {
        holds: (await stored(client, `publishers/${client.uid('A')}`)) === codeOf(client, 'A'),
      }),
    ],
  },
  {
    group: 'sharer',
    name: 'a code is retired only with the account, and as a whole',
    real: null,
    arrange: async (client) => {
      for (const role of ['A', 'B', 'C']) await published(client, role);
      await markDeleted(client, 'C');
    },
    refused: async (client) => {
      const [uid, code] = [client.uid('C'), codeOf(client, 'C')];
      const [living, livingCode] = [client.uid('A'), codeOf(client, 'A')];
      return [
        refusal('without a marker', await share(client, 'A', retirement(living, livingCode))),
        refusal('without a marker, the code only', await share(client, 'A', { [`publisherUids/${livingCode}`]: 'retired' })),
        refusal('the entry of the uid only', await share(client, 'C', { [`publishers/${uid}`]: null })),
        refusal('the code only', await share(client, 'C', { [`publisherUids/${code}`]: 'retired' })),
        refusal('the code freed', await share(client, 'C', { ...retirement(uid, code), [`publisherUids/${code}`]: null })),
        refusal('any other word', await share(client, 'C', { ...retirement(uid, code), [`publisherUids/${code}`]: 'gone' })),
        refusal('the code of another user', await share(client, 'C', { ...retirement(uid, code), [`publisherUids/${livingCode}`]: 'retired' })),
        refusal('by another user', await share(client, 'B', retirement(uid, code))),
      ];
    },
    control: async (client) => {
      const response = await share(client, 'C', retirement(client.uid('C'), codeOf(client, 'C')));
      const holds = (await stored(client, `publishers/${client.uid('C')}`)) === null
        && (await stored(client, `terms/${client.uid('C')}`)) === null
        && (await stored(client, `publisherUids/${codeOf(client, 'C')}`)) === 'retired';
      return [acceptance('after the marker, together', response, { holds })];
    },
  },
  {
    group: 'sharer',
    // Why the code is kept as a word: a share that stayed online keeps showing it, and nobody may speak with it again.
    name: 'a retired code stays taken, and a deleted account gets no new one',
    real: null,
    arrange: async (client) => {
      const id = await published(client, 'C');
      await markDeleted(client, 'C');
      const response = await share(client, 'C', retirement(client.uid('C'), codeOf(client, 'C')));
      if (response.status !== 200) throw new Error(`Arranging the retirement failed: ${response.status}`);
      return { id };
    },
    refused: async (client) => [
      refusal('claimed by another user', await share(client, 'A', claim(client.uid('A'), codeOf(client, 'C')))),
      refusal('claimed again', await share(client, 'C', claim(client.uid('C'), codeOf(client, 'C')))),
      refusal('a new code', await share(client, 'C', claim(client.uid('C'), newShareId()))),
      refusal('taken back', await share(client, 'C', { [`publisherUids/${codeOf(client, 'C')}`]: client.uid('C') })),
    ],
    control: async (client, { id }) => [
      acceptance('a new code of a living account', await share(client, 'A', claim(client.uid('A'), newShareId()))),
      acceptance('the share can still be stopped', await share(client, 'C', removal(client.uid('C'), id))),
    ],
  },
  {
    group: 'sharer',
    // Two nodes guard each other in one request. Half of a pair, set by hand, shows that each also holds alone.
    name: 'each half of a claim or a retirement is guarded for itself',
    real: null,
    arrange: async (client) => {
      const codes = { B: codeOf(client, 'B'), D: newShareId() };
      await client.seed(`${SHARED}/publishers/${client.uid('B')}`, codes.B);
      await client.seed(`${SHARED}/publisherUids/${codes.D}`, client.uid('D'));
      for (const role of ['E', 'F']) await markDeleted(client, role);
      return { codes };
    },
    refused: async (client, { codes }) => {
      const [uidA, uidC, uidE, uidF] = ['A', 'C', 'E', 'F'].map((role) => client.uid(role));
      const [retired, used, gone, word] = Array.from({ length: 4 }, newShareId);
      await client.seed(`${SHARED}/publishers/${uidA}`, retired);
      await client.seed(`${SHARED}/publisherUids/${retired}`, 'retired');
      await client.seed(`${SHARED}/publisherUids/${used}`, uidC);
      await client.seed(`${SHARED}/publishers/${uidE}`, gone);
      await client.seed(`${SHARED}/publisherUids/${gone}`, 'retired');
      await client.seed(`${SHARED}/publisherUids/${word}`, uidF);
      const results = [
        refusal('the uid of another user at the own code', await share(client, 'B', { [`publisherUids/${codes.B}`]: client.uid('C') })),
        refusal('a used code removed without a marker', await share(client, 'A', { [`publishers/${uidA}`]: null })),
        refusal('a code retired without a marker', await share(client, 'C', { [`publisherUids/${used}`]: 'retired' })),
        refusal('a code changed after the marker', await share(client, 'E', { [`publishers/${uidE}`]: newShareId() })),
        refusal('another word than retired', await share(client, 'F', { [`publisherUids/${word}`]: 'gone' })),
      ];
      await client.seed(`${SHARED}/publisherUids/short`, client.uid('G'));
      results.push(refusal('a short code of the uid', await share(client, 'G', { [`publishers/${client.uid('G')}`]: 'short' })));
      await client.seed(`${SHARED}/publisherUids/short`, null);
      await client.seed(`${SHARED}/publishers/${client.uid('H')}`, 'short');
      results.push(refusal('a short code with the uid', await share(client, 'H', { 'publisherUids/short': client.uid('H') })));
      return results;
    },
    control: async (client, { codes }) => [
      acceptance('the missing uid of the own code', await share(client, 'B', { [`publisherUids/${codes.B}`]: client.uid('B') })),
      acceptance('the missing code of the own uid', await share(client, 'D', { [`publishers/${client.uid('D')}`]: codes.D })),
      acceptance('a used code removed after the marker', await share(client, 'E', { [`publishers/${client.uid('E')}`]: null })),
    ],
  },
];
