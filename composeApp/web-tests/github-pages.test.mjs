// GitHub Pages uploads the whole repository, and the account pages must not be online before accounts launch (#225).
// Delete this file together with the step of static.yml at the launch.
import assert from 'node:assert/strict';
import { existsSync, readdirSync, readFileSync } from 'node:fs';
import { test } from 'node:test';

const root = new URL('../../', import.meta.url);
const workflow = readFileSync(new URL('.github/workflows/static.yml', root), 'utf8');
const step = /^ +run: rm -r (.+)$/m.exec(workflow);
const removed = step?.[1].trim().split(/\s+/) ?? [];
const folder = 'composeApp/src/accountWebResources';

test('removes the account pages between checkout and upload', () => {
    assert.ok(step, 'static.yml has no step which removes them');
    const checkout = workflow.indexOf('uses: actions/checkout@');
    const upload = workflow.indexOf('uses: actions/upload-pages-artifact@');
    assert.ok(checkout >= 0 && checkout < step.index && step.index < upload);
});

test('uploads no account page', () => {
    const pages = readdirSync(new URL(folder, root), { recursive: true })
        .filter((file) => file.endsWith('.html'))
        .map((file) => `${folder}/${file}`);
    pages.push('data/authFirebase/src/jvmMain/resources/desktop-callback.html');

    const uploaded = pages.filter((page) => !removed.some((path) => page === path || page.startsWith(`${path}/`)));

    assert.deepEqual(uploaded, []);
});

test('removes only paths which exist, so that a moved page is noticed', () => {
    assert.deepEqual(removed.filter((path) => !existsSync(new URL(path, root))), []);
});
