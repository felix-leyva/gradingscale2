// The backup file on this computer: what Firebase exports, as JSON or gzipped.
import { constants, isUtf8 } from 'node:buffer';
import { createHash } from 'node:crypto';
import { readFileSync, realpathSync } from 'node:fs';
import { gunzipSync } from 'node:zlib';
import { isInRepository } from './database.mjs';
import { Stop } from './review.mjs';

/** One UTF-16 unit never takes more bytes than this in UTF-8. */
const MAX_BYTES_PER_CHARACTER = 3;

const isObject = (value) => value !== null && typeof value === 'object' && !Array.isArray(value);

const tooLong = (limit) => new Stop(`The backup is longer than ${limit} characters, the longest text Node can hold. It cannot be restored with this script.`);

function unpacked(bytes, limit) {
  if (bytes[0] !== 0x1f || bytes[1] !== 0x8b) return bytes;
  try {
    return gunzipSync(bytes, { maxOutputLength: limit * MAX_BYTES_PER_CHARACTER });
  } catch (error) {
    if (error.code === 'ERR_BUFFER_TOO_LARGE') throw tooLong(limit);
    throw new Stop('The backup is a damaged gzip file: download it again.');
  }
}

function textOf(bytes, limit) {
  if (bytes.length > limit * MAX_BYTES_PER_CHARACTER) throw tooLong(limit);
  // Decoding would replace the broken characters without a word, and the names would be restored damaged.
  if (!isUtf8(bytes)) throw new Stop('The backup is not UTF-8 text.');
  try {
    const text = bytes.toString('utf8');
    if (text.length <= limit) return text;
  } catch (error) {
    if (error.code !== 'ERR_STRING_TOO_LONG') throw error;
  }
  throw tooLong(limit);
}

function parsed(text) {
  try {
    return JSON.parse(text);
  } catch {
    // The parser's message would quote the file, and with it names.
    throw new Stop('The backup cannot be read as JSON.');
  }
}

function opened(read) {
  try {
    return read();
  } catch (error) {
    throw new Stop(`The backup file cannot be opened (${error.code}).`);
  }
}

/** Why: the repository is public, and the file holds the pupils of all teachers. */
function bytesOf(path) {
  const place = opened(() => realpathSync(path));
  if (isInRepository(place)) throw new Stop('The backup file is inside the repository: move it out.');
  return opened(() => readFileSync(place));
}

/** `hash` tells whether a later call has the same backup, also if a browser unpacked it; `account` is `/users/{uid}` as it was. */
export function readBackup(path, uid, limit = constants.MAX_STRING_LENGTH) {
  const bytes = unpacked(bytesOf(path), limit);
  const root = parsed(textOf(bytes, limit));
  if (!isObject(root) || !isObject(root.users)) throw new Stop('The backup has no /users: it is not an export of the whole database.');
  if (!Object.hasOwn(root.users, uid) || !isObject(root.users[uid])) throw new Stop('The backup is readable, but it has no account with this uid.');
  const { rows = {}, meta = {} } = root.users[uid];
  if (!isObject(rows) || !isObject(meta)) throw new Stop('The account in the backup is malformed.');
  return { hash: createHash('sha256').update(bytes).digest('hex'), account: { rows, meta } };
}
