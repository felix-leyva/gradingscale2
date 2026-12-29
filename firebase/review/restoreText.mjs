// What a restore tells the person: counts, sizes and ids, never the content of a row.
import { mayKnowHigherEpoch } from './restorePlan.mjs';
import { date, printable } from './show.mjs';

const megabytes = (bytes) => `${(bytes / 1024 / 1024).toFixed(1)} MB`;

export const recordText = (record) => (record ? `uid ${printable(record.uid)}, phase ${record.phase}, writes before: ${record.pushEnabledBefore}` : 'none');

export function noteText(note, fileHash) {
  if (!note) return 'none';
  const which = note.fileHash === fileHash ? 'THIS backup file ("run" refuses it without --again)' : 'another backup file';
  return `${date(note.at)}, epoch ${printable(note.epoch)}, ${which}`;
}

export function sayPlan(say, plan, backup, current, minEpoch) {
  for (const { collection, now, backup: then, deleted, orphans } of plan.counts) {
    const note = orphans > 0 ? `, ${orphans} of the backup without their parent or criterion (deleted too)` : '';
    say(`  ${collection}: ${now} now, ${then} in the backup, ${deleted} will be deleted${note}`);
  }
  const bytes = plan.parts.map((part) => part.bytes);
  say(`Parts: ${bytes.length}, ${megabytes(bytes.reduce((sum, size) => sum + size, 0))} in all, the largest ${megabytes(Math.max(...bytes))}`);
  say(`Last write of the account in the backup: ${date(backup.meta.lastWrite)}`);
  say(`Epoch: ${printable(current.meta.epoch ?? null)} now, ${printable(backup.meta.epoch ?? null)} in the backup, ${plan.epoch} after the restore`);
  if (minEpoch === undefined && mayKnowHigherEpoch(current.meta, backup.meta)) {
    say('WARNING: the account was emptied or begun again. Its devices may know a higher epoch and would stop for good. Use --min-epoch, clearly above every epoch you can find.');
  }
}
