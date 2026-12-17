// Downloads what the IndoPak layout needs into tools/mushaf/indopak/.cache (git-ignored):
//   api/p<N>.json     every word of the "IndoPak 15 lines - Qudratullah" layout (quran.com API,
//                     mushaf 6), pages 1-610: line, QPC Nastaleeq text and type (word / end)
//   font.ttf          the IndoPak Nastaleeq (Hanafi, with waqf lazim) font from QUL
//   ayahinfo.db       (only to compare with the print) the line boxes of the printed IndoPak pages (SHL Info Systems, used by
//                     quran.com's Naskh app): which ayahs each printed line holds, and where
//   words.txt         every distinct word, for WordWidths.java (word widths, to check lines' fit)
//   print/<N>.png     the printed pages (the same Naskh app's 1280 px images, black ink on
//                     transparent), N = our page; used to check where each line breaks
// Files already there are kept, so a second run only fills gaps.
//
//   node tools/mushaf/indopak/prepare.mjs
import { execFileSync } from 'node:child_process';
import { existsSync, mkdirSync, readFileSync, statSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const cache = join(here, '.cache');
export const PAGES = 610;
const PAGE_URL = (p, n) => 'https://api.quran.com/api/qdc/verses/by_page/' + p +
  '?words=true&mushaf=6&per_page=50&page=' + n +
  '&word_fields=text_qpc_nastaleeq,line_number,page_number&fields=juz_number';
const FONT_URL = 'https://static-cdn.tarteel.ai/qul/fonts/nastaleeq/Hanafi/normal-v4.2.2/with-waqf-lazmi/font.ttf';
const AYAHINFO_URL = 'https://files.quran.app/hafs/naskh/databases/ayahinfo/ayahinfo_1280.zip';

async function retry(what, fn) {
  for (let attempt = 1; ; attempt++) {
    try {
      return await fn();
    } catch (e) {
      if (attempt >= 5) throw new Error(`${what}: ${e.message}`);
      await new Promise((r) => setTimeout(r, 1000 * attempt));
    }
  }
}

async function fetchBytes(url) {
  return retry(url, async () => {
    const response = await fetch(url);
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    return Buffer.from(await response.arrayBuffer());
  });
}

mkdirSync(join(cache, 'api'), { recursive: true });

if (!existsSync(join(cache, 'font.ttf'))) writeFileSync(join(cache, 'font.ttf'), await fetchBytes(FONT_URL));
if (!existsSync(join(cache, 'ayahinfo.db'))) {
  const zip = join(cache, 'ayahinfo.zip');
  writeFileSync(zip, await fetchBytes(AYAHINFO_URL));
  execFileSync('unzip', ['-o', '-q', zip, '-d', cache]);
  execFileSync('mv', [join(cache, 'ayahinfo_1280.db'), join(cache, 'ayahinfo.db')]);
}

const PRINT_URL = (p) => `https://files.quran.app/hafs/naskh/width_1280/page${String(p + 1).padStart(3, '0')}.png`;
mkdirSync(join(cache, 'print'), { recursive: true });

const pages = Array.from({ length: PAGES }, (_, i) => i + 1);
let printed = 0;
for (let i = 0; i < pages.length; i += 8) {
  await Promise.all(pages.slice(i, i + 8).map(async (p) => {
    const file = join(cache, 'print', `${p}.png`);
    if (existsSync(file) && statSync(file).size > 1000) return;
    writeFileSync(file, await fetchBytes(PRINT_URL(p)));
    printed++;
  }));
}
console.log(`printed pages ready (${printed} downloaded now)`);

let fetched = 0;
for (let i = 0; i < pages.length; i += 6) {
  await Promise.all(pages.slice(i, i + 6).map(async (p) => {
    const file = join(cache, 'api', `p${p}.json`);
    if (existsSync(file) && statSync(file).size > 100) return;
    const verses = [];
    for (let n = 1; ; n++) {
      const body = JSON.parse((await fetchBytes(PAGE_URL(p, n))).toString('utf8'));
      verses.push(...body.verses);
      if (!body.pagination?.next_page) break;
    }
    const words = verses.flatMap((v) => v.words.map((w) => ({
      key: v.verse_key, juz: v.juz_number, line: w.line_number, page: w.page_number,
      type: w.char_type_name, text: w.text_qpc_nastaleeq,
    })));
    if (words.some((w) => w.page !== p)) throw new Error(`page ${p}: a word of another page`);
    writeFileSync(file, JSON.stringify(words));
    fetched++;
  }));
}
console.log(`layout pages ready (${fetched} downloaded now)`);

const distinct = new Set();
for (const p of pages) {
  for (const w of JSON.parse(readFileSync(join(cache, 'api', `p${p}.json`), 'utf8'))) distinct.add(w.text);
}
writeFileSync(join(cache, 'words.txt'), [...distinct].join('\n') + '\n');
console.log(`${distinct.size} distinct words in words.txt`);
