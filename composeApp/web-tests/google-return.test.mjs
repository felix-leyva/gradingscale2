// The page to which Google sends its answer (#279), with its script. Run: node --test composeApp/web-tests/*.test.mjs
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';
import vm from 'node:vm';
import { returnTexts } from '../src/accountWebResources/page-texts.js';

const read = (file) => readFileSync(new URL(`../src/accountWebResources/${file}`, import.meta.url), 'utf8');
// Node's vm has no import() of its own.
const script = read('google-return.js').replaceAll('import(', 'load(');

/**
 * Runs the script for an answer which the page that asked takes or not, in a browser which cannot load
 * `missing` and still waits for `loading`.
 */
async function open({ languages = ['en'], isTaken = true, missing = [], loading = [] } = {}) {
    const elements = { message: { textContent: '' }, 'without-texts': { hidden: true } };
    const document = { documentElement: { lang: 'en' }, title: 'GradingScale', getElementById: (id) => elements[id] };
    const steps = [];
    const window = { close: () => { steps.push('close'); } };
    const load = async (file) => {
        steps.push('load');
        if (missing.includes(file)) throw new TypeError('not loaded');
        if (loading.includes(file)) await new Promise(() => {});
        const module = await import(`../src/accountWebResources/${file}`);
        return file === './google-signin.js' ? { handOver: async () => isTaken } : module;
    };
    vm.runInNewContext(script, {
        document,
        window,
        load,
        navigator: { languages },
        location: { hash: '#state=web.s&id_token=a.b.c', pathname: '/google-return.html' },
        history: { replaceState: (state, title, address) => { steps.push(address); } },
    });
    await new Promise((resolve) => { setTimeout(resolve, 50); });
    return {
        steps,
        message: elements.message.textContent,
        hasFallback: !elements['without-texts'].hidden,
        language: document.documentElement.lang,
        title: document.title,
    };
}

test('the address loses the answer before anything is loaded', async () => {
    const { steps } = await open();

    assert.deepEqual(steps, ['/google-return.html', 'load', 'load', 'load', 'close']);
});

test('speaks the first of its languages which the browser prefers', async () => {
    for (const [languages, language] of [[['fr', 'de-AT', 'en'], 'de'], [['ca', 'es-419'], 'es'], [['fr'], 'en']]) {
        const texts = returnTexts[language];
        for (const isTaken of [true, false]) {
            const shown = await open({ languages, isTaken });

            assert.equal(shown.message, isTaken ? texts.canClose : texts.ended, language);
            assert.equal(shown.language, language);
            assert.equal(shown.title, texts.documentTitle);
            assert.equal(shown.hasFallback, false);
            assert.equal(shown.steps.includes('close'), isTaken);
        }
    }
});

test('says that the sign-in has ended when a module of the hand-over does not load', async () => {
    for (const file of ['./google-signin.js', './google-signin-request.js']) {
        const shown = await open({ languages: ['es'], missing: [file] });

        assert.equal(shown.message, returnTexts.es.ended, file);
        assert.equal(shown.steps.includes('close'), false, file);
    }
});

test('the window closes as soon as the answer is taken, also while the texts are still loading', async () => {
    const shown = await open({ loading: ['./page-texts.js'] });

    assert.equal(shown.steps.at(-1), 'close');
    assert.equal(shown.message, '');
    assert.equal(shown.hasFallback, false);
});

test('without its texts the page still hands the answer over, and says in all languages what to do', async () => {
    for (const isTaken of [true, false]) {
        const shown = await open({ isTaken, missing: ['./page-texts.js'] });

        assert.equal(shown.message, '');
        assert.equal(shown.hasFallback, true);
        assert.equal(shown.steps.includes('close'), isTaken);
    }
    const fallback = /<div id="without-texts" hidden>([\s\S]*?)<\/div>/.exec(read('google-return.html'))[1];
    for (const language of ['en', 'de', 'es']) assert.match(fallback, new RegExp(`<p lang="${language}">\\S`));
});
