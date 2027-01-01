import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { describe, test } from 'node:test';
import { languageOf, statementText, statementValues } from '../statement.mjs';

const LANGUAGES = ['en', 'de', 'es'];
const template = (language, kind) => readFileSync(new URL(`../templates/${language}/${kind}.txt`, import.meta.url), 'utf8');
const keysOf = (text) => [...text.matchAll(/\{([^}]*)\}/g)].map(([, key]) => key).sort();

const item = { type: 'rubrics', meta: { name: 'Essay', country: 'DE' }, createdAt: Date.UTC(2026, 4, 6, 12), listed: true };
const values = (language, more = {}) => statementValues(language, { items: [item], reported: false, unconfirmed: false, ...more });

describe('statement', () => {
  test('the templates hold the keys the script fills in, and the other emails none', () => {
    for (const language of LANGUAGES) {
      assert.deepEqual(keysOf(template(language, 'removal')), ['date', 'effect', 'items', 'source', 'unconfirmed'], language);
      assert.deepEqual(keysOf(template(language, 'ban')), ['date', 'items', 'source', 'unconfirmed'], language);
      for (const kind of ['receipt', 'decision']) assert.deepEqual(keysOf(template(language, kind)), [], `${language} ${kind}`);
      for (const kind of ['removal', 'ban', 'receipt', 'decision']) assert.match(template(language, kind), /^Subject: \S/);
    }
  });

  test('the rule sentences are those of the app', () => {
    for (const [language, folder] of [['en', 'values'], ['de', 'values-de'], ['es', 'values-es']]) {
      const strings = readFileSync(new URL(`../../../core/ui/src/commonMain/composeResources/${folder}/strings.xml`, import.meta.url), 'utf8');
      for (const name of ['rules_own_work', 'rules_no_people', 'rules_no_abuse', 'rules_adult']) {
        const sentence = new RegExp(`<string name="${name}">([^<]+)</string>`).exec(strings)?.[1];
        assert.ok(sentence, name);
        for (const kind of ['removal', 'ban']) assert.ok(template(language, kind).includes(`\n- ${sentence}\n`), `${language} ${kind} ${name}`);
      }
    }
  });

  test('the language follows the country', () => {
    const expected = { DE: 'de', AT: 'de', CH: 'de', ES: 'es', MX: 'es', FR: 'en', BR: 'en' };
    for (const [country, language] of Object.entries(expected)) assert.equal(languageOf(country), language, country);
    for (const other of [undefined, null, 5, 'de']) assert.equal(languageOf(other), 'en');
  });

  test('each language fills type, name, country and date', () => {
    const lines = {
      en: '- Rubric "Essay", country "DE", shared on 6 May 2026',
      de: '- Bewertungsraster "Essay", Land "DE", geteilt am 6. Mai 2026',
      es: '- Rúbrica "Essay", país "DE", compartido el 6 de mayo de 2026',
    };
    for (const language of LANGUAGES) {
      assert.ok(statementText('removal', language, values(language)).includes(`\n${lines[language]}\n`), language);
    }
  });

  test('only shares which were all in search are called public', () => {
    const waiting = { ...item, listed: false };
    const effect = (...items) => values('en', { items }).effect;
    assert.equal(effect(item, item), 'It is no longer public.');
    for (const items of [[waiting], [item, waiting], [null], []]) assert.equal(effect(...items), 'It can no longer be opened by others.');
  });

  test('the text of a share is written as it is, escaped and never filled in', () => {
    const named = (name) => statementText('removal', 'en', values('en', { items: [{ ...item, meta: { name, country: 'DE' } }] }));
    for (const name of ['{x}', '{date}', '$&', '$1']) assert.ok(named(name).includes(`- Rubric "${name}", country`), name);
    const escaped = named('Essay\u001b[2J\u202e');
    assert.doesNotMatch(escaped, /[\u001b\u202e]/);
    assert.ok(escaped.includes('Essay\\u001b[2J\\u{202e}'));
  });

  test('what is missing becomes a placeholder', () => {
    for (const nothing of [null, undefined, {}, { type: null, createdAt: 'x' }]) {
      assert.equal(values('en', { items: [nothing] }).items, '- [type?] [name?], country [country?], shared on [date?]');
    }
    assert.equal(values('en', { items: [{ ...item, type: 'toString' }] }).items.slice(0, 12), '- "toString"');
    assert.equal(values('en', { items: [] }).items, '[the shares which led to this]');
  });

  test('a key without a value is an error', () => {
    assert.throws(() => statementText('removal', 'en', { date: 'today' }), /No value for items/);
  });
});
