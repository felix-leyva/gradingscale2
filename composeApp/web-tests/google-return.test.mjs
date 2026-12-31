// The page to which Google sends its answer (#279), with its script. Run: node --test composeApp/web-tests/*.test.mjs
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';
import vm from 'node:vm';
import { appAddress } from '../src/accountWebResources/google-return-app.js';
import { returnTexts } from '../src/accountWebResources/page-texts.js';

const read = (file) => readFileSync(new URL(`../src/accountWebResources/${file}`, import.meta.url), 'utf8');
// Node's vm has no import() of its own.
const script = read('google-return.js').replaceAll('import(', 'load(');

/**
 * Runs the script for an answer which the page that asked takes or not, in a browser which cannot load
 * `missing` and still waits for `loading`.
 */
async function open({
    languages = ['en'], isTaken = true, missing = [], loading = [], state = 'web.s', hostname = 'localhost',
} = {}) {
    const taps = [];
    const button = { textContent: 'GradingScale', hidden: true, addEventListener: (type, tap) => { taps.push(tap); } };
    const elements = { message: { textContent: '' }, 'without-texts': { hidden: true }, 'to-app': button };
    const document = { documentElement: { lang: 'en' }, title: 'GradingScale', getElementById: (id) => elements[id] };
    const steps = [];
    const window = { close: () => { steps.push('close'); } };
    const load = async (file) => {
        steps.push('load');
        if (missing.includes(file)) throw new TypeError('not loaded');
        if (loading.includes(file)) await new Promise(() => {});
        const module = await import(`../src/accountWebResources/${file}`);
        if (file !== './google-signin.js') return module;
        return { handOver: async () => { steps.push('page'); return isTaken; } };
    };
    vm.runInNewContext(script, {
        document,
        window,
        load,
        navigator: { languages },
        location: {
            hash: `#state=${state}&id_token=a.b.c`,
            pathname: '/google-return.html',
            hostname,
            set href(address) { steps.push(address); },
        },
        history: { replaceState: (state, title, address) => { steps.push(address); } },
    });
    await new Promise((resolve) => { setTimeout(resolve, 50); });
    return {
        steps,
        message: elements.message.textContent,
        hasFallback: !elements['without-texts'].hidden,
        language: document.documentElement.lang,
        title: document.title,
        button: button.hidden ? null : button.textContent,
        tap: () => { taps.forEach((tap) => tap()); return steps.at(-1); },
    };
}

test('the address loses the answer before anything is loaded', async () => {
    const { steps } = await open();

    assert.deepEqual(steps, ['/google-return.html', 'load', 'load', 'load', 'load', 'page', 'close']);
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

const intent = (extras, app) => `intent://google-return.invalid/answer#Intent;scheme=https;package=${app};${extras}end`;

/** The parts of an address in their order, read as Android's Intent.parseUri does. */
function partsAsAndroidReads(address) {
    const start = address.lastIndexOf('#');
    assert.ok(address.startsWith('#Intent;', start), address);
    const parts = address.slice(start + '#Intent;'.length).split(';');
    const end = parts.indexOf('end');
    assert.equal(end, parts.length - 1, address);
    return parts.slice(0, end).map((part) => {
        const equals = part.indexOf('=');
        return [part.slice(0, equals), decodeURIComponent(part.slice(equals + 1))];
    });
}

test('an answer to the app goes to the app at once and with each tap, and to no page', async () => {
    const address = intent('S.state=app.s;S.id_token=a.b.c;', 'de.felixlf.gradingscale.dev');
    for (const language of ['en', 'de', 'es']) {
        const shown = await open({ state: 'app.s', languages: [language] });

        assert.deepEqual(shown.steps, ['/google-return.html', 'load', 'load', address]);
        assert.equal(shown.button, returnTexts[language].toApp);
        assert.equal(shown.message, returnTexts[language].appDoesNotOpen);
        assert.equal(shown.hasFallback, false);
        shown.steps.length = 0;
        assert.equal(shown.tap(), address);
    }
});

test('the way to the app does not wait for the texts', async () => {
    for (const texts of [{ missing: ['./page-texts.js'] }, { loading: ['./page-texts.js'] }]) {
        const shown = await open({ state: 'app.s', ...texts });

        assert.match(shown.steps.at(-1), /^intent:/);
        assert.equal(shown.button, 'GradingScale');
        assert.equal(shown.hasFallback, false);
    }
});

test('an answer to a page shows no way to the app', async () => {
    for (const state of ['web.s', 'webapp.s', 'App.s']) {
        const shown = await open({ state, isTaken: false });

        assert.equal(shown.button, null, state);
        assert.equal(shown.steps.some((step) => step.startsWith('intent:')), false, state);
    }
});

test('only the page on this computer names the development app', () => {
    const apps = {
        'gradingscale2.web.app': 'de.felixlf.gradingscale',
        'localhost.example.com': 'de.felixlf.gradingscale',
        'example.localhost': 'de.felixlf.gradingscale',
        '': 'de.felixlf.gradingscale',
        localhost: 'de.felixlf.gradingscale.dev',
        '127.0.0.1': 'de.felixlf.gradingscale.dev',
    };
    for (const [hostname, app] of Object.entries(apps)) {
        assert.equal(appAddress('#state=app.s&id_token=a.b.c', hostname), intent('S.state=app.s;S.id_token=a.b.c;', app), hostname);
    }
});

test('the app gets the state with the token or the error, and nothing which could change the way', () => {
    const app = 'de.felixlf.gradingscale';
    const address = (fragment) => appAddress(fragment, 'gradingscale2.web.app');

    assert.equal(address('#authuser=0&state=app.s&error=access_denied&id_token=a.b.c'), intent('S.state=app.s;S.error=access_denied;', app));
    assert.equal(
        address('#state=app.s%3Bpackage%3Dcom.other%23Intent&id_token=a%26b%3Bend'),
        intent('S.state=app.s%3Bpackage%3Dcom.other%23Intent;S.id_token=a%26b%3Bend;', app),
    );
    for (const nobodys of ['#state=web.app.s&id_token=a.b.c', '#state=app.s', '#id_token=a.b.c', '#app.', '']) {
        assert.equal(address(nobodys), null, nobodys);
    }
});

test('the part which Android writes to its log holds nothing of the answer', () => {
    for (const answer of ['id_token=a.b.c', 'error=access_denied']) {
        const address = appAddress(`#state=app.s&${answer}`, 'gradingscale2.web.app');

        assert.equal(address.split('#Intent;')[0], 'intent://google-return.invalid/answer', answer);
    }
});

test('no value can end its extra or add a part, and Android reads it back as it was', () => {
    const values = ["a;b=c%d#e+f g&ü😀!~*'();package=com.other;S.x=1;end", '%3B', '#Intent;package=com.other;end', '\n\t"<>`\\'];
    for (const name of ['id_token', 'error']) {
        for (const value of values) {
            const state = `app.${value}`;
            const fragment = `#state=${encodeURIComponent(state)}&${name}=${encodeURIComponent(value)}`;
            const address = appAddress(fragment, 'gradingscale2.web.app');

            assert.deepEqual(partsAsAndroidReads(address), [
                ['scheme', 'https'],
                ['package', 'de.felixlf.gradingscale'],
                ['S.state', state],
                [`S.${name}`, value],
            ]);
            assert.equal(new URL(address).href, address);
        }
    }
});
