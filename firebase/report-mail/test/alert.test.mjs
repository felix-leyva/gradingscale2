import assert from 'node:assert/strict';
import { readdirSync, readFileSync } from 'node:fs';
import { describe, test } from 'node:test';
import { fileOf, startServer, until } from './support.mjs';

const textOf = (name) => readFileSync(fileOf(name), 'utf8');
const alert = JSON.parse(textOf('alert.json'));
const seconds = (duration) => Number(/^(\d+)s$/.exec(duration)[1]);

const FILTER = 'resource.type="cloud_run_revision" AND resource.labels.service_name="report-mail" '
  + 'AND log_id("run.googleapis.com/stdout") AND jsonPayload.signal="shared-content-to-review"';

describe('alert', () => {
  test('matches the line of the service and nothing else', async () => {
    assert.equal(alert.combiner, 'OR');
    assert.deepEqual(alert.conditions.map(({ conditionMatchedLog }) => conditionMatchedLog), [{ filter: FILTER }]);

    const server = await startServer();
    await fetch(server.url, { method: 'POST' });
    await until('the line', () => server.lines().length > 0);
    await server.stop();
    assert.equal(JSON.parse(server.lines()[0]).signal, /jsonPayload\.signal="([^"]+)"/.exec(FILTER)[1]);
  });

  test('sends at most one mail in two hours and closes by itself', () => {
    assert.deepEqual(alert.alertStrategy, { notificationRateLimit: { period: '7200s' }, autoClose: '1800s' });
    // Google sends 20 mails a day for one policy. Were the window shorter, somebody could use them up, and the
    // reports after them would be lost in silence.
    assert.ok(seconds(alert.alertStrategy.notificationRateLimit.period) * 20 > 24 * 60 * 60);
  });

  test('the mail is readable and names commands which exist', () => {
    const { subject, mimeType, content } = alert.documentation;
    assert.equal(mimeType, 'text/markdown');
    assert.ok(Buffer.byteLength(subject) < 255);
    const named = [...content.matchAll(/node review\.mjs (\S+) --env production`/g)].map(([, command]) => command);
    assert.deepEqual(named, ['list', 'reports', 'review']);
    const known = /export const commands = \{([^}]*)\}/.exec(textOf('../review/review.mjs'))[1].split(',').map((entry) => entry.split(':')[0].trim());
    for (const command of named) assert.ok(known.includes(command), command);
    assert.ok(textOf('README.md').includes('\n## Muchos correos\n'), 'the section which the mail names');
  });

  test('no trigger for anything that is deleted', () => {
    const lines = textOf('triggers.txt').split('\n');
    assert.equal(lines.pop(), '', 'the shell skips a last line without an end');
    // `written` includes deleting: the takedown of a share with many reports would be refused.
    for (const line of lines) assert.match(line, /^[a-z-]+ google\.firebase\.database\.ref\.v1\.(created|updated) shared\/v1\/[A-Za-z/*]+$/);
  });

  test('names no project, address or person', () => {
    for (const secret of ['@', 'projects/', 'firebaseio', 'firebasedatabase.app']) assert.ok(!JSON.stringify(alert).includes(secret), secret);
    const files = readdirSync(fileOf('.'), { recursive: true, withFileTypes: true })
      .filter((entry) => entry.isFile() && !entry.parentPath.includes('node_modules'));
    assert.ok(files.length > 8, 'the folder is read');
    for (const { parentPath, name } of files) {
      const text = readFileSync(`${parentPath}/${name}`, 'utf8').replaceAll('alerting-noreply@google.com', '');
      assert.doesNotMatch(text, /[\w.+-]@[\w-]+\.[a-z]/, `${name}: an email address`);
      assert.doesNotMatch(text, /projects\/(?!demo-)[a-z0-9]/, `${name}: a project`);
      assert.doesNotMatch(text, /[a-z0-9]\.(firebaseio\.com|firebasedatabase\.app)/, `${name}: a database`);
    }
  });
});
