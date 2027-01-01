// Pure: does a message of Cloud Monitoring stop a database, and which one.
import { databaseIn } from './management.mjs';

const MAX_AGE_MS = 10 * 60 * 1000;
const METRIC = 'firebasedatabase.googleapis.com/network/sent_bytes_count';

/** Also false for a time that cannot be read, whose age is NaN. */
const isRecent = (publishedAt, now) => now - Date.parse(publishedAt) <= MAX_AGE_MS;

/**
 * Every doubt means ignore. `publishedAt` is the event's `time`: unchanged by retries, so an old message can never
 * stop a database which the owner switched on again. Not `incident.started_at`, which can be long before a message of
 * the same incident. The name comes from `instances`, never from the message.
 *
 * Returns `{ name }` or `{ ignore: reason }`.
 */
export function stopOrder(message, { publishedAt, now, instances }) {
  const incident = message?.incident;
  if (message?.version !== '1.2') return { ignore: 'not a message of version 1.2' };
  if (incident?.state !== 'open') return { ignore: 'the incident is not open' };
  if (incident.policy_user_labels?.stop_switch !== 'database') return { ignore: 'the policy is not a stop switch' };
  if (incident.metric?.type !== METRIC) return { ignore: 'another metric' };
  if (incident.resource?.type !== 'firebase_namespace') return { ignore: 'another resource type' };
  if (!isRecent(publishedAt, now)) return { ignore: 'too old, or without a readable time' };
  const database = incident.resource.labels?.table_name;
  const name = instances.find((instance) => databaseIn(instance) === database);
  return name === undefined ? { ignore: 'the database is not in STOP_INSTANCES' } : { name };
}
