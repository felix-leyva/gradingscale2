// Everything the listeners need, checked before a single user exists: the real run happens once.
import { execFile } from 'node:child_process';
import { access, appendFile, readdir } from 'node:fs/promises';
import { join } from 'node:path';
import { promisify } from 'node:util';

export const PLATFORMS = ['desktop', 'web', 'android'];
export const PACKAGE = 'de.felixlf.gradingscale2.spike.s0';

const run = (file, args) => promisify(execFile)(file, args, { timeout: 30_000 });

export async function checkInputs({ rehearse, platforms, options, exec = run }) {
  const problems = [];
  const need = async (problem, check) => {
    try {
      if ((await check()) === false) problems.push(problem);
    } catch {
      problems.push(problem);
    }
  };

  await need('--out has to name a writable file', () => appendFile(options.out, ''));
  if (!rehearse) await need(`the real run needs --agents ${PLATFORMS}`, () => PLATFORMS.every((name) => platforms.includes(name)));
  await need(`--agents knows only ${PLATFORMS}`, () => platforms.every((name) => PLATFORMS.includes(name)));
  if (platforms.includes('desktop')) {
    await need('--jvm-libs holds no s0-jvm.jar (run :spike:s0:s0JvmLibs)', async () => (await readdir(options['jvm-libs'])).includes('s0-jvm.jar'));
    await need('java does not run', () => exec('java', ['-version']));
  }
  if (platforms.includes('web')) {
    for (const file of ['index.html', 's0.js']) await need(`--web-dist holds no ${file}`, () => access(join(options['web-dist'], file)));
    await need('firefox does not run', () => exec(process.env.S0_FIREFOX ?? 'firefox', ['--version']));
  }
  if (platforms.includes('android')) {
    const serial = options['android-serial'];
    if (!/^emulator-\d+$/.test(serial ?? '')) {
      problems.push('--android-serial has to name an emulator');
    } else {
      await need(`${serial} does not list the test package (boot it and install the test APK)`, async () => {
        const { stdout } = await exec('adb', ['-s', serial, 'shell', 'pm', 'list', 'instrumentation']);
        return stdout.includes(`${PACKAGE}.test/`);
      });
    }
  }
  if (problems.length) throw new Error(`Not ready, nothing was changed: ${problems.join('; ')}`);
}
