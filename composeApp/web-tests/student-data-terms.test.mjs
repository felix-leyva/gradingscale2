// The page with the terms for the data of students (#476). It has no script, so it holds every language.
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';
import { all, sectionsOf, staticPage, tagsOf, textOf } from './static-page.mjs';

const ADDRESS = 'gradingscaleapp@gmail.com';
const page = staticPage('student-data-terms.html');
const sections = sectionsOf(page);

test('English comes first, then German and Spanish, each linked at the top', () => {
    assert.deepEqual(sections.map((section) => [section.lang, section.id]), [['en', 'en'], ['de', 'de'], ['es', 'es']]);
    const top = page.slice(page.indexOf('<main'), page.indexOf('<section'));
    assert.deepEqual(all(top, /href="#(\w+)"/g), ['en', 'de', 'es']);
    assert.doesNotMatch(page, /<script/);
});

test('every language says as many things, in the same order of headings and paragraphs', () => {
    const [english, ...translations] = sections;
    assert.equal(tagsOf(english.body).filter((tag) => tag === 'h2').length, 7);
    for (const translation of translations) {
        assert.deepEqual(tagsOf(translation.body), tagsOf(english.body), translation.lang);
    }
});

test('the numbers, the address, the names and the links are the same in every language', () => {
    const facts = ({ body }) => ({
        numbers: all(textOf(body), /\b(\d+)\b/g),
        named: all(textOf(body), /([\w.]+@[\w.]+\.com)/g),
        companies: all(textOf(body), /(Google|Firebase|Sentry|Grading Scale)/g),
        links: all(body, /href="([^"]+)"/g),
    });
    const [english, ...translations] = sections;
    // The article, the date of the last change, the notice ahead, the backups and the error reports.
    assert.deepEqual(facts(english).numbers, ['28', '1', '2027', '30', '30', '30', '90']);
    assert.deepEqual(facts(english).named, [ADDRESS]);
    assert.equal(facts(english).links[0], 'delete-account.html');
    for (const translation of translations) assert.deepEqual(facts(translation), facts(english), translation.lang);
});

test('the operator is named in the privacy policy, never here', () => {
    assert.doesNotMatch(page, /felix|leyva/i);
});

test('the version is the one the app asks teachers to accept', () => {
    const source = '../../core/domain/src/commonMain/kotlin/de/felixlf/gradingscale2/entities/sync/StudentDataTerms.kt';
    const versions = all(readFileSync(new URL(source, import.meta.url), 'utf8'), /const val VERSION = (\d+)/g);
    assert.equal(versions.length, 1);
    assert.deepEqual(all(page, /<main data-terms-version="(\d+)">/g), versions);
});

test('the privacy policy is the one the app opens', () => {
    const source = '../../core/ui/src/commonMain/kotlin/de/felixlf/gradingscale2/uicomponents/RememberOpenPrivacyPolicy.kt';
    const [address] = all(readFileSync(new URL(source, import.meta.url), 'utf8'), /PRIVACY_POLICY_URL = "([^"]+)"/g);
    for (const { lang, body } of sections) assert.ok(body.includes(`href="${address}"`), lang);
});
