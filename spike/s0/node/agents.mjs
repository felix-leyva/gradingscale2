// The control server of the desktop, web and Android listeners, and their processes. A URL carries an ID
// token, so it is handed out over loopback only and never logged.
import { spawn } from 'node:child_process';
import { createServer } from 'node:http';
import { readFile } from 'node:fs/promises';
import { extname, join, normalize } from 'node:path';
import { startFirefox } from './firefox.mjs';
import { PACKAGE } from './preflight.mjs';
import { endProcess } from './process.mjs';
import { describeError, log, redact } from './redact.mjs';
import { sleep } from './retry.mjs';

const types = { '.html': 'text/html', '.js': 'text/javascript', '.wasm': 'application/wasm' };

export async function startAgents({ names, webDist, jvmLibs, androidSerial }) {
  const state = Object.fromEntries(names.map((name) => [name, { generation: 0, url: null }]));
  const events = [];
  const listeners = new Set();
  const polled = new Set();
  let stopping = false;

  const server = createServer(async (request, response) => {
    const url = new URL(request.url, 'http://localhost');
    let body = '';
    for await (const chunk of request) body += chunk;
    if (url.pathname === '/next') {
      const platform = url.searchParams.get('platform');
      polled.add(platform);
      const next = state[platform] ?? {};
      response.writeHead(200, { 'Content-Type': 'application/json' });
      return response.end(JSON.stringify({ ...next, stop: stopping }));
    }
    if (url.pathname === '/report') {
      response.end();
      const report = { ...JSON.parse(body), at: Date.now() };
      report.detail = redact(report.detail);
      events.push(report);
      log('sse', { platform: report.platform, generation: report.generation, what: report.what, detail: report.detail.slice(0, 200) });
      return listeners.forEach((listener) => listener(report));
    }
    if (!webDist) return response.writeHead(404).end();
    try {
      const file = join(webDist, normalize(url.pathname === '/' ? '/index.html' : url.pathname));
      const content = await readFile(file);
      response.writeHead(200, { 'Content-Type': types[extname(file)] ?? 'application/octet-stream' });
      response.end(content);
    } catch {
      response.writeHead(404).end();
    }
  });
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const port = server.address().port;
  const stops = [];

  const adb = (...args) => spawn('adb', ['-s', androidSerial, ...args], { stdio: 'ignore' }).on('error', () => {});

  if (names.includes('desktop')) {
    const child = spawn('java', ['-cp', `${jvmLibs}/*`, `${PACKAGE}.AgentMainKt`, `http://127.0.0.1:${port}`], { stdio: 'ignore' });
    child.on('error', (error) => log('agents', { platform: 'desktop', error: describeError(error) }));
    stops.push(() => endProcess(child, { patience: 15_000 }));
  }
  if (names.includes('web')) {
    const { stop } = await startFirefox([`http://127.0.0.1:${port}/?mode=agent`]);
    stops.push(stop);
  }
  if (names.includes('android')) {
    // Emulators only: a test build must never replace an app on someone's phone.
    if (!/^emulator-\d+$/.test(androidSerial ?? '')) throw new Error('The Android agent needs an emulator serial');
    const child = adb('shell', 'am', 'instrument', '-w', '-e', 'class', `${PACKAGE}.AgentDeviceTest`,
      '-e', 's0Control', `http://10.0.2.2:${port}`, `${PACKAGE}.test/androidx.test.runner.AndroidJUnitRunner`);
    stops.push(async () => {
      await endProcess(child, { patience: 15_000 });
      await endProcess(adb('shell', 'am', 'force-stop', `${PACKAGE}.test`), { patience: 10_000 });
    });
  }

  return {
    events,
    port,
    /** Tells the listeners to drop their stream and open `urlFor(platform)`; returns the generations. */
    connect(urlFor, platforms = names) {
      for (const name of platforms) state[name] = { generation: state[name].generation + 1, url: urlFor(name) };
      return Object.fromEntries(platforms.map((name) => [name, state[name].generation]));
    },
    current: (platform) => state[platform].generation,
    onReport: (listener) => listeners.add(listener),
    /** Resolves with the platforms that never asked for an instruction (empty: all are running). */
    async waitForPolls(platforms, millis) {
      const silent = () => platforms.filter((name) => !polled.has(name));
      for (const end = Date.now() + millis; silent().length && Date.now() < end; ) await sleep(500);
      return silent();
    },
    /** Resolves with the platforms still missing a matching report when the time is up (empty: all reported). */
    async waitForEach(platforms, matches, millis) {
      const missing = () => platforms.filter((name) => !events.some((e) => e.platform === name && matches(e)));
      for (const end = Date.now() + millis; missing().length && Date.now() < end; ) await sleep(500);
      return missing();
    },
    async stop() {
      stopping = true;
      const results = await Promise.allSettled(stops.map((stop) => stop()));
      for (const failed of results.filter((result) => result.status === 'rejected')) log('agents', { error: describeError(failed.reason) });
      server.closeAllConnections();
      server.close();
    },
  };
}
