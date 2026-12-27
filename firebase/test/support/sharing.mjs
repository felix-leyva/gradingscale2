// Builds the request bodies of sharing (sharing.md 3).
import { randomBytes } from 'node:crypto';
import { NOW } from './sync.mjs';

export const SHARED = '/shared/v1';

/** A share id is the code of its link: 16 random bytes as 22 characters of base64url. */
export const newShareId = () => randomBytes(16).toString('base64url');

/** Every optional field of `meta`; both counts, so that an entry with the wrong one of them shows. */
export const FULL_META = { city: 'Berlin', subject: 'History', sharedBy: 'A. Teacher', gradeCount: 6, criteriaCount: 4, levelCount: 5 };

/** Sessions whose shares wait for review: anonymous ones, and email accounts with an unconfirmed address. */
const REVIEWED = ['anonymous', 'unconfirmed', 'passwordWithoutClaim'];

/**
 * A publish as the app sends it: into the search index, or into `pending` for a session of `REVIEWED`.
 * `anonymous` alone chooses between the two whatever the session is, for requests the rules refuse.
 * The entries copy what they show from `meta`; a field that is undefined is not sent.
 */
export function publication(client, role, options = {}) {
  const {
    id = newShareId(), type = 'rubrics', session = 'signed', anonymous = REVIEWED.includes(session), listed = !anonymous, country = 'DE', name = 'Essay', city, payload = '{}',
    meta: extra = {}, searchable = true, mine = true,
  } = options;
  const uid = client.uid(role);
  const meta = { country, name, language: 'de', city, ...extra };
  const listEntry = { country: meta.country, name: meta.name, city: meta.city, createdAt: NOW };
  const entry = {
    ...listEntry,
    subject: meta.subject,
    count: type === 'rubrics' ? meta.criteriaCount : meta.gradeCount,
    levelCount: meta.levelCount,
  };
  return {
    [`items/${id}`]: { type, meta, payload, v: 1, createdAt: NOW, listed },
    ...(searchable ? (anonymous ? { [`pending/${id}`]: { type, ...entry } } : { [`index/${type}/${id}`]: entry }) : {}),
    [`owners/${id}`]: uid,
    ...(mine ? { [`byOwner/${uid}/${id}`]: { type, ...listEntry } } : {}),
    [`rate/${uid}`]: { at: NOW, id },
  };
}

/** Stop sharing: one multi-path delete. It names both index types, so the app needs no type for it. */
export function removal(ownerUid, id) {
  return {
    [`items/${id}`]: null,
    [`index/gradeScales/${id}`]: null,
    [`index/rubrics/${id}`]: null,
    [`pending/${id}`]: null,
    [`owners/${id}`]: null,
    [`byOwner/${ownerUid}/${id}`]: null,
  };
}

export const share = (client, role, body, session) =>
  client.send('PATCH', SHARED, { token: client.token(role, session), body });

/**
 * An approved item for a case of the rules, made by hand (admin). `review/` does the real approval, and builds the
 * search entry from the item, not from `pending`.
 */
export async function approve(client, id) {
  const { type, ...entry } = await client.peek(`${SHARED}/pending/${id}`);
  await client.seed(`${SHARED}/index/${type}/${id}`, entry);
  await client.seed(`${SHARED}/items/${id}/listed`, true);
  await client.seed(`${SHARED}/pending/${id}`, null);
}

/** Removes the rate entry (admin), so the 30 s limit of an earlier publish is not what refuses the next. */
export const allowPublish = (client, role) => client.seed(`${SHARED}/rate/${client.uid(role)}`, null);

/** An accepted publish a case builds on; returns the item's id. */
export async function published(client, role, options = {}) {
  const id = options.id ?? newShareId();
  await allowPublish(client, role);
  const session = options.session ?? (options.anonymous ? 'anonymous' : 'signed');
  const response = await share(client, role, publication(client, role, { ...options, id }), session);
  if (response.status !== 200) throw new Error(`Arranging a publish failed: ${response.status} ${JSON.stringify(response.body)}`);
  return id;
}

/** Hands the shares `ids` over: each list entry is copied as it is read. */
export async function handOver(client, from, to, ids) {
  const [oldOwner, newOwner] = [client.uid(from), client.uid(to)];
  const bodies = await Promise.all(ids.map(async (id) => ({
    [`owners/${id}`]: newOwner,
    [`byOwner/${oldOwner}/${id}`]: null,
    [`byOwner/${newOwner}/${id}`]: await client.peek(`${SHARED}/byOwner/${oldOwner}/${id}`),
  })));
  return Object.assign({}, ...bodies);
}

export const report = (client, role, id, body = { reason: 'person', at: NOW }) =>
  client.send('PUT', `${SHARED}/reports/${id}/${client.uid(role)}`, { token: client.token(role), body });
