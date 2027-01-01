// The page with the terms of sharing and sync (#467). It has no script, so it holds every language.
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';
import { appString } from './app-strings.mjs';
import { all, sectionsOf, staticPage, tagsOf, textOf } from './static-page.mjs';

const ADDRESS = 'gradingscaleapp@gmail.com';
const page = staticPage('sharing-terms.html');
const sections = sectionsOf(page);
const sharingRule = readFileSync(new URL(
    '../../feature/sharing/impl/src/commonMain/kotlin/de/felixlf/gradingscale2/features/sharing/SharingRule.kt',
    import.meta.url,
), 'utf8');

test('English comes first, then German and Spanish, each linked at the top', () => {
    assert.deepEqual(sections.map((section) => [section.lang, section.id]), [['en', 'en'], ['de', 'de'], ['es', 'es']]);
    const top = page.slice(page.indexOf('<main>'), page.indexOf('<section'));
    assert.deepEqual(all(top, /href="#(\w+)"/g), ['en', 'de', 'es']);
    assert.doesNotMatch(page, /<script/);
});

test('each language leads from its top to its own part about reports', () => {
    for (const { lang, body } of sections) {
        assert.deepEqual(all(body, /href="#([\w-]+)"/g), [`report-${lang}`], lang);
        assert.deepEqual(all(body, /<h2 id="([^"]+)"/g), [`report-${lang}`], lang);
        assert.equal(all(page, new RegExp(`id="(report-${lang})"`, 'g')).length, 1, lang);
    }
});

test('every language says as many things, in the same order of headings, paragraphs and items', () => {
    const [english, ...translations] = sections;
    assert.equal(tagsOf(english.body).filter((tag) => tag === 'li').length, 23);
    for (const translation of translations) {
        assert.deepEqual(tagsOf(translation.body), tagsOf(english.body), translation.lang);
    }
});

test('the numbers, the address and the links are the same in every language', () => {
    const facts = ({ body }) => ({
        numbers: all(textOf(body), /\b(\d+)\b/g),
        mail: all(body, /href="mailto:([^?"]+)\?/g),
        named: all(textOf(body), /(\S+@\S+\.com)/g),
        links: all(body, /href="(https:[^"]+|[\w-]+\.html)"/g),
    });
    const [english, ...translations] = sections;
    // Not the whole list: the date of the last change is among them.
    assert.deepEqual(facts(english).numbers.filter((number) => number === '18'), ['18', '18']);
    assert.deepEqual(facts(english).mail, [ADDRESS]);
    assert.deepEqual(facts(english).named, [ADDRESS, ADDRESS, ADDRESS]);
    assert.equal(facts(english).links[1], 'delete-account.html');
    for (const translation of translations) assert.deepEqual(facts(translation), facts(english), translation.lang);
});

test('the privacy policy is the one the app opens', () => {
    const source = '../../core/ui/src/commonMain/kotlin/de/felixlf/gradingscale2/uicomponents/RememberOpenPrivacyPolicy.kt';
    const [address] = all(readFileSync(new URL(source, import.meta.url), 'utf8'), /PRIVACY_POLICY_URL = "([^"]+)"/g);
    for (const { lang, body } of sections) assert.ok(body.includes(`href="${address}"`), lang);
});

test('the sharing rules are what the app shows before a teacher accepts them, word for word', () => {
    const keys = all(sharingRule, /Res\.string\.(rules_\w+)/g);
    assert.equal(keys.length, 7);
    for (const { lang, body } of sections) {
        const list = body.slice(body.indexOf('<ul>'), body.indexOf('</ul>'));
        const shown = all(list, /<li>([\s\S]*?)<\/li>/g).map(textOf);
        const accepted = [...keys.map((key) => appString(lang, key)), `${appString(lang, 'rules_contact')} ${ADDRESS}`];
        assert.deepEqual(shown, accepted, lang);
        assert.equal(textOf(all(body, /<h2>([^<]*)<\/h2>/g)[0]), appString(lang, 'rules_title'));
    }
});

test('the words of the app which the page names are the exact app strings', () => {
    for (const { lang, body } of sections) {
        const text = textOf(body);
        const quoted = lang === 'de' ? (word) => `„${word}“` : (word) => `“${word}”`;
        const report = text.slice(text.lastIndexOf(appString(lang, 'rules_contact')));
        assert.ok(report.includes(quoted(appString(lang, 'moderation_action'))), lang);
        assert.ok(report.includes(quoted(appString(lang, 'shared_by').replace('%1$s', '').trim())), lang);
        assert.ok(text.includes(appString(lang, 'account_age')), lang);
    }
});

test('the mail has its subject and asks for everything a report needs, in each language', () => {
    const mails = sections.map(({ body }) => {
        const [subject, text] = all(body, /\?(subject=[^"]+)"/g)[0].split('&amp;')
            .map((field) => decodeURIComponent(field.slice(field.indexOf('=') + 1)));
        return { subject, parts: text.split('\r\n\r\n') };
    });
    assert.deepEqual(mails, [
        {
            subject: 'Report illegal content in Grading Scale',
            parts: [
                'Why it is illegal:',
                'Which item (name, grade scale or rubric, country, city, subject, "Shared by"):',
                'My name:',
                'I believe in good faith that this information is correct and complete.',
            ],
        },
        {
            subject: 'Illegalen Inhalt in Grading Scale melden',
            parts: [
                'Warum er illegal ist:',
                'Welcher Inhalt (Name, Notenschlüssel oder Raster, Land, Ort, Fach, „Geteilt von“):',
                'Mein Name:',
                'Ich bin in gutem Glauben davon überzeugt, dass diese Angaben richtig und vollständig sind.',
            ],
        },
        {
            subject: 'Denunciar contenido ilegal en Grading Scale',
            parts: [
                'Por qué es ilegal:',
                'Qué contenido (nombre, escala de notas o rúbrica, país, ciudad, asignatura, “Compartido por”):',
                'Mi nombre:',
                'Creo de buena fe que esta información es correcta y completa.',
            ],
        },
    ]);
});
