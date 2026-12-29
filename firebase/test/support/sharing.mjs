// Builds the request bodies of sharing (sharing.md 3).
import { createHash, randomBytes } from 'node:crypto';
import { NOW } from './sync.mjs';

export const SHARED = '/shared/v1';

/** A share id is the code of its link: 16 random bytes as 22 characters of base64url. */
export const newShareId = () => randomBytes(16).toString('base64url');

/** The sharer code this user claims: the same in every request, so that a body can be built before the claim is stored. */
export const codeOf = (client, role) => createHash('sha256').update(client.uid(role)).digest('base64url').slice(0, 22);

/** The two halves of a claim, as one request. */
export const claim = (uid, code) => ({ [`publishers/${uid}`]: code, [`publisherUids/${code}`]: uid });

/** Every optional field of `meta`; both counts, so that an entry with the wrong one of them shows. */
export const FULL_META = { city: 'Berlin', subject: 'History', sharedBy: 'A. Teacher', gradeCount: 6, criteriaCount: 4, levelCount: 5 };

/**
 * A publish as the app sends it: an account's into the search index, an anonymous session's into `pending`.
 * `anonymous` alone chooses between the two whatever the session is, for requests the rules refuse.
 * The entries copy what they show from `meta`; a field that is undefined is not sent.
 * The code is claimed in the same request as long as the user has none: the rules take a claim once.
 * `rulesVersion` null leaves out the acceptance of the sharing rules.
 */
export async function publication(client, role, options = {}) {
  const {
    id = newShareId(), type = 'rubrics', session = 'signed', anonymous = session === 'anonymous', listed = !anonymous, country = 'DE', name = 'Essay', city, payload = '{}',
    meta: extra = {}, searchable = true, mine = true,
    by = codeOf(client, role), rulesVersion = 1,
  } = options;
  const uid = client.uid(role);
  const meta = { country, name, by, language: 'de', city, ...extra };
  const listEntry = { country: meta.country, name: meta.name, city: meta.city, createdAt: NOW };
  const entry = {
    ...listEntry,
    by: meta.by,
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
    ...((await client.peek(`${SHARED}/publishers/${uid}`)) === null ? claim(uid, codeOf(client, role)) : {}),
    ...(rulesVersion === null ? {} : { [`terms/${uid}`]: { v: rulesVersion, at: NOW } }),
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
  const response = await share(client, role, await publication(client, role, { ...options, id }), session);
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

export const reportPerson = (client, role, id, body, session) =>
  client.send('PUT', `${SHARED}/personReports/${id}/${client.uid(role)}`, { token: client.token(role, session), body: { reason: 'person', at: NOW, ...body } });

/** What an account deletion sends after its marker: the code can never be claimed again. */
export const retirement = (uid, code) => ({ [`publishers/${uid}`]: null, [`publisherUids/${code}`]: 'retired', [`terms/${uid}`]: null });

export const markDeleted = async (client, role) => {
  const response = await client.send('PUT', `/accountState/${client.uid(role)}`, { token: client.token(role), body: { deleting: NOW } });
  if (response.status !== 200) throw new Error(`Arranging the marker failed: ${response.status}`);
};
