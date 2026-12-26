// AC-5: does `updatedAt` follow the order rows become visible in, and is the 10 s overlap enough? Parallel
// writers, a doorbell listener, a poller that pulls as the worker would (architecture 6.5), and a slow PATCH.
import { request as httpRequest } from 'node:http';
import { request as httpsRequest } from 'node:https';
import { NOW, newId, rowKey, upsert } from '../../../firebase/test/support/sync.mjs';
import { describeError, log } from './redact.mjs';

const OVERLAP = 10_000;
const sleep = (millis) => new Promise((resolve) => setTimeout(resolve, millis));
const median = (values) => [...values].sort((a, b) => a - b)[Math.floor(values.length / 2)];

function deviceBatch(device, seq, key, name) {
  const ack = `meta/acks/${device}`;
  return {
    'meta/lastWrite': NOW,
    [`${ack}/seq`]: seq,
    [`${ack}/batch`]: newId('batch'),
    [`${ack}/at`]: NOW,
    [`${ack}/epoch`]: 1,
    ...upsert(key, { by: device, name }),
  };
}

/** A PATCH whose body arrives in pieces over `millis`, as on a bad connection. */
function trickle(url, body, millis) {
  const bytes = Buffer.from(JSON.stringify(body));
  const send = url.protocol === 'https:' ? httpsRequest : httpRequest;
  return new Promise((resolve, reject) => {
    const start = Date.now();
    const request = send(url, { method: 'PATCH', headers: { 'Content-Type': 'application/json', 'Content-Length': bytes.length } }, (response) => {
      let text = '';
      response.on('data', (chunk) => { text += chunk; });
      response.on('end', () => resolve({ start, end: Date.now(), status: response.statusCode, body: text.slice(0, 200) }));
    });
    let timer = null;
    request.on('error', (error) => {
      clearInterval(timer);
      reject(error);
    });
    request.setTimeout(60_000, () => request.destroy(new Error('the slow PATCH got no answer')));
    const pieces = 45;
    const size = Math.ceil(bytes.length / pieces);
    let piece = 0;
    timer = setInterval(() => {
      request.write(bytes.subarray(piece * size, (piece + 1) * size));
      piece += 1;
      if (piece === pieces) {
        clearInterval(timer);
        request.end();
      }
    }, millis / (pieces - 1));
  });
}

function doorbell(url) {
  const abort = new AbortController();
  const values = [];
  const done = (async () => {
    const response = await fetch(url, { headers: { Accept: 'text/event-stream' }, signal: abort.signal });
    let buffer = '';
    for await (const chunk of response.body) {
      buffer += Buffer.from(chunk).toString('utf8');
      const events = buffer.split('\n\n');
      buffer = events.pop();
      for (const event of events) {
        const data = /^event: put\ndata: (.*)$/s.exec(event)?.[1];
        const value = data && JSON.parse(data).data;
        if (typeof value === 'number') values.push(value);
      }
    }
  })().catch((error) => {
    if (!abort.signal.aborted) log('doorbell-failed', { error: error.name });
  });
  return { values, stop: async () => { abort.abort(); await done; } };
}

