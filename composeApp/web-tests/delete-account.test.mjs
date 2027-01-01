// The page where people ask for the deletion of their account. It has no script, so it holds every language.
import assert from 'node:assert/strict';
import { test } from 'node:test';
import { appString } from './app-strings.mjs';
import { all, sectionsOf, staticPage, tagsOf, textOf } from './static-page.mjs';

const page = staticPage('delete-account.html');
const sections = sectionsOf(page);

test('English comes first, then German and Spanish, each linked at the top', () => {
    assert.deepEqual(sections.map((section) => [section.lang, section.id]), [['en', 'en'], ['de', 'de'], ['es', 'es']]);
    const top = page.slice(page.indexOf('<main>'), page.indexOf('<section'));
    assert.deepEqual(all(top, /href="#(\w+)"/g), ['en', 'de', 'es']);
    assert.doesNotMatch(page, /<script/);
});

test('every language says as many things, in the same order of headings, paragraphs and items', () => {
    const [english, ...translations] = sections;
    assert.equal(tagsOf(english.body).filter((tag) => tag === 'li').length, 9);
    for (const translation of translations) {
        assert.deepEqual(tagsOf(translation.body), tagsOf(english.body), translation.lang);
    }
});

test('the numbers, the address and the privacy policy are the same in every language', () => {
    const facts = ({ body }) => ({
        numbers: all(body.replace(/<[^>]*>/g, ' '), /\b(\d+)\b/g),
        mail: all(body, /href="mailto:([^?"]+)\?/g),
        links: all(body, /href="(https:[^"]+)"/g),
    });
    const [english, ...translations] = sections;
    assert.deepEqual(facts(english).numbers, ['30', '180']);
    for (const translation of translations) assert.deepEqual(facts(translation), facts(english), translation.lang);
});

test('each language has its own subject of the mail', () => {
    const subjects = sections.map(({ body }) => decodeURIComponent(all(body, /\?subject=([^"]+)"/g)[0]));
    assert.deepEqual(subjects, [
        'Delete my Grading Scale account',
        'Mein Grading-Scale-Konto löschen',
        'Eliminar mi cuenta de Grading Scale',
    ]);
});

test('what is deleted includes the record of the accepted terms, by the name the app gives them', () => {
    for (const { lang, body } of sections) {
        const [deleted] = all(body, /<h2>[^<]*<\/h2>\s*<p>([\s\S]*?)<\/p>/g);
        const terms = appString(lang, 'account_student_terms');
        assert.ok(textOf(deleted).toLowerCase().includes(terms.toLowerCase()), lang);
    }
});

test('the menu entry of the app which the page names is the exact app string', () => {
    for (const { lang, body } of sections) {
        const text = body.replace(/\s+/g, ' ');
        assert.ok(text.includes(appString(lang, 'account_delete_entry')), lang);
    }
});
