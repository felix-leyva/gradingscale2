// Starts the real service as Cloud Run does, and keeps what it prints.
import { spawn } from 'node:child_process';
import { once } from 'node:events';
import { createServer } from 'node:net';
import { setTimeout as delay } from 'node:timers/promises';
import { fileURLToPath } from 'node:url';

const TIME_LIMIT_MS = 30_000;

export const fileOf = (name) => fileURLToPath(new URL(`../${name}`, import.meta.url));

/** Resolves once `holds()` is true; fails with `what` after the time limit. */
export async function until(what, holds) {
  const end = Date.now() + TIME_LIMIT_MS;
  while (!(await holds())) {
    if (Date.now() > end) throw new Error(`Waited in vain: ${what}`);
    await delay(20);
  }
}

export async function freePort() {
  const probe = createServer().listen(0, '127.0.0.1');
  await once(probe, 'listening');
  const { port } = probe.address();
  probe.close();
  await once(probe, 'close');
  return port;
}

const answers = (url) => fetch(url).then(() => true, () => false);

/** A program of ours with its output; `stop` resolves to its exit code. */
export async function startProgram(command, args, { url, env = {} }) {
  const program = spawn(command, args, { env: { ...process.env, ...env } });
  const output = { stdout: '', stderr: '' };
  for (const name of ['stdout', 'stderr']) program[name].setEncoding('utf8').on('data', (text) => { output[name] += text; });
  const ended = new Promise((resolve, reject) => program.once('close', resolve).once('error', reject));
  const stop = () => {
    program.kill('SIGTERM');
    return ended;
  };
  const failed = ended.then((code) => { throw new Error(`${command} ended with ${code}: ${output.stderr}`); });
  failed.catch(() => {});
  try {
    await Promise.race([until(`${command} answers`, () => answers(url)), failed]);
  } catch (error) {
    program.kill('SIGKILL');
    throw error;
  }
  return { output, stop };
}

/** `lines` are the printed lines so far. */
export async function startServer() {
  const port = await freePort();
  const url = `http://127.0.0.1:${port}/`;
  const { output, stop } = await startProgram(process.execPath, [fileOf('server.mjs')], { url, env: { PORT: String(port) } });
  return { port, url, output, stop, lines: () => output.stdout.split('\n').slice(0, -1) };
}
