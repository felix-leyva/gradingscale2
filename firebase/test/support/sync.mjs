// Builds the request bodies of the sync protocol (architecture 4.2 and 6).
import { randomUUID } from 'node:crypto';

export const NOW = { '.sv': 'timestamp' };

export const newId = (prefix) => `${prefix}-${randomUUID().slice(0, 8)}`;

export const rowKey = (collection, ...ids) => [collection, ...(ids.length ? ids : [newId('id')])].join('~');

/** The content of a row per collection, with every field the app always writes (architecture 5.1). */
export const contents = {
  gradeScales: { id: 'x', name: 'x', totalPoints: 100, sortKey: 1 },
  grades: { id: 'x', name: 'x', percentage: 0.5, scaleId: 'x', sortKey: 1 },
  rubrics: { id: 'x', body: '{}', sortKey: 1 },
  classes: { id: 'x', name: 'x', archived: false, sortKey: 1 },
  students: { id: 'x', name: 'x', sortKey: 1 },
  classMembers: { classId: 'x', studentId: 'x', position: 0 },
  evaluations: { id: 'x', rubricId: 'x', name: 'x', classId: 'x', sortKey: 1 },
  rosterRows: { evaluationId: 'x', studentId: 'x', position: 0, leftClass: false },
  criterionGrades: { evaluationId: 'x', studentId: 'x', criterionId: 'x', levelKey: 'x' },
};

/** Single fields of a row as paths, so that what is not named stays. */
export const rowPaths = (key, fields) =>
  Object.fromEntries(Object.entries(fields).map(([field, value]) => [`rows/${key}/${field}`, value]));

const parentFields = (parents) => Object.fromEntries(parents.map((parent, i) => [`p${i + 1}`, parent]));

const contentFields = (collection) => Object.fromEntries(Object.entries(contents[collection]).map(([field, value]) => [`v/${field}`, value]));

/**
 * An upsert writes field paths and always `deletedAt: null` (architecture 6.3). `extra` changes single
 * paths: `undefined` leaves one out, `null` deletes it.
 */
export function upsert(key, { rev = 1, s = 1, by = 'd1', parents = [], extra = {} } = {}) {
  const collection = key.split('~')[0];
  const fields = { c: collection, s, rev, updatedAt: NOW, by, deletedAt: null, ...contentFields(collection), ...parentFields(parents), ...extra };
  return rowPaths(key, fields);
}

const idsOf = (key) => key.split('~').slice(1);

/**
 * One new row of every collection, each under the others. `rows` takes changes per collection, as the
 * options of `upsert`, so a case can damage one row and leave eight good ones around it.
 */
export function family() {
  const [gradeScales, rubrics, classes, students, evaluations] = ['gradeScales', 'rubrics', 'classes', 'students', 'evaluations'].map((name) => rowKey(name));
  const [ofClass, ofStudent, ofEvaluation] = [classes, students, evaluations].map(idsOf);
  const rosterRows = rowKey('rosterRows', ...ofEvaluation, ...ofStudent);
  const keys = {
    gradeScales,
    grades: rowKey('grades'),
    rubrics,
    classes,
    students,
    classMembers: rowKey('classMembers', ...ofClass, ...ofStudent),
    evaluations,
    rosterRows,
    criterionGrades: rowKey('criterionGrades', ...ofEvaluation, ...ofStudent, newId('criterion')),
  };
  const parents = {
    grades: [gradeScales],
    classMembers: [classes, students],
    evaluations: [rubrics, classes],
    rosterRows: [evaluations, students],
    criterionGrades: [rosterRows, evaluations, students],
  };
  const rows = (changes = {}) => Object.keys(keys).map((name) => upsert(keys[name], { parents: parents[name], ...changes[name] }));
  return { keys, parents, rows };
}

/** A tombstone replaces the whole node with the envelope; `extra` adds fields to it. */
export function tombstone(key, { rev = 2, s = 1, by = 'd1', extra = {} } = {}) {
  return { [`rows/${key}`]: { c: key.split('~')[0], s, rev, updatedAt: NOW, deletedAt: NOW, by, ...extra } };
}

export const userPath = (client, role) => `/users/${client.uid(role)}`;

/** The terms for students' data as the app stores their acceptance (#476). */
export const acceptedTerms = (version = 1) => ({ 'meta/terms': { v: version, at: NOW } });

/** An acceptance that is there already, for a case about another rule: an epoch alone is refused without it. */
export const seedTerms = (client, role, terms = { v: 1, at: 1 }) => client.seed(`${userPath(client, role)}/meta/terms`, terms);

/**
 * The next batch of a device as the worker would build it: next seq, current epoch, ack and doorbell. The first one of an
 * account also accepts the terms, if they are not accepted yet: the app does that in a request of its own before.
 */
export async function batch(client, role, rows, { device = 'd1', seq, epoch } = {}) {
  const meta = (await client.peek(`${userPath(client, role)}/meta`)) ?? {};
  const ack = `meta/acks/${device}`;
  return {
    'meta/lastWrite': NOW,
    ...(meta.epoch === undefined ? { 'meta/epoch': epoch ?? 1, ...(meta.terms === undefined ? acceptedTerms() : {}) } : {}),
    [`${ack}/seq`]: seq ?? (meta.acks?.[device]?.seq ?? 0) + 1,
    [`${ack}/batch`]: newId('batch'),
    [`${ack}/at`]: NOW,
    [`${ack}/epoch`]: epoch ?? meta.epoch ?? 1,
    ...Object.assign({}, ...rows),
  };
}

export const push = (client, role, body, provider) =>
  client.send('PATCH', userPath(client, role), { token: client.token(role, provider), body });

/** Accepted write a case builds on; failing here is a broken case, not a refusal. */
export async function pushed(client, role, rows, options) {
  const body = await batch(client, role, rows, options);
  const response = await push(client, role, body);
  if (response.status !== 200) throw new Error(`Arranging failed: ${response.status} ${JSON.stringify(response.body)}`);
  return body;
}
