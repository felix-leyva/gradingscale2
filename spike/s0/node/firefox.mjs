// Starts Firefox headless with a profile of its own and returns a function that ends it.
import { spawn } from 'node:child_process';
import { mkdtemp, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

const quiet = {
  'browser.shell.checkDefaultBrowser': false,
  'browser.aboutwelcome.enabled': false,
  'browser.startup.homepage_override.mstone': 'ignore',
  'datareporting.policy.dataSubmissionEnabled': false,
};

export async function startFirefox(args, prefs = {}) {
  const profile = await mkdtemp(join(tmpdir(), 's0-firefox-'));
  const lines = Object.entries({ ...quiet, ...prefs }).map(([name, value]) => `user_pref(${JSON.stringify(name)}, ${JSON.stringify(value)});`);
  await writeFile(join(profile, 'user.js'), lines.join('\n'));
  const firefox = spawn(process.env.S0_FIREFOX ?? 'firefox', ['--headless', '--no-remote', '--profile', profile, ...args], {
    stdio: ['ignore', 'pipe', 'pipe'],
  });
  const stop = async () => {
    if (firefox.exitCode === null) {
      const gone = new Promise((resolve) => firefox.once('exit', resolve));
      firefox.kill('SIGTERM');
      await gone;
    }
    await rm(profile, { recursive: true, force: true, maxRetries: 10, retryDelay: 200 });
  };
  return { firefox, stop };
}
