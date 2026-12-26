// Builds the request bodies of the sync protocol (architecture 4.2 and 6).
import { randomUUID } from 'node:crypto';

export const NOW = { '.sv': 'timestamp' };

export const newId = (prefix) => `${prefix}-${randomUUID().slice(0, 8)}`;

export const rowKey = (collection, ...ids) => [collection, ...(ids.length ? ids : [newId('id')])].join('~');

const parentFields = (parents) => Object.fromEntries(parents.map((parent, i) => [`p${i + 1}`, parent]));

/** An upsert writes field paths and always `deletedAt: null` (architecture 6.3). */
export function upsert(key, { rev = 1, s = 1, by = 'd1', name = 'x', parents = [], extra = {} } = {}) {
  const fields = { c: key.split('~')[0], s, rev, updatedAt: NOW, by, deletedAt: null, 'v/name': name, ...parentFields(parents), ...extra };
  return Object.fromEntries(Object.entries(fields).map(([field, value]) => [`rows/${key}/${field}`, value]));
}

/** A tombstone replaces the whole node with the envelope. */
export function tombstone(key, { rev = 2, s = 1, by = 'd1' } = {}) {
  return { [`rows/${key}`]: { c: key.split('~')[0], s, rev, updatedAt: NOW, deletedAt: NOW, by } };
}

export const userPath = (client, role) => `/users/${client.uid(role)}`;

/** The next batch of a device as the worker would build it: next seq, current epoch, ack and doorbell. */
export async function batch(client, role, rows, { device = 'd1', seq, epoch } = {}) {
  const meta = (await client.peek(`${userPath(client, role)}/meta`)) ?? {};
  const ack = `meta/acks/${device}`;
  return {
    'meta/lastWrite': NOW,
    ...(meta.epoch === undefined ? { 'meta/epoch': epoch ?? 1 } : {}),
    [`${ack}/seq`]: seq ?? (meta.acks?.[device]?.seq ?? 0) + 1,
    [`${ack}/batch`]: newId('batch'),
    [`${ack}/at`]: NOW,
    [`${ack}/epoch`]: epoch ?? meta.epoch ?? 1,
    ...Object.assign({}, ...rows),
  };
}

export const push = (client, role, body, provider) =>
  client.send('PATCH', userPath(client, role), { token: client.token(role, provider), body });

/** Accepted write a case builds on; failing here is a broken case, not a refusal. */
export async function pushed(client, role, rows, options) {
  const body = await batch(client, role, rows, options);
  const response = await push(client, role, body);
  if (response.status !== 200) throw new Error(`Arranging failed: ${response.status} ${JSON.stringify(response.body)}`);
  return body;
}
