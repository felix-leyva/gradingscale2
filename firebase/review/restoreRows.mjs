// What a row of /users/{uid}/rows has to look like, and which row hangs on which. Pure.

/** Parents first: the order of `SyncCollectionType` in the app. `fields` are the ones the rules require in `v`. */
const COLLECTIONS = {
  gradeScales: { ids: 1, parents: [], fields: ['id', 'name', 'totalPoints', 'sortKey'] },
  grades: { ids: 1, parents: ['gradeScales'], fields: ['id', 'name', 'percentage', 'scaleId', 'sortKey'] },
  rubrics: { ids: 1, parents: [], fields: ['id', 'body', 'sortKey'] },
  classes: { ids: 1, parents: [], fields: ['id', 'name', 'archived', 'sortKey'] },
  students: { ids: 1, parents: [], fields: ['id', 'name', 'sortKey'] },
  classMembers: { ids: 2, parents: ['classes', 'students'], fields: ['classId', 'studentId', 'position'] },
  evaluations: { ids: 1, parents: ['rubrics', 'classes'], fields: ['id', 'rubricId', 'name', 'classId', 'sortKey'] },
  rosterRows: { ids: 2, parents: ['evaluations', 'students'], fields: ['evaluationId', 'studentId', 'position', 'leftClass'] },
  criterionGrades: {
    ids: 3,
    parents: ['rosterRows', 'evaluations', 'students'],
    fields: ['evaluationId', 'studentId', 'criterionId', 'levelKey'],
  },
};
export const COLLECTION_NAMES = Object.keys(COLLECTIONS);
/** Their tombstones keep `v`, because an evaluation can bring them back: `SyncBase.isKept` in the app. */
const KEPT_COLLECTIONS = ['rubrics', 'classes'];

const ROW_ID = /^(!|([A-Za-z0-9_-]|![0-9A-F]{2})+)$/;
/** The app's own limit: the server allows 768 bytes for the whole path. */
const MAX_KEY_LENGTH = 600;
const UNSAFE_NAME = /[.#$[\]/\x00-\x1f\x7f]/;
const MAX_FIELD_NAME = 30;
const PARENT_FIELDS = ['p1', 'p2', 'p3'];

export const collectionOf = (key) => key.split('~')[0];
export const hasKeptContent = (row) => row !== undefined && KEPT_COLLECTIONS.includes(row.c) && row.v !== undefined;
export const isAlive = (row) => row !== undefined && row.deletedAt === undefined;
export const parentsOf = (row) => PARENT_FIELDS.map((field) => row[field]).filter((parent) => parent !== undefined);

const isObject = (value) => value !== null && typeof value === 'object' && !Array.isArray(value);
const isCount = (value) => Number.isSafeInteger(value) && value >= 1;

export function isRowKey(key) {
  const [name, ...ids] = key.split('~');
  return Object.hasOwn(COLLECTIONS, name) && ids.length === COLLECTIONS[name].ids && ids.every((id) => ROW_ID.test(id)) && key.length <= MAX_KEY_LENGTH;
}

/** The database would refuse or change anything else, and the run would stop in the middle. */
function isStorable(value) {
  if (typeof value === 'string') return value.isWellFormed();
  return typeof value === 'boolean' || Number.isFinite(value);
}

const isFieldName = (name) => name !== '' && !UNSAFE_NAME.test(name) && name.isWellFormed() && Buffer.byteLength(name) <= MAX_FIELD_NAME;

/** All required fields, and only single values: the rules let nothing else in. */
const hasWholeContent = ({ c, v }) =>
  isObject(v) && COLLECTIONS[c].fields.every((field) => Object.hasOwn(v, field)) &&
  Object.entries(v).every(([name, field]) => isFieldName(name) && isStorable(field)) &&
  (c !== 'rubrics' || typeof v.body === 'string');

const hasParents = (row, expected) =>
  expected.every((name, index) => typeof row[PARENT_FIELDS[index]] === 'string' && collectionOf(row[PARENT_FIELDS[index]]) === name) &&
  parentsOf(row).every((parent) => typeof parent === 'string' && isRowKey(parent));

/** What is wrong with the envelope, or null. Enough for a row that is only replaced. */
export function envelopeProblem(key, row) {
  if (!isRowKey(key)) return 'its key is no row key';
  if (!isObject(row) || row.c !== collectionOf(key)) return 'its collection does not fit its key';
  if (!isCount(row.s) || !isCount(row.rev)) return 'it has no usable schema or revision';
  if (row.deletedAt !== undefined && !Number.isFinite(row.deletedAt)) return 'its deletion time is no number';
  if (hasKeptContent(row) && !hasWholeContent(row)) return 'its content is damaged';
  return null;
}

/** What is wrong with a row that is to be written, or null. */
export function rowProblem(key, row) {
  const problem = envelopeProblem(key, row);
  if (problem !== null || !isAlive(row)) return problem;
  if (!hasWholeContent(row)) return 'its content is damaged';
  return hasParents(row, COLLECTIONS[row.c].parents) ? null : 'its parents are damaged';
}

/**
 * The ids a grade can point to: a criterion with parts cannot be graded itself. Null if this script cannot read the
 * rubric; then nobody knows that a grade is lost, so none may be deleted for it.
 */
export function gradableCriteria(rubric) {
  try {
    const leaves = JSON.parse(rubric.v.body).criteria.flatMap((criterion) => (criterion.subCriteria?.length > 0 ? criterion.subCriteria : [criterion]));
    return new Set(leaves.map(({ id }) => id));
  } catch {
    return null;
  }
}
