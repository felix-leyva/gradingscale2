// What the server answers, recorded as is: the bodies of a 401 (AC-3) and the headers a stream needs.
import { log } from './redact.mjs';

const headersOf = (response) => Object.fromEntries(response.headers);

export async function observe(label, url, { method = 'GET', body, headers } = {}) {
  const response = await fetch(url, { method, headers, body: body === undefined ? undefined : JSON.stringify(body), redirect: 'manual' });
  const observation = { label, status: response.status, headers: headersOf(response), body: (await response.text()).slice(0, 300) };
  log('response', observation);
  return observation;
}

/** Reads the start of a stream only, then drops the connection. */
export async function observeStream(label, url, headers) {
  const abort = new AbortController();
  const timer = setTimeout(() => abort.abort(), 8_000);
  const observation = { label, status: null, headers: {}, body: '' };
  try {
    const response = await fetch(url, { headers, signal: abort.signal, redirect: 'manual' });
    observation.status = response.status;
    observation.headers = headersOf(response);
    const reader = response.body?.getReader();
    const first = reader && (await reader.read());
    observation.body = first?.value ? Buffer.from(first.value).toString('utf8').slice(0, 300) : '';
  } catch (error) {
    observation.body = `no answer: ${error.name}`;
  } finally {
    clearTimeout(timer);
    abort.abort();
  }
  log('response', observation);
  return observation;
}

/**
 * Does the server stream with the `Accept` header Ktor sends by itself, and does its CORS preflight allow
 * the `Cache-Control` header that makes a browser ask first?
 */
export async function headerChecks(url) {
  await observeStream('stream with Accept: text/event-stream', url, { Accept: 'text/event-stream' });
  await observeStream('stream with Ktor default Accept', url, { Accept: '*/*,text/event-stream', 'Cache-Control': 'no-store' });
  await observe('preflight for Cache-Control', url, {
    method: 'OPTIONS',
    headers: { Origin: 'http://127.0.0.1:1', 'Access-Control-Request-Method': 'GET', 'Access-Control-Request-Headers': 'cache-control' },
  });
}
