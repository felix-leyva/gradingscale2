import assert from 'node:assert/strict';
import { before, describe, test } from 'node:test';
import { cases } from './cases.mjs';
import { emulatorClient, loadRules } from './emulator.mjs';
import { problemsOf, runCase } from './runner.mjs';

/** One test per case of the group, in a namespace of its own, with fresh users per case. */
export function testGroup(group) {
  const namespace = `demo-gradingscale-${group}`;
  const selected = cases.filter((testCase) => testCase.group === group);

  describe(group, () => {
    before(() => loadRules(namespace));

    test('has cases', () => assert.ok(selected.length > 0));

    selected.forEach((testCase, index) => {
      test(testCase.name, async () => {
        const client = emulatorClient(namespace, `${index}-${Date.now().toString(36)}`);
        await client.seed('/config', {
          sync: { pushEnabled: true, minWriteSchema: 1, minReadSchema: 1 },
          sharing: { enabled: true, anonymousEnabled: true },
        });
        assert.deepEqual(problemsOf(await runCase(testCase, client)), []);
      });
    });
  });
}
