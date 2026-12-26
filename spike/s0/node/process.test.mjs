import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { once } from 'node:events';
import { test } from 'node:test';
import { endProcess, running } from './process.mjs';

const sleeper = (script = 'setInterval(() => {}, 1000)') => spawn(process.execPath, ['-e', script], { stdio: ['ignore', 'pipe', 'ignore'] });

test('a process a signal already killed is not waited for', { timeout: 5_000 }, async () => {
  const child = sleeper();
  child.kill('SIGKILL');
  await once(child, 'exit');
  assert.equal(child.exitCode, null);
  assert.equal(running(child), false);
  await endProcess(child);
});

test('a process that ignores SIGTERM is killed', { timeout: 5_000 }, async () => {
  const child = sleeper("process.on('SIGTERM', () => {}); console.log('ready'); setInterval(() => {}, 1000)");
  await once(child.stdout, 'data');
  await endProcess(child, { term: 200 });
  assert.equal(child.signalCode, 'SIGKILL');
});

test('a binary that does not exist is not waited for', { timeout: 5_000 }, async () => {
  const child = spawn('/nowhere/binary', [], { stdio: 'ignore' });
  child.on('error', () => {});
  await endProcess(child);
});