export async function timestampRun({ client, run, detect = false }) {
  await client.sessions.freshen('A');
  const user = `/users/${client.uid('A')}`;
  const token = client.token('A');
  // A refusal would otherwise be read as a row called `error`.
  const read = async (path, query) => {
    const response = await client.send('GET', `${user}/${path}`, { token, query });
    if (response.status !== 200) throw new Error(`Reading ${path.split('/')[0]} answered ${response.status}`);
    return response.body;
  };
  // One lost request must not end the run: it is counted, and the loop goes on.
  const errors = { write: 0, poll: 0, slow: 0 };
  const failed = (kind, error) => {
    errors[kind] += 1;
    log(`${kind}-failed`, { error: describeError(error) });
  };

  const baseline = new Set(Object.keys((await client.peek(`${user}/rows`)) ?? {}));
  const seen = new Map();
  const polls = [];
  const bell = doorbell(client.database.rest(`${user}/meta/lastWrite`, { auth: token }));
  let cursor = (await read('meta/lastWrite')) ?? 0;
  let polling = true;

  const poll = async () => {
    const at = Date.now();
    const until = await read('meta/lastWrite');
    const rows = (await read('rows', { orderBy: '"updatedAt"', startAt: `${cursor - OVERLAP}`, endAt: `${until}` })) ?? {};
    const fresh = Object.entries(rows).filter(([key]) => !baseline.has(key) && !seen.has(key));
    const highest = Math.max(0, ...[...seen.values()].map((row) => row.updatedAt));
    for (const [key, row] of fresh) seen.set(key, { updatedAt: row.updatedAt, poll: polls.length, behind: Math.max(0, highest - row.updatedAt) });
    cursor = Math.max(cursor, ...Object.values(rows).map((row) => row.updatedAt));
    polls.push({ at, cursor, fresh: fresh.length });
  };
  const tryPoll = () => poll().catch((error) => failed('poll', error));
  const poller = (async () => {
    while (polling) {
      await tryPoll();
      await sleep(300);
    }
  })();

  const writes = [];
  let writing = true;
  const writer = async (number) => {
    const device = `w${run}-${number}-${newId('d')}`;
    for (let seq = 1; writing; seq += 1) {
      const key = rowKey('students');
      const start = Date.now();
      let status = 0;
      try {
        ({ status } = await client.send('PATCH', user, { token, body: deviceBatch(device, seq, key, 'fast') }));
      } catch (error) {
        failed('write', error);
      }
      writes.push({ key, start, end: Date.now(), status });
      await sleep(200);
    }
  };
  const writers = [1, 2, 3].map(writer);
  const slowKey = rowKey('students', `slow${run}-${newId('r')}`);
  let slow;
  try {
    await sleep(5_000);
    const sent = Date.now();
    slow = await trickle(client.database.rest(user, { auth: token }), deviceBatch(`slow${run}-${newId('d')}`, 1, slowKey, 'x'.repeat(200_000)), 22_000)
      .catch((error) => {
        failed('slow', error);
        return { start: sent, end: Date.now(), status: 0 };
      });
    await sleep(5_000);
  } finally {
    // Whatever happened, no writer or poller outlives this run.
    writing = false;
    await Promise.all(writers);
    await sleep(1_500);
    polling = false;
    await poller;
  }
  await tryPoll();

  let planted = null;
  if (detect) {
    // The poller has to report a row that appears behind its cursor, or "0 missed" means nothing.
    planted = rowKey('students', `backdated-${newId('r')}`);
    await client.seed(`${user}/rows/${planted}`, { c: 'students', s: 1, rev: 1, updatedAt: cursor - 60_000, by: 'seed' });
    await tryPoll();
  }
  await bell.stop();

  const final = (await client.peek(`${user}/rows`)) ?? {};
  const written = Object.keys(final).filter((key) => !baseline.has(key));
  const missed = written.filter((key) => !seen.has(key));
  const fast = writes.filter((w) => w.status === 200 && final[w.key]);
  // Server clock minus this computer's clock, taken from the quick writes.
  const offset = fast.length ? median(fast.map((w) => final[w.key].updatedAt - (w.start + w.end) / 2)) : 0;
  const slowStamp = final[slowKey]?.updatedAt;
  const serverStart = slow.start + offset;
  const checks = {
    slowAccepted: slow.status === 200 && slow.end - slow.start >= 20_000,
    writesBeforeDuringAfter: fast.some((w) => w.end < slow.start) && fast.some((w) => w.start > slow.start && w.end < slow.end) && fast.some((w) => w.start > slow.end),
    pollsBeforeDuringAfter: polls.some((p) => p.at < slow.start) && polls.some((p) => p.at > slow.start && p.at < slow.end) && polls.some((p) => p.at > slow.end),
    cursorPassedSlowStart: polls.some((p) => p.at < slow.end && p.cursor > serverStart + OVERLAP),
  };
  const bellBehind = bell.values.reduce((worst, value, i) => Math.max(worst, Math.max(0, ...bell.values.slice(0, i)) - value), 0);
  const summary = {
    run,
    counts: Object.values(checks).every(Boolean),
    checks,
    slow: {
      status: slow.status,
      millis: slow.end - slow.start,
      stampAfterSendStart: slowStamp === undefined ? null : Math.round(slowStamp - serverStart),
      stampBeforeSendEnd: slowStamp === undefined ? null : Math.round(slow.end + offset - slowStamp),
    },
    clockOffset: Math.round(offset),
    errors,
    fastWrites: writes.length,
    fastRefused: writes.filter((w) => w.status !== 200).length,
    fastStampMinusStart: fast.length ? [Math.round(Math.min(...fast.map((w) => final[w.key].updatedAt - offset - w.start))), Math.round(Math.max(...fast.map((w) => final[w.key].updatedAt - offset - w.start)))] : null,
    polls: polls.length,
    rowsWritten: written.length,
    missed: missed.filter((key) => key !== planted).length,
    largestInversion: Math.max(0, ...[...seen.values()].map((row) => row.behind)),
    doorbell: { values: bell.values.length, largestStepBack: bellBehind },
    ...(detect ? { detectorReportedPlantedRow: missed.includes(planted) } : {}),
  };
  log('timestamps', summary);
  return summary;
}
