// Builds the request bodies of sharing (sharing.md 3).
import { NOW, newId } from './sync.mjs';

export const SHARED = '/shared/v1';

/** A publish as the app sends it: signed-in users into the search index, anonymous ones into `pending`. */
export function publication(client, role, options = {}) {
  const { id = newId('share'), type = 'rubrics', anonymous = false, listed = !anonymous, country = 'DE', name = 'Essay', city, payload = '{}', searchable = true, mine = true } = options;
  const uid = client.uid(role);
  const meta = { country, name, language: 'de', ...(city === undefined ? {} : { city }) };
  const entry = { country, name, createdAt: NOW };
  return {
    [`items/${id}`]: { type, meta, payload, v: 1, createdAt: NOW, listed },
    ...(searchable ? (anonymous ? { [`pending/${id}`]: { type, ...entry } } : { [`index/${type}/${id}`]: entry }) : {}),
    [`owners/${id}`]: uid,
    ...(mine ? { [`byOwner/${uid}/${id}`]: { type, name } } : {}),
    [`rate/${uid}`]: { at: NOW, id },
  };
}

/** Stop sharing: one multi-path delete. */
export function removal(ownerUid, id, type = 'rubrics') {
  return {
    [`items/${id}`]: null,
    [`index/${type}/${id}`]: null,
    [`pending/${id}`]: null,
    [`owners/${id}`]: null,
    [`byOwner/${ownerUid}/${id}`]: null,
  };
}

export const share = (client, role, body, provider) =>
  client.send('PATCH', SHARED, { token: client.token(role, provider), body });

/** What the review script does on approval (admin): search entry in, `listed` true, pending entry out. */
export async function approve(client, id, type = 'rubrics') {
  await client.seed(`${SHARED}/index/${type}/${id}`, { country: 'DE', name: 'Essay', createdAt: 1 });
  await client.seed(`${SHARED}/items/${id}/listed`, true);
  await client.seed(`${SHARED}/pending/${id}`, null);
}

/** Removes the rate entry (admin), so the 30 s limit of an earlier publish is not what refuses the next. */
export const allowPublish = (client, role) => client.seed(`${SHARED}/rate/${client.uid(role)}`, null);

/** An accepted publish a case builds on; returns the item's id. */
export async function published(client, role, options = {}) {
  const id = options.id ?? newId('share');
  await allowPublish(client, role);
  const response = await share(client, role, publication(client, role, { ...options, id }), options.anonymous ? 'anonymous' : 'signed');
  if (response.status !== 200) throw new Error(`Arranging a publish failed: ${response.status} ${JSON.stringify(response.body)}`);
  return id;
}
