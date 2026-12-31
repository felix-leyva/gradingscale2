// The texts of the web app's own pages. Run: node --test composeApp/web-tests/*.test.mjs
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';
import * as pageTexts from '../src/accountWebResources/page-texts.js';
import { appString } from './app-strings.mjs';

const { languageOf, returnTexts, signInTexts } = pageTexts;
const read = (file) => readFileSync(new URL(`../src/accountWebResources/${file}`, import.meta.url), 'utf8');
const placeholders = (text) => (text.match(/\{[^}]*\}/g) ?? []).sort();

// Every export which is not a function holds the texts of one page.
const pages = Object.entries(pageTexts).filter(([, value]) => typeof value === 'object');

test('the first language which the pages have wins, by its primary subtag', () => {
    const cases = [
        [['fr', 'de-AT', 'en'], 'de'],
        [['fr-DE', 'es-419', 'de'], 'es'],
        [['en-GB', 'de', 'es'], 'en'],
        [['ES-es'], 'es'],
        // Neither the region nor the start of another language's tag counts.
        [['fr-ES', 'und-DE', 'deu', 'est'], 'en'],
        [['fr', 'it'], 'en'],
        [[], 'en'],
        [undefined, 'en'],
    ];
    for (const [preferred, language] of cases) assert.equal(languageOf(preferred), language, String(preferred));
});

test('every page has the same texts, with the same placeholders, in all three languages', () => {
    assert.ok(pages.length > 0);
    for (const [page, texts] of pages) {
        assert.deepEqual(Object.keys(texts).sort(), ['de', 'en', 'es'], page);
        const keys = Object.keys(texts.en).sort();
        for (const [language, entries] of Object.entries(texts)) {
            assert.deepEqual(Object.keys(entries).sort(), keys, `${page} ${language}`);
            for (const key of keys) {
                assert.ok(entries[key].trim(), `${page} ${language} ${key}`);
                assert.deepEqual(placeholders(entries[key]), placeholders(texts.en[key]), `${page} ${language} ${key}`);
            }
        }
    }
});

test('a button of the app which the sign-in page names is the exact app string', () => {
    for (const language of ['en', 'de', 'es']) {
        const texts = signInTexts[language];
        const google = appString(language, 'account_continue_google');
        assert.equal(texts.google, google, language);
        assert.ok(texts.openFromApp.includes(google), language);
        assert.equal(texts.codeLabel, appString(language, 'account_browser_code'), language);
    }
});

test('each script asks for every text of its page and for no other', () => {
    for (const [script, texts] of [['desktop-signin.js', signInTexts], ['google-return.js', returnTexts]]) {
        const used = new Set([...read(script).matchAll(/(?<![\w-])texts\.(\w+)/g)].map((match) => match[1]));
        assert.deepEqual([...used].sort(), Object.keys(texts.en).sort(), script);
    }
});

test('no page shows a text of one language before its script runs', () => {
    for (const page of ['desktop-signin.html', 'google-return.html']) {
        const html = read(page);
        const shown = html.slice(html.indexOf('<body>'))
            .replace(/<!--[\s\S]*?-->|<noscript>[\s\S]*?<\/noscript>|<div id="without-texts" hidden>[\s\S]*?<\/div>|<button [^>]*hidden>GradingScale<\/button>/g, '');

        assert.equal(shown.replace(/<[^>]*>/g, ' ').trim(), 'GradingScale', page);
        assert.match(html, /<title>GradingScale<\/title>/, page);
        for (const language of ['en', 'de', 'es']) {
            assert.match(html, new RegExp(`<noscript>[\\s\\S]*<p lang="${language}">`), page);
        }
    }
});
