// A message of Cloud Monitoring as the topic delivers it, and a management API that only takes notes.
import { databaseIn } from '../management.mjs';

export const FIRST = 'projects/demo-project/locations/europe-west1/instances/demo-other-test';
export const SECOND = 'projects/demo-project/locations/europe-west1/instances/demo-x-test';
export const PUBLISHED = '2030-01-01T10:00:00.000Z';
export const PUBLISHED_MS = Date.parse(PUBLISHED);

/** An open incident for `SECOND`; `change` alters the message before it is returned. */
export function alertMessage(change = () => {}) {
  const message = {
    version: '1.2',
    incident: {
      incident_id: 'demo-incident',
      url: 'https://monitoring.invalid/demo-incident',
      started_at: PUBLISHED_MS / 1000 - 3600,
      state: 'open',
      metric: { type: 'firebasedatabase.googleapis.com/network/sent_bytes_count', labels: {} },
      resource: { type: 'firebase_namespace', labels: { project_id: 'demo-project', table_name: databaseIn(SECOND) } },
      policy_user_labels: { stop_switch: 'database' },
    },
  };
  change(message);
  return message;
}

export const eventOf = (message, time = PUBLISHED) => {
  const text = typeof message === 'string' ? message : JSON.stringify(message);
  return { time, data: { message: { data: Buffer.from(text).toString('base64') } } };
};

/** `calls` lists what was asked of the API; `fail` names the method that is refused. */
export function fakeClient({ instance = { type: 'USER_DATABASE', state: 'ACTIVE' }, fail } = {}) {
  const calls = [];
  const answer = (method) => async (name) => {
    calls.push([method, name]);
    if (method === fail) throw new Error(`refused: ${method}`);
    return instance;
  };
  return { calls, list: answer('list'), get: answer('get'), disable: answer('disable'), reenable: answer('reenable') };
}
