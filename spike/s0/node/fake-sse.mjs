// A server that misbehaves on purpose, in the event format of the RTDB REST stream.
import { createServer } from 'node:http';

const port = Number(process.env.S0_FAKE_PORT ?? 8765);
const keepAliveMillis = Number(process.env.S0_KEEP_ALIVE_MILLIS ?? 30_000);
const requests = [];

const event = (response, name, data) => response.write(`event: ${name}\ndata: ${JSON.stringify(data)}\n\n`);
const put = (response, data) => event(response, 'put', { path: '/', data });

function open(response) {
  response.writeHead(200, {
    'Content-Type': 'text/event-stream; charset=utf-8',
    'Cache-Control': 'no-cache',
    'Access-Control-Allow-Origin': '*',
  });
}

function json(response, status, body) {
  response.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8', 'Access-Control-Allow-Origin': '*' });
  response.end(JSON.stringify(body));
}

const scenarios = {
  put: (response) => put(response, 'current'),
  close: (response, url) => {
    put(response, url.searchParams.get('auth'));
    setTimeout(() => response.end(), 500);
  },
  stall: (response) => put(response, 'then nothing'),
  keepalive: (response) => {
    put(response, 'current');
    const timer = setInterval(() => event(response, 'keep-alive', null), keepAliveMillis);
    response.on('close', () => clearInterval(timer));
  },
  cancel: (response) => {
    put(response, 'current');
    setTimeout(() => event(response, 'cancel', null), 500);
  },
  auth_revoked: (response, url) => {
    put(response, url.searchParams.get('auth'));
    if (url.searchParams.get('auth') !== 'fresh') {
      setTimeout(() => event(response, 'auth_revoked', 'credential is no longer valid'), 500);
    }
  },
  target: (response) => put(response, 'target'),
};

function handle(request, response) {
  const url = new URL(request.url, `http://${request.headers.host}`);
  if (url.pathname === '/log') return json(response, 200, requests);
  requests.push({
    method: request.method,
    path: url.pathname,
    accept: request.headers.accept,
    cacheControl: request.headers['cache-control'],
    preflightMethod: request.headers['access-control-request-method'],
    preflightHeaders: request.headers['access-control-request-headers'],
  });
  if (request.method === 'OPTIONS') {
    response.writeHead(204, {
      'Access-Control-Allow-Origin': '*',
      'Access-Control-Allow-Methods': 'GET, PATCH, PUT, POST, DELETE',
      'Access-Control-Allow-Headers': request.headers['access-control-request-headers'] ?? '',
    });
    return response.end();
  }
  const name = url.pathname.replace(/^\/s\//, '').replace(/\.json$/, '');
  if (name === 'unauthorized') return json(response, 401, { error: 'Permission denied' });
  if (name === 'redirect') {
    // Another origin, as the real server redirects to another host.
    const [host] = request.headers.host.split(':');
    response.writeHead(307, {
      Location: `http://${host}:${port + 1}/s/target.json${url.search}`,
      'Access-Control-Allow-Origin': '*',
    });
    return response.end();
  }
  const scenario = scenarios[name];
  if (!scenario) return json(response, 404, { error: 'unknown scenario' });
  open(response);
  scenario(response, url);
}

for (const listenPort of [port, port + 1]) {
  createServer(handle).listen(listenPort, '127.0.0.1', () => console.log(`fake SSE on 127.0.0.1:${listenPort}`));
}
