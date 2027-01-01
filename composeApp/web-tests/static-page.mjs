// What the tests of the static pages share: they have no script, so each holds every language in a section of its own.
import { readFileSync } from 'node:fs';

export function staticPage(name) {
    return readFileSync(new URL(`../src/accountWebResources/${name}`, import.meta.url), 'utf8');
}

export function sectionsOf(page) {
    return [...page.matchAll(/<section lang="(\w+)" id="(\w+)">([\s\S]*?)<\/section>/g)]
        .map(([, lang, id, body]) => ({ lang, id, body }));
}

export const tagsOf = (body) => [...body.matchAll(/<(\w+)/g)].map((match) => match[1]);

export const all = (body, pattern) => [...body.matchAll(pattern)].map((match) => match[1]);

/** What a reader sees: without tags, and with the line breaks of the source as single spaces. */
export const textOf = (body) => body.replace(/<[^>]*>/g, '').replace(/\s+/g, ' ').trim();
