// The text of a statement of reasons (DSA Art. 17): the language, the phrases the script fills in, and the template.
// `{…}` in a template is filled here, `[…]` is left to the owner.
import { readFileSync } from 'node:fs';
import { printable } from './show.mjs';

const GERMAN = ['DE', 'AT', 'CH'];
const SPANISH = ['ES', 'AR', 'BO', 'CL', 'CO', 'CR', 'CU', 'DO', 'EC', 'GT', 'HN', 'MX', 'NI', 'PA', 'PE', 'PR', 'PY', 'SV', 'UY', 'VE'];

const PHRASES = {
  en: {
    locale: 'en-GB',
    types: { gradeScales: 'Grade scale', rubrics: 'Rubric' },
    line: (type, name, country, date) => `- ${type} ${name}, country ${country}, shared on ${date}`,
    noItems: '[the shares which led to this]',
    reported: 'after a report we received about your sharing',
    unreported: '[after a notice we received / in our own check]',
    wasPublic: 'It is no longer public.',
    wasUnlisted: 'It can no longer be opened by others.',
    unconfirmed: 'If this was not you, you can ignore this email.',
  },
  de: {
    locale: 'de-DE',
    types: { gradeScales: 'Notenschlüssel', rubrics: 'Bewertungsraster' },
    line: (type, name, country, date) => `- ${type} ${name}, Land ${country}, geteilt am ${date}`,
    noItems: '[die geteilten Einträge, die dazu geführt haben]',
    reported: 'nach einer Meldung zu dem, was Sie geteilt haben',
    unreported: '[nach einer Meldung, die wir erhalten haben / bei einer eigenen Prüfung]',
    wasPublic: 'Es ist nicht mehr öffentlich.',
    wasUnlisted: 'Andere können es nicht mehr öffnen.',
    unconfirmed: 'Wenn Sie das nicht waren, können Sie diese E-Mail ignorieren.',
  },
  es: {
    locale: 'es-ES',
    types: { gradeScales: 'Escala de notas', rubrics: 'Rúbrica' },
    line: (type, name, country, date) => `- ${type} ${name}, país ${country}, compartido el ${date}`,
    noItems: '[lo compartido que llevó a esto]',
    reported: 'tras recibir un aviso sobre lo que has compartido',
    unreported: '[tras recibir un aviso / en una revisión propia]',
    wasPublic: 'Ya no es público.',
    wasUnlisted: 'Otras personas ya no pueden abrirlo.',
    unconfirmed: 'Si no fuiste tú, puedes ignorar este correo.',
  },
};

/** Of the country a share names, because the app stores no language with it. */
export function languageOf(country) {
  if (GERMAN.includes(country)) return 'de';
  return SPANISH.includes(country) ? 'es' : 'en';
}

function dateIn(language, millis) {
  const date = new Date(typeof millis === 'number' ? millis : NaN);
  if (Number.isNaN(date.getTime())) return '[date?]';
  return new Intl.DateTimeFormat(PHRASES[language].locale, { dateStyle: 'long' }).format(date);
}

const orBlank = (value, blank) => (value === undefined || value === null ? blank : printable(value));

function itemLine(language, item) {
  const { types, line } = PHRASES[language];
  const type = Object.hasOwn(types, String(item?.type)) ? types[item.type] : orBlank(item?.type, '[type?]');
  return line(type, orBlank(item?.meta?.name, '[name?]'), orBlank(item?.meta?.country, '[country?]'), dateIn(language, item?.createdAt));
}

/**
 * The values of both templates. `reported`: a report is on file, `unconfirmed`: the address may be a stranger's. Only
 * shares which are all in search are called public: a waiting or unlisted one never was.
 */
export function statementValues(language, { items, reported, unconfirmed, now = Date.now() }) {
  const phrases = PHRASES[language];
  return {
    date: dateIn(language, now),
    items: items.map((item) => itemLine(language, item)).join('\n') || phrases.noItems,
    source: reported ? phrases.reported : phrases.unreported,
    effect: items.length > 0 && items.every((item) => item?.listed === true) ? phrases.wasPublic : phrases.wasUnlisted,
    unconfirmed: unconfirmed ? `\n${phrases.unconfirmed}\n` : '',
  };
}

/** One pass, and the result is not looked at again: the name of a share may itself hold `{x}` or `$&`. */
export function statementText(kind, language, values) {
  const template = readFileSync(new URL(`templates/${language}/${kind}.txt`, import.meta.url), 'utf8');
  return template.trimEnd().replace(/\{([a-z]+)\}/g, (_, key) => {
    if (!Object.hasOwn(values, key)) throw new Error(`No value for ${key}`);
    return values[key];
  });
}
