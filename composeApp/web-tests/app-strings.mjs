// The strings of the app, for the pages which name its buttons.
import { readFileSync } from 'node:fs';

export function appString(language, name) {
    const folder = language === 'en' ? 'values' : `values-${language}`;
    const file = new URL(`../../core/ui/src/commonMain/composeResources/${folder}/strings.xml`, import.meta.url);
    const found = new RegExp(`<string name="${name}">([^<]*)</string>`).exec(readFileSync(file, 'utf8'));
    if (!found) throw new Error(`no string ${name} in ${folder}`);
    return found[1];
}
