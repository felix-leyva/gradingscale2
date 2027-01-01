// What happens with one message of the topic: decode, decide, look, disable, log.
import { stopOrder } from './stopOrder.mjs';

/** With a location, so that the `-` of a list call is refused. */
const INSTANCE = /^projects\/[a-z0-9][a-z0-9-]*\/locations\/[a-z0-9][a-z0-9-]*\/instances\/[a-z0-9][a-z0-9-]*$/;

/** Why it throws: with a list that names nothing, the switch would look installed and never stop anything. */
function instancesIn(text) {
  const instances = (text ?? '').split(',').map((name) => name.trim());
  if (!instances.every((name) => INSTANCE.test(name))) throw new Error('STOP_INSTANCES is empty or not a list of full instance names');
  return instances;
}

/** Undefined for anything unreadable, which `stopOrder` then ignores: it would be as broken after a retry. */
function messageIn(event) {
  try {
    return JSON.parse(Buffer.from(event.data.message.data, 'base64').toString('utf8'));
  } catch {
    return undefined;
  }
}

/** For the measurement of the delays; never the whole message, which holds a link into the project. */
const factsOf = (message, event) => ({
  database: message?.incident?.resource?.labels?.table_name,
  incidentId: message?.incident?.incident_id,
  startedAt: message?.incident?.started_at,
  publishedAt: event?.time,
});

/**
 * Looks first: the default database serves the released old app and is never stopped, whatever the list says.
 * Returns what is logged.
 */
async function stop(name, client, now) {
  const { type, state } = await client.get(name);
  if (type !== 'USER_DATABASE') return { decision: 'ignored', reason: 'not a user database' };
  if (state !== 'ACTIVE') return { decision: 'nothing to do', reason: `the state is ${state}` };
  await client.disable(name);
  return { decision: 'disabled', disabledAt: new Date(now()).toISOString() };
}

/**
 * Returns normally for anything ignored, which acknowledges it; throws only when a retry can help, or when
 * STOP_INSTANCES is wrong. `instances` is the text of that variable, `now` a clock.
 */
export async function onAlert(event, { instances, client, now, log }) {
  const allowed = instancesIn(instances);
  const message = messageIn(event);
  const facts = factsOf(message, event);
  const { name, ignore } = stopOrder(message, { publishedAt: event?.time, now: now(), instances: allowed });
  if (ignore) return log({ decision: 'ignored', reason: ignore, ...facts });
  try {
    log({ ...(await stop(name, client, now)), ...facts });
  } catch (error) {
    log({ decision: 'failed', reason: 'Pub/Sub sends the message again', ...facts });
    throw error;
  }
}
