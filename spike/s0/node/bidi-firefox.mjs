// The local Firefox through WebDriver BiDi, with Node's own WebSocket and no driver binary.
import { startFirefox } from './firefox.mjs';

export async function bidiFirefox(prefs) {
  const { firefox, stop } = await startFirefox(['--remote-debugging-port=0', 'about:blank'], prefs, { stderr: 'pipe' });
  const endpoint = await new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error('Firefox did not open its remote agent')), 60_000);
    firefox.stderr.on('data', (chunk) => {
      const match = /WebDriver BiDi listening on (ws:\/\/\S+)/.exec(String(chunk));
      if (match) { clearTimeout(timer); resolve(match[1]); }
    });
  });
  const socket = new WebSocket(`${endpoint}/session`);
  await new Promise((resolve, reject) => { socket.onopen = resolve; socket.onerror = reject; });
  const pending = new Map();
  let lastId = 0;
  socket.onmessage = ({ data }) => {
    const message = JSON.parse(data);
    pending.get(message.id)?.(message);
    pending.delete(message.id);
  };
  const send = (method, params) => new Promise((resolve, reject) => {
    const id = ++lastId;
    const timer = setTimeout(() => reject(new Error(`${method}: no answer within 30 s`)), 30_000);
    pending.set(id, (message) => {
      clearTimeout(timer);
      if (message.type === 'error') reject(new Error(`${method}: ${message.message}`));
      else resolve(message.result);
    });
    socket.send(JSON.stringify({ id, method, params }));
  });
  const session = await send('session.new', { capabilities: {} });
  const { contexts } = await send('browsingContext.getTree', {});
  const context = contexts[0].context;
  const raw = (expression) => send('script.evaluate', { expression, target: { context }, awaitPromise: true });
  return {
    version: session.capabilities.browserVersion,
    open: (url) => send('browsingContext.navigate', { context, url, wait: 'complete' }),
    /** Runs as the page's own script; the result has to be a string, number or boolean. */
    evaluate: async (expression) => {
      const result = await raw(expression);
      if (result.type !== 'success') throw new Error(result.exceptionDetails?.text ?? 'script failed');
      return result.result.value;
    },
    /** A real click, which `window.open` needs. */
    click: async (selector) => {
      const element = (await raw(`document.querySelector(${JSON.stringify(selector)})`)).result;
      await send('input.performActions', {
        context,
        actions: [{ type: 'pointer', id: 'mouse', actions: [
          { type: 'pointerMove', x: 0, y: 0, origin: { type: 'element', element: { sharedId: element.sharedId } } },
          { type: 'pointerDown', button: 0 },
          { type: 'pointerUp', button: 0 },
        ] }],
      });
    },
    quit: async () => { socket.close(); await stop(); },
  };
}
