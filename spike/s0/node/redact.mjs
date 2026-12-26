// The repository is public and the logs end up in it: nothing is printed that has not passed through here.
import { appendFileSync } from 'node:fs';

const secrets = new Set();
const patterns = [
  [/eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]*/g, '<jwt>'],
  [/AIza[0-9A-Za-z_-]{20,}/g, '<api-key>'],
  [/[A-Za-z0-9.-]+\.(firebasedatabase\.app|firebaseio\.com)/g, '<instance-host>'],
  [/[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}/g, '<email>'],
  [/(auth|key)=[^&\s"']+/g, '$1=***'],
];

/** A value that must never appear in output, whatever it looks like. */
export function secret(value) {
  if (value) secrets.add(String(value));
}

export function redact(text) {
  let clean = String(text);
  for (const value of secrets) clean = clean.split(value).join('<secret>');
  for (const [pattern, replacement] of patterns) clean = clean.replace(pattern, replacement);
  return clean;
}

let file = null;
export function logTo(path) {
  file = path;
}

export function log(kind, detail = {}) {
  const line = redact(JSON.stringify({ at: new Date().toISOString(), kind, ...detail }));
  console.log(line);
  if (!file) return;
  try {
    appendFileSync(file, `${line}\n`);
  } catch (error) {
    // A full disk must not end the run; the line is on the console already.
    console.error(`log file not written: ${error.code}`);
    file = null;
  }
}

/** Message and cause chain of an error, without the objects that carry URLs. */
export function describeError(error) {
  const chain = [];
  for (let next = error; next && chain.length < 4; next = next.cause) chain.push(`${next.name}: ${next.message}`);
  return redact(chain.join(' <- '));
}
