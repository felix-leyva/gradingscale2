// Before a takedown or a ban: who gets a statement of reasons, at which address, and its text. Printed only, never
// stored or sent, and nothing in here may keep a removal from happening.
import { addressText, knownAddressOf, mayHaveAddress } from './address.mjs';
import { isKey, read, reportsAbout } from './database.mjs';
import { readPeople, RETIRED, unheld } from './people.mjs';
import { printable, SHARE_ID, shownId } from './show.mjs';
import { languageOf, statementText, statementValues } from './statement.mjs';

const AFTERWARDS = `Replace or delete every [...] first. Send only after "Done." (or "Banned:"). Copy it now: after a takedown it cannot be printed again.`;
const UNPROVEN = 'It cannot be proven that this uid shared it: check before you send.';
const PLANTED = 'probably planted, do not send';

async function withoutThrowing({ say }, print) {
  try {
    await print();
  } catch (error) {
    say(`Statement not printed (${error?.code ?? error?.name}): use templates/.`);
  }
}

/** Null when the place names nobody: it is empty, retired, or holds a text which is no uid. */
async function personAt(session, place) {
  const uid = unheld(await read(session.db, place));
  if (typeof uid !== 'string' || uid === RETIRED || !isKey(uid)) return null;
  return { uid, found: await knownAddressOf(session, uid) };
}

const publisherOf = async (session, code) => (SHARE_ID.test(code) ? personAt(session, `publisherUids/${code}`) : null);

/**
 * Why the publisher goes first: only the uid itself can write publisherUids/{code}, while an owner can write another
 * teacher's uid into owners/{id}. The app hands over from an anonymous session only, so a publisher with an address
 * who is not the owner means a request made by hand.
 */
const recipientOf = (owner, publisher) => (publisher?.found.kind === 'address' ? publisher : owner ?? publisher);

const personText = ({ uid, found }) => `uid ${printable(uid)}, ${addressText(uid, found)}`;

function sayOwners({ say }, owned, publisher) {
  const said = new Set([publisher?.uid]);
  for (const { id, owner } of owned) {
    if (owner === null) say(`owners/${shownId(id)} names nobody.`);
    if (owner === null || said.has(owner.uid)) continue;
    said.add(owner.uid);
    const planted = recipientOf(owner, publisher) === owner ? '' : ` (${PLANTED})`;
    say(`Current owner of ${shownId(id)}: ${personText(owner)}${planted}`);
  }
}

async function isReported(db, code, shares) {
  for (const { id } of shares) {
    if ((await reportsAbout(db, id, await read(db, `reports/${id}`))).current.length > 0) return true;
  }
  return (await readPeople(db)).some((person) => person.code === code);
}

async function sayStatement(session, kind, { person, publisher, code, shares }) {
  if (!mayHaveAddress(person.found)) return;
  await withoutThrowing(session, async () => {
    const items = shares.map(({ item }) => item);
    const language = languageOf(items.find((item) => item?.meta?.country)?.meta.country);
    const reported = await isReported(session.db, code, shares);
    const unconfirmed = person.found.confirmed === false;
    const text = statementText(kind, language, statementValues(language, { items, reported, unconfirmed }));
    const notes = [
      `=== Statement of reasons (${kind}, ${language}) for ${personText(person)}`,
      ...(shares.length > 0 ? [`Shares in the order of its lines: ${shares.map(({ id }) => shownId(id)).join(' ')}`] : []),
      ...(person.uid === publisher?.uid ? [] : [UNPROVEN]),
    ];
    session.say(`${notes.join('\n')}\n\n${text}\n\n=== End of the statement. ${AFTERWARDS}`);
  });
}

/** Before the takedown of `shares` (each `{ id, item }`), while owners/{id} still names the owner. One statement per person. */
export async function noteRemoval(session, code, shares) {
  await withoutThrowing(session, async () => {
    const publisher = await publisherOf(session, code);
    session.say(`Behind the sharer code: ${publisher ? personText(publisher) : 'nobody'}`);
    const owned = [];
    for (const share of shares) owned.push({ ...share, owner: await personAt(session, `owners/${share.id}`) });
    sayOwners(session, owned, publisher);
    const groups = new Map();
    for (const { id, item, owner } of owned) {
      const person = recipientOf(owner, publisher);
      if (person === null) continue;
      if (!groups.has(person.uid)) groups.set(person.uid, { person, publisher, code, shares: [] });
      groups.get(person.uid).shares.push({ id, item });
    }
    if (groups.size === 0) session.say('There is nobody to send a statement to.');
    for (const group of groups.values()) await sayStatement(session, 'removal', group);
  });
}

async function sharesOwnedBy({ db }, uid, shares) {
  const owned = [];
  for (const share of shares) {
    if (unheld(await read(db, `owners/${share.id}`)) === uid) owned.push(share);
  }
  return owned;
}

/** Before the question whether to ban `uid`. All `shares` carry the code, so all count for the uid behind it. */
export async function noteBan(session, code, uid, shares) {
  await withoutThrowing(session, async () => {
    const publisher = await publisherOf(session, code);
    const person = { uid, found: await knownAddressOf(session, uid) };
    const isPublisher = uid === publisher?.uid;
    const planted = !isPublisher && recipientOf(person, publisher) !== person;
    session.say(`${isPublisher ? 'Behind the sharer code' : 'Current owner'}: ${personText(person)}${planted ? ` (${PLANTED})` : ''}`);
    if (planted) return;
    const led = isPublisher ? shares : await sharesOwnedBy(session, uid, shares);
    await sayStatement(session, 'ban', { person, publisher, code, shares: led });
  });
}
