// Writes the IndoPak text mushaf's page layout (feature/mushaf/src/main/assets/mushaf/indopak/
// pages.json) in the same form as the Madinah layout (see tools/mushaf/generate_layout.mjs):
// p page, s sura, j juz, f first [sura, ayah], l [line, "word|word|…"], h [sura, line of its
// first ayah], w runs of [sura, ayah, word count].
//
// Pages, words and lines are QUL's "IndoPak 15 lines - Qudratullah" layout (610 pages), as the
// quran.com API serves it (mushaf 6). The API numbers only the lines that hold words, and where a
// sura starts on a page after its first line it leaves no rows for the sura's header and basmala:
// the lines from there on are moved down to make room, and a line the API runs over a sura's
// start is cut there.
//
//   node tools/mushaf/indopak/prepare.mjs
//   node tools/mushaf/indopak/generate_layout.mjs
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const root = join(here, '..', '..', '..');
const cache = join(here, '.cache');
const PAGES = 610;
const ROWS = 15;
const OUT = join(root, 'feature', 'mushaf', 'src', 'main', 'assets', 'mushaf', 'indopak', 'pages.json');
/** the opening pages are set apart in the print (framed, larger): drawn in the app's 8 rows */
const OPENING = new Set([1, 2]);
const OPENING_ROWS = 8;

/**
 * QUL writes a waqf sign after its word with a space between («وَجْهَهٗ ؕ»). Android lays the
 * space and the sign out as a run of their own, before the word in an RTL line, so the sign
 * showed on the word's right with a gap. Joined to the word the font puts it after it, as printed.
 */
const WAQF_AFTER_SPACE = /\s+(?=[\u0610-\u061A\u064B-\u065F\u06D6-\u06ED\uF600-\uF8FF]+(?:\s|$))/gu;
const drawnText = (text) => text.replace(WAQF_AFTER_SPACE, '');

const ayahOf = (w) => w.key.split(':').map(Number);
/** the rows a sura's start takes above its first ayah: its header, and the basmala but in 9 */
const headerRows = (sura) => (sura === 9 ? 1 : 2);
/** whether [w] is a sura's first word (w.first: the first word of its ayah) */
const startsSura = (w) => ayahOf(w)[1] === 1 && w.first;

const report = { cut: [], moved: [] };
const pages = [];
let lastKey = null;
let prevLastRow = ROWS;
for (let p = 1; p <= PAGES; p++) {
  const words = JSON.parse(readFileSync(join(cache, 'api', `p${p}.json`), 'utf8'));
  words.forEach((w, i) => { w.first = (i ? words[i - 1].key : lastKey) !== w.key; });
  lastKey = words.at(-1).key;
  const prevRows = prevLastRow;
  // the API's lines, each cut where a sura starts inside it
  const apiLines = [];
  for (const w of words) {
    const line = apiLines.at(-1);
    if (line && line.n === w.line) line.words.push(w);
    else apiLines.push({ n: w.line, words: [w] });
  }
  const runs = [];
  for (const { n, words: ws } of apiLines) {
    let from = 0;
    for (let i = 1; i < ws.length; i++) {
      if (startsSura(ws[i])) {
        runs.push({ n, words: ws.slice(from, i) });
        from = i;
        report.cut.push(`${p}:${n}`);
      }
    }
    runs.push({ n, words: ws.slice(from) });
  }
  // rows for each sura's header and basmala, where the API left none
  const lines = new Map();
  let shift = 0;
  let last = 0;
  runs.forEach(({ n, words: ws }, i) => {
    let row = Math.max(n + shift, last + 1);
    if (!OPENING.has(p) && startsSura(ws[0])) {
      const need = (i === 0 ? 0 : last) + headerRows(ayahOf(ws[0])[0]) + 1;
      // at a page's top the header could also sit on the page before's last rows (MushafPage.kt);
      // QUL's pages before such a start are full, so it goes here: stop if one is not
      if (i === 0 && row < need && prevRows < ROWS) {
        throw new Error(`page ${p}: sura ${ayahOf(ws[0])[0]} starts at the top with rows free on page ${p - 1}`);
      }
      if (row < need) {
        report.moved.push(`${p} (sura ${ayahOf(ws[0])[0]})`);
        row = need;
      }
    }
    shift = row - n;
    last = row;
    lines.set(row, ws);
  });

  let lineNumbers = [...lines.keys()].sort((a, b) => a - b);
  let byRow = lines;
  if (OPENING.has(p)) {
    // drawn in 8 rows (the app's opening page): their lines at the bottom, the sura header (and
    // basmala) above them; the API numbers them within 15 rows
    byRow = new Map(lineNumbers.map((l, i) => [OPENING_ROWS - lineNumbers.length + 1 + i, lines.get(l)]));
    lineNumbers = [...byRow.keys()];
  }
  const rowCount = OPENING.has(p) ? OPENING_ROWS : ROWS;
  prevLastRow = Math.max(...lineNumbers);
  if (lineNumbers.some((l) => l < 1 || l > rowCount)) throw new Error(`page ${p}: a line outside rows 1-${rowCount}`);
  const ordered = lineNumbers.flatMap((l) => byRow.get(l));
  if (ordered.length !== words.length) throw new Error(`page ${p}: words lost`);
  const ayahRuns = [];
  for (const w of ordered) {
    const [s, a] = ayahOf(w);
    const prev = ayahRuns.at(-1);
    if (prev && prev[0] === s && prev[1] === a) prev[2]++;
    else ayahRuns.push([s, a, 1]);
  }
  const suraStarts = lineNumbers.filter((l) => startsSura(byRow.get(l)[0]))
    .map((l) => [ayahOf(byRow.get(l)[0])[0], l]);
  const [s0, a0] = ayahOf(ordered[0]);
  pages.push({
    p, s: s0, j: words[0].juz, f: [s0, a0],
    l: lineNumbers.map((l) => [l, byRow.get(l).map((w) => drawnText(w.text)).join('|')]),
    h: suraStarts,
    w: ayahRuns,
  });
}

mkdirSync(dirname(OUT), { recursive: true });
writeFileSync(OUT, JSON.stringify({
  source: 'quran.com api qdc, mushaf 6 (IndoPak 15 lines, Qudratullah), text_qpc_nastaleeq; QUL lines',
  pages,
}));
console.log(`wrote ${OUT}`);
console.log(`lines cut at a sura's start: ${report.cut.join(', ') || 'none'}`);
console.log(`sura starts moved down for their header rows: ${report.moved.join(', ') || 'none'}`);
