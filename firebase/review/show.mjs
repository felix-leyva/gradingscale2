// Database text on a terminal. Anyone can write it, so every value from the database is printed through here.
const UNSAFE = /[\u007f-\u009f\p{Cf}\p{Zl}\p{Zp}]/gu;
const MAX_DEPTH = 32;
const MAX_FORMATTED = 400_000;
export const MAX_REPORTS = 20;
export const SHARE_ID = /^[A-Za-z0-9_-]{22}$/;

const escape = (text) => text.replace(UNSAFE, (character) => `\\u{${character.codePointAt(0).toString(16)}}`);

/**
 * Why: JSON.stringify escapes C0 (ESC, CR, a newline inside a text); DEL, C1 and the Unicode format and line
 * separators are escaped on top, so a share cannot move the cursor, recolour, hide or reorder what is read.
 */
export const printable = (value) => escape(JSON.stringify(value) ?? 'undefined');

export const shownId = (id) => (SHARE_ID.test(id) ? id : printable(id));

export function date(millis) {
  const value = new Date(typeof millis === 'number' ? millis : NaN);
  return Number.isNaN(value.getTime()) ? printable(millis) : value.toISOString();
}

function deeperThan(value, limit) {
  const open = [{ node: value, depth: 1 }];
  while (open.length > 0) {
    const { node, depth } = open.pop();
    if (node === null || typeof node !== 'object') continue;
    if (depth > limit) return true;
    for (const child of Object.values(node)) open.push({ node: child, depth: depth + 1 });
  }
  return false;
}

/** Indented where that stays readable; otherwise null. The only newlines are those of the indentation. */
function indented(value) {
  if (value === undefined || deeperThan(value, MAX_DEPTH)) return null;
  const text = JSON.stringify(value, null, 2);
  return text.length > MAX_FORMATTED ? null : escape(text);
}

const members = (value) => {
  if (value === null || typeof value !== 'object') return 0;
  const own = Array.isArray(value) ? 0 : Object.keys(value).length;
  return Object.values(value).reduce((sum, child) => sum + members(child), own);
};

/** JSON.parse keeps only the last of two equal keys, so the text of the others would be approved unread. */
const repeatsKey = (text, value) => text.replace(/"[^"\\]*(?:\\.[^"\\]*)*"/g, '""').split(':').length - 1 > members(value);

function payloadText(payload) {
  try {
    const value = JSON.parse(payload);
    const text = indented(value);
    if (text === null) return printable(payload);
    return repeatsKey(payload, value) ? `a key is repeated, shown as written:\n${printable(payload)}` : text;
  } catch {
    return printable(payload);
  }
}

export const summary = (id, item) => `${printable(item?.meta?.name)} (country ${printable(item?.meta?.country)}) ${shownId(id)}`;

export function itemText(id, item) {
  if (!item) return `--- ${shownId(id)}: there is no item under this id`;
  return [
    `--- ${shownId(id)}`,
    `type: ${printable(item.type)}`,
    `v: ${printable(item.v)}`,
    `createdAt: ${date(item.createdAt)}`,
    `listed: ${printable(item.listed)}`,
    `meta: ${indented(item.meta) ?? printable(item.meta)}`,
    `payload (${typeof item.payload === 'string' ? item.payload.length : 0} characters):`,
    payloadText(item.payload),
  ].join('\n');
}

export function reportsText(reports) {
  const lines = reports.slice(0, MAX_REPORTS).map((report) => `  ${date(report.at)} ${printable(report.reason)}`);
  const more = reports.length > MAX_REPORTS ? [`  ... and ${reports.length - MAX_REPORTS} older`] : [];
  return [`reports: ${reports.length}`, ...lines, ...more].join('\n');
}
