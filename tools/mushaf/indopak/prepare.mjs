// Downloads ayahinfo.db into tools/mushaf/indopak/.cache (git-ignored): the line boxes of the
// printed IndoPak pages (the ones quran.com's Naskh app shows), which say what ayahs each page
// holds. generate_data_source.mjs --edition indopak writes the page tables from it. The app
// downloads the same file, and the page images, by itself.
//
//   node tools/mushaf/indopak/prepare.mjs
import { execFileSync } from 'node:child_process';
import { existsSync, mkdirSync, renameSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const cache = join(dirname(fileURLToPath(import.meta.url)), '.cache');
const URL = 'https://files.quran.app/hafs/naskh/databases/ayahinfo/ayahinfo_1280.zip';

mkdirSync(cache, { recursive: true });
const db = join(cache, 'ayahinfo.db');
if (!existsSync(db)) {
  const response = await fetch(URL);
  if (!response.ok) throw new Error(`${URL}: HTTP ${response.status}`);
  const zip = join(cache, 'ayahinfo.zip');
  writeFileSync(zip, Buffer.from(await response.arrayBuffer()));
  execFileSync('unzip', ['-o', '-q', zip, '-d', cache]);
  renameSync(join(cache, 'ayahinfo_1280.db'), db);
}
console.log(`ready: ${db}`);
