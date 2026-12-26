// Does an https page reach http://127.0.0.1? (architecture 13.4)
//   loopback.mjs bidi                      the local Firefox, default and HTTPS-Only mode
//   loopback.mjs webdriver <name> <binary> chrome, firefox or safari on a CI runner
import { createServer } from 'node:http';
import { bidiFirefox } from './bidi-firefox.mjs';
import { webdriver } from './webdriver.mjs';

const seen = [];
const callbackPage = `<!doctype html><title>loopback</title><script>
  fetch('/result' + location.search, { method: 'POST', body: location.hash });
</script>`;

const server = createServer(async (request, response) => {
  const url = new URL(request.url, 'http://127.0.0.1');
  let body = '';
  for await (const chunk of request) body += chunk;
  seen.push({
    method: request.method,
    path: url.pathname,
    way: url.searchParams.get('way'),
    body,
    origin: request.headers.origin,
    mode: request.headers['sec-fetch-mode'],
    site: request.headers['sec-fetch-site'],
  });
  response.setHeader('Access-Control-Allow-Origin', '*');
  response.setHeader('Access-Control-Allow-Private-Network', 'true');
  response.setHeader('Access-Control-Allow-Local-Network', 'true');
  response.setHeader('Content-Type', 'text/html');
  response.end(url.pathname === '/callback' ? callbackPage : 'ok');
});
await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
const loopback = `http://127.0.0.1:${server.address().port}`;

const sleep = (millis) => new Promise((resolve) => setTimeout(resolve, millis));
const until = async (found, millis = 10_000) => {
  for (const end = Date.now() + millis; Date.now() < end; await sleep(100)) {
    const value = found();
    if (value) return value;
  }
  return null;
};

/** What the listener saw of one way in: the page load, and the fragment posted back. */
async function arrived(way, fragment) {
  const load = await until(() => seen.find((r) => r.way === way && r.path === '/callback'));
  const posted = load && (await until(() => seen.find((r) => r.way === way && r.path === '/result')));
  return {
    loaded: Boolean(load),
    fragmentPostedBack: posted?.body === fragment,
    requestHeaders: load ? `sec-fetch-site=${load.site} sec-fetch-mode=${load.mode}` : 'none',
  };
}

async function probe(browser, label) {
  const results = [];
  const page = 'https://example.com/';
  const target = (way) => `${loopback}/callback?way=${way}#s0-${way}-fragment`;

  await browser.open(page);
  await browser.evaluate(`(location.assign(${JSON.stringify(target('navigation'))}), true)`);
  results.push({ way: 'top-level navigation by the page', ...(await arrived('navigation', '#s0-navigation-fragment')) });

  await browser.open(page);
  await browser.evaluate(`(() => {
    const button = document.createElement('button');
    button.id = 's0';
    button.style.cssText = 'position:fixed;top:0;left:0';
    button.textContent = 'open';
    button.onclick = () => { window.open(${JSON.stringify(target('open'))}); };
    document.body.append(button);
    return true;
  })()`);
  await browser.click('#s0');
  results.push({ way: 'window.open on a click', ...(await arrived('open', '#s0-open-fragment')) });

  await browser.open(page);
  await browser.evaluate(`(window.s0 = 'pending', fetch(${JSON.stringify(`${loopback}/fetch?way=fetch`)})
    .then((r) => { window.s0 = 'status ' + r.status; }, (e) => { window.s0 = 'refused: ' + e.message; }), true)`);
  await sleep(5_000);
  results.push({ way: 'fetch', outcome: await browser.evaluate('window.s0'), reachedListener: seen.some((r) => r.way === 'fetch') });

  for (const result of results) console.log(`S0 loopback ${label} ${JSON.stringify(result)}`);
  seen.length = 0;
}

async function httpsOnlyActive(browser) {
  await browser.open('http://example.com/');
  return (await browser.evaluate('location.protocol')) === 'https:';
}

const [kind, name, binary] = process.argv.slice(2);
const httpsOnly = { 'dom.security.https_only_mode': true };
const modes = kind === 'bidi' || name === 'firefox' ? [['default', {}], ['HTTPS-Only', httpsOnly]] : [['default', {}]];
let failed = false;
for (const [mode, prefs] of modes) {
  let browser;
  try {
    browser = kind === 'bidi' ? await bidiFirefox(prefs) : await webdriver(name, binary, prefs);
    const label = `${kind === 'bidi' ? 'firefox' : name} ${browser.version} ${mode}`;
    if (mode === 'HTTPS-Only') {
      const active = await httpsOnlyActive(browser);
      console.log(`S0 loopback ${label} control http://example.com upgraded to https: ${active}`);
      if (!active) throw new Error('HTTPS-Only mode was not active: the run is void');
    }
    await probe(browser, label);
  } catch (error) {
    failed = true;
    console.log(`S0 loopback ${name ?? 'firefox'} ${mode} NOT MEASURED: ${error.message}`);
  } finally {
    await browser?.quit();
  }
}
server.close();
process.exitCode = failed ? 1 : 0;
