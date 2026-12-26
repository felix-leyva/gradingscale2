// Serves the Wasm probe, opens it in headless Firefox and prints what the page reports.
import { createServer } from 'node:http';
import { readFile } from 'node:fs/promises';
import { extname, join, normalize } from 'node:path';
import { startFirefox } from './firefox.mjs';

const dist = process.argv[2];
if (!dist) throw new Error('usage: web-run.mjs <wasm distribution directory>');

const types = { '.html': 'text/html', '.js': 'text/javascript', '.wasm': 'application/wasm', '.mjs': 'text/javascript' };

let report;
const reported = new Promise((resolve) => { report = resolve; });

const server = createServer(async (request, response) => {
  const path = new URL(request.url, 'http://localhost').pathname;
  if (request.method === 'POST' && path === '/report') {
    let body = '';
    for await (const chunk of request) body += chunk;
    response.end();
    return report(JSON.parse(body));
  }
  const file = join(dist, normalize(path === '/' ? '/index.html' : path));
  try {
    const content = await readFile(file);
    response.writeHead(200, { 'Content-Type': types[extname(file)] ?? 'application/octet-stream' });
    response.end(content);
  } catch {
    response.writeHead(404).end();
  }
});
await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));

const { stop } = await startFirefox([`http://127.0.0.1:${server.address().port}/`]);
const timeout = setTimeout(() => report(null), 240_000);
const result = await reported;
clearTimeout(timeout);
await stop();
server.close();

if (!result) throw new Error('The page reported nothing within 4 minutes');
for (const row of result.rows) {
  const log = row.log.map((o) => `+${o.millis}ms ${o.what} ${o.detail.slice(0, 160)}`).join(' | ');
  console.log(`S0 ${row.passed ? 'PASS' : 'FAIL'} ${row.scenario} [${row.settings}] ${log}`);
}
console.log(result.failed.length ? `FAILED: ${result.failed.join('; ')}` : 'web: all expected scenarios hold');
process.exitCode = result.failed.length ? 1 : 0;
