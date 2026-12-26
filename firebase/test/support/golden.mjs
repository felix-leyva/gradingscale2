// The golden rows of `core/domain`: what the app's encoder writes, read here so that format and rules cannot drift apart.
import { readFileSync, readdirSync } from 'node:fs';
import { NOW } from './sync.mjs';

const folder = new URL('../../../core/domain/src/jvmTest/resources/sync/v1/', import.meta.url);

/** Every golden row as { file, key, row }. */
export const goldenRows = readdirSync(folder)
  .filter((file) => file.endsWith('.json'))
  .flatMap((file) => Object.entries(JSON.parse(readFileSync(new URL(file, folder), 'utf8'))).map(([key, row]) => ({ file, key, row })));

/** The row as a device sends it: its own device, rev and the server time, everything else as in the file. */
export const sent = ({ key, row }, { rev = 1 } = {}) => ({
  [`rows/${key}`]: { ...row, by: 'd1', rev, updatedAt: NOW, ...(row.deletedAt === undefined ? {} : { deletedAt: NOW }) },
});
