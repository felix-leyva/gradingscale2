import assert from 'node:assert/strict';
import { mkdtemp, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { test } from 'node:test';
import { PACKAGE, PLATFORMS, checkInputs } from './preflight.mjs';

async function inputs(t) {
  const directory = await mkdtemp(join(tmpdir(), 's0-preflight-'));
  t.after(() => rm(directory, { recursive: true, force: true }));
  for (const file of ['s0-jvm.jar', 'index.html', 's0.js']) await writeFile(join(directory, file), '');
  return { out: join(directory, 'log'), 'jvm-libs': directory, 'web-dist': directory, 'android-serial': 'emulator-5590' };
}

const exec = async () => ({ stdout: `instrumentation:${PACKAGE}.test/androidx.test.runner.AndroidJUnitRunner\n` });

test('everything present passes', async (t) => {
  await checkInputs({ rehearse: false, platforms: PLATFORMS, options: await inputs(t), exec });
});

test('the real run refuses to start without all three listeners', async (t) => {
  const options = await inputs(t);
  await assert.rejects(() => checkInputs({ rehearse: false, platforms: [], options, exec }), /needs --agents/);
  await assert.rejects(() => checkInputs({ rehearse: false, platforms: ['desktop', 'web'], options, exec }), /needs --agents/);
});

test('wrong directories, serial, output or a missing test package are named', async (t) => {
  const options = await inputs(t);
  const problems = async (change, run = exec) => checkInputs({ rehearse: false, platforms: PLATFORMS, options: { ...options, ...change }, exec: run });
  await assert.rejects(() => problems({ 'jvm-libs': '/nowhere' }), /s0-jvm\.jar/);
  await assert.rejects(() => problems({ 'web-dist': undefined }), /index\.html/);
  await assert.rejects(() => problems({ 'android-serial': '0123456789' }), /emulator/);
  await assert.rejects(() => problems({ out: undefined }), /--out/);
  await assert.rejects(() => problems({ out: '/nowhere/log' }), /--out/);
  await assert.rejects(() => problems({}, async () => ({ stdout: '' })), /test package/);
  await assert.rejects(() => problems({}, async () => { throw new Error('no device'); }), /test package/);
});
