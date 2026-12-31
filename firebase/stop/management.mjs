// The management API of the Realtime Database: which databases a project has, and off or on for one of them.
// Used by the function here and by ../review/switch.mjs.
const API = 'https://firebasedatabase.googleapis.com/v1beta';
const TIME_LIMIT_MS = 10_000;

/** The database of a full instance name (`projects/…/locations/…/instances/…`). */
export const databaseIn = (name) => name.split('/').at(-1);

async function requireSuccess(response, call) {
  if (!response.ok) throw new Error(`The management API answered ${response.status} to ${call}: ${await response.text()}`);
}

/**
 * One client for function and script, so that both use the same paths. A call without success throws with the status
 * and the body. `quotaProject` only for a person's own login, which the API refuses without it; a key may lack the
 * permission that it needs.
 */
export function managementClient({ fetch = globalThis.fetch, token, quotaProject }) {
  async function call(method, path, body) {
    const headers = {
      authorization: `Bearer ${await token()}`,
      ...(quotaProject === undefined ? {} : { 'x-goog-user-project': quotaProject }),
      ...(body === undefined ? {} : { 'content-type': 'application/json' }),
    };
    const response = await fetch(`${API}/${path}`, {
      method,
      headers,
      ...(body === undefined ? {} : { body: JSON.stringify(body) }),
      signal: AbortSignal.timeout(TIME_LIMIT_MS),
    });
    await requireSuccess(response, `${method} ${path}`);
    return response.json();
  }

  /** Of all regions, which is what the location `-` means. */
  async function list(project, pageToken = '') {
    const page = pageToken ? `?pageToken=${encodeURIComponent(pageToken)}` : '';
    const { instances = [], nextPageToken } = await call('GET', `projects/${project}/locations/-/instances${page}`);
    return nextPageToken ? [...instances, ...(await list(project, nextPageToken))] : instances;
  }

  return {
    list: (project) => list(project),
    get: (name) => call('GET', name),
    disable: (name) => call('POST', `${name}:disable`, {}),
    reenable: (name) => call('POST', `${name}:reenable`, {}),
  };
}
