// Classic WebDriver against the driver binaries the CI runners ship: chromedriver, geckodriver, safaridriver.
import { spawn } from 'node:child_process';

const capabilities = {
  chrome: (prefs) => ({ browserName: 'chrome', 'goog:chromeOptions': { args: ['--headless=new', '--no-first-run'], prefs } }),
  firefox: (prefs) => ({ browserName: 'firefox', 'moz:firefoxOptions': { args: ['-headless'], prefs } }),
  safari: () => ({ browserName: 'safari' }),
};

export async function webdriver(browser, binary, prefs = {}) {
  const port = 4600 + Math.floor(Math.random() * 300);
  const driver = spawn(binary, [browser === 'chrome' ? `--port=${port}` : '--port', ...(browser === 'chrome' ? [] : [`${port}`])], { stdio: 'ignore' });
  const base = `http://127.0.0.1:${port}`;
  const call = async (method, path, body) => {
    const response = await fetch(`${base}${path}`, { method, body: body && JSON.stringify(body), headers: { 'Content-Type': 'application/json' } });
    const { value } = await response.json();
    if (!response.ok) throw new Error(`${method} ${path}: ${value?.error} ${value?.message}`);
    return value;
  };
  for (let attempt = 0; ; attempt += 1) {
    try { await call('GET', '/status'); break; } catch (error) {
      if (attempt > 100) throw error;
      await new Promise((resolve) => setTimeout(resolve, 200));
    }
  }
  const session = await call('POST', '/session', { capabilities: { alwaysMatch: capabilities[browser](prefs) } });
  const at = `/session/${session.sessionId}`;
  return {
    version: session.capabilities.browserVersion,
    open: (url) => call('POST', `${at}/url`, { url }),
    evaluate: (expression) => call('POST', `${at}/execute/sync`, { script: `return ${expression}`, args: [] }),
    click: async (selector) => {
      const element = await call('POST', `${at}/element`, { using: 'css selector', value: selector });
      await call('POST', `${at}/element/${Object.values(element)[0]}/click`, {});
    },
    quit: async () => {
      await call('DELETE', at).catch(() => {});
      driver.kill();
    },
  };
}
