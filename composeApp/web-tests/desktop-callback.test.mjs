// The page which the desktop app serves to the browser after the sign-in, with its inline script.
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';
import vm from 'node:vm';

const page = readFileSync(
    new URL('../../data/authFirebase/src/jvmMain/resources/desktop-callback.html', import.meta.url),
    'utf8',
);
const script = /<script nonce="\{\{nonce\}\}">([\s\S]*)<\/script>/.exec(page)[1];

/** Runs the script in a browser with these languages, in which the app gives this answer. */
async function open(languages, answer, { before: prepare = '' } = {}) {
    const status = { textContent: '' };
    const document = { documentElement: { lang: 'en' }, getElementById: (id) => ({ status })[id] };
    const posted = [];
    let reply;
    const browser = vm.createContext({
        document,
        navigator: { languages },
        location: { hash: '#state=s&data=d', pathname: '/callback' },
        history: { replaceState: () => {} },
        fetch: (path, options) => {
            posted.push([path, options.body]);
            return new Promise((resolve, reject) => { reply = { resolve, reject }; });
        },
    });
    vm.runInContext(prepare, browser);
    vm.runInContext(script, browser);
    const before = status.textContent;
    answer(reply);
    await new Promise((resolve) => { setImmediate(resolve); });
    return { texts: [before, status.textContent], language: document.documentElement.lang, posted };
}

const taken = (reply) => reply.resolve({ ok: true });
const refused = (reply) => reply.resolve({ ok: false });
const unreachable = (reply) => reply.reject(new Error('the app has stopped waiting'));

const expected = [
    [['fr', 'de-AT', 'en'], 'de', 'Wird abgeschlossen…', 'Kehren Sie zur App zurück.',
        'Die App hat diese Anmeldung nicht angenommen. Starten Sie erneut in der App.'],
    [['ca', 'ES', 'de'], 'es', 'Terminando…', 'Vuelve a la app.',
        'La app no ha aceptado este inicio de sesión. Vuelve a empezar en la app.'],
    [['en-US', 'de'], 'en', 'Finishing…', 'Go back to the app.',
        'The app did not take this sign-in. Start again in the app.'],
    [['constructor', 'fr'], 'en', 'Finishing…', 'Go back to the app.',
        'The app did not take this sign-in. Start again in the app.'],
];

test('speaks the first of its languages which the browser prefers', async () => {
    for (const [languages, language, finishing, goBack, notTaken] of expected) {
        for (const [answer, last] of [[taken, goBack], [refused, notTaken], [unreachable, notTaken]]) {
            const shown = await open(languages, answer);

            assert.deepEqual(shown.texts, [finishing, last], languages.join());
            assert.equal(shown.language, language, languages.join());
            assert.deepEqual(shown.posted, [['/complete', 'state=s&data=d']]);
        }
    }
});

test('posts the answer in English when the browser names no languages', async () => {
    const shown = await open(undefined, taken);

    assert.deepEqual(shown.texts, ['Finishing…', 'Go back to the app.']);
    assert.equal(shown.language, 'en');
    assert.deepEqual(shown.posted, [['/complete', 'state=s&data=d']]);
});

test('posts the answer in the right language in a browser without Object.hasOwn', async () => {
    const shown = await open(['de-DE'], taken, { before: 'delete Object.hasOwn' });

    assert.deepEqual(shown.texts, ['Wird abgeschlossen…', 'Kehren Sie zur App zurück.']);
    assert.equal(shown.language, 'de');
    assert.deepEqual(shown.posted, [['/complete', 'state=s&data=d']]);
});

test('loads nothing but its answer to the app', () => {
    assert.doesNotMatch(page, /<link|<img|<script[^>]+src=|\bimport\b|https?:\/\//);
    assert.match(page, /<h1 id="status" role="status"><\/h1>/);
});
