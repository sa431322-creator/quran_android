// Writes the IndoPak text mushaf's page layout (feature/mushaf/src/main/assets/mushaf/indopak/
// pages.json) in the same form as the Madinah layout (see tools/mushaf/generate_layout.mjs):
// p page, s sura, j juz, f first [sura, ayah], l [line, "word|word|…"], h [sura, line of its
// first ayah], w runs of [sura, ayah, word count].
//
// Pages and words are QUL's "IndoPak 15 lines - Qudratullah" layout (610 pages), which has the
// same pages as the printed IndoPak mushaf quran.com's Naskh app shows (SHL Info Systems; its
// page N+1 is our page N). QUL's line breaks differ from that print on most pages, so lines are
// rebuilt from the print's line boxes (ayahinfo.db): each printed line says which ayahs it holds
// and how wide each ayah's part is. An ayah on one line goes there whole; an ayah spread over
// several lines is split between them where the font's word widths come closest to the print's
// part widths. The split can be one word off where the print's calligraphy is wider or narrower
// than the font (see the report).
//
//   node tools/mushaf/indopak/prepare.mjs
//   java tools/mushaf/indopak/WordWidths.java
//   node tools/mushaf/indopak/generate_layout.mjs
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { DatabaseSync } from 'node:sqlite';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const root = join(here, '..', '..', '..');
const cache = join(here, '.cache');
const PAGES = 610;
const OUT = join(root, 'feature', 'mushaf', 'src', 'main', 'assets', 'mushaf', 'indopak', 'pages.json');
/** the opening pages are set apart in the print (framed, larger): QUL's lines are kept */
const OPENING = new Set([1, 2]);
const OPENING_ROWS = 8;

const widths = new Map(readFileSync(join(cache, 'widths.tsv'), 'utf8').split('\n').filter(Boolean)
  .map((l) => { const [w, a] = l.split('\t'); return [w, Number(a)]; }));
const SPACE = widths.get(' ');
const width = (text) => {
  const w = widths.get(text);
  if (w === undefined) throw new Error(`no width for ${text}; run WordWidths.java`);
  return w + SPACE;
};

const db = new DatabaseSync(join(cache, 'ayahinfo.db'), { readOnly: true });
const boxes = db.prepare('select line_number l, sura_number s, ayah_number a, min_x x0, max_x x1 ' +
  'from glyphs where page_number = ? order by sura_number, ayah_number, position');

/** The split of [ws] into [parts.length] runs whose widths come closest to the print's parts. */
function split(ws, parts) {
  const fw = ws.map((w) => width(w.text));
  const tf = fw.reduce((a, b) => a + b, 0);
  const tp = parts.reduce((a, b) => a + b, 0);
  const n = parts.length;
  const m = ws.length;
  if (n === 1) return [0, m];
  if (m < n) throw new Error('fewer words than lines');
  // dynamic programming over cut points: cost[i][k] = best cost with k parts using the first i words
  const prefix = [0];
  for (const w of fw) prefix.push(prefix[prefix.length - 1] + w);
  const cost = Array.from({ length: m + 1 }, () => Array(n + 1).fill(Infinity));
  const from = Array.from({ length: m + 1 }, () => Array(n + 1).fill(-1));
  cost[0][0] = 0;
  for (let k = 1; k <= n; k++) {
    for (let i = k; i <= m - (n - k); i++) {
      for (let j = k - 1; j < i; j++) {
        if (cost[j][k - 1] === Infinity) continue;
        const d = (prefix[i] - prefix[j]) / tf - parts[k - 1] / tp;
        const c = cost[j][k - 1] + d * d;
        if (c < cost[i][k]) { cost[i][k] = c; from[i][k] = j; }
      }
    }
  }
  const cuts = [m];
  for (let k = n, i = m; k > 0; k--) { i = from[i][k]; cuts.unshift(i); }
  return cuts;
}

/** The page's lines from the print's line boxes, or an error where an ayah cannot be split. */
function rebuild(byAyah, printed) {
  const lines = new Map();
  for (const [k, ws] of byAyah) {
    const parts = printed.get(k);
    if (ws.length < parts.length) throw new Error(`${k} has ${ws.length} words on ${parts.length} printed lines`);
    const cuts = split(ws, parts.map((r) => r.x1 - r.x0));
    parts.forEach((r, i) => {
      if (!lines.has(r.l)) lines.set(r.l, []);
      lines.get(r.l).push(...ws.slice(cuts[i], cuts[i + 1]));
    });
  }
  return lines;
}

const ayahOf = (w) => w.key.split(':').map(Number);
const report = { rebuilt: 0, kept: [], failed: [], changedLines: 0 };
const pages = [];
for (let p = 1; p <= PAGES; p++) {
  const words = JSON.parse(readFileSync(join(cache, 'api', `p${p}.json`), 'utf8'));
  const qulLines = new Map();
  for (const w of words) {
    if (!qulLines.has(w.line)) qulLines.set(w.line, []);
    qulLines.get(w.line).push(w);
  }
  let lines = qulLines;
  const rows = boxes.all(p + 1);
  const byAyah = new Map();
  for (const w of words) {
    if (!byAyah.has(w.key)) byAyah.set(w.key, []);
    byAyah.get(w.key).push(w);
  }
  const printed = new Map();
  for (const r of rows) {
    const k = `${r.s}:${r.a}`;
    if (!printed.has(k)) printed.set(k, []);
    // one box per ayah and line (a few printed lines list an ayah in several boxes)
    const parts = printed.get(k);
    const same = parts.find((b) => b.l === r.l);
    if (same) { same.x0 = Math.min(same.x0, r.x0); same.x1 = Math.max(same.x1, r.x1); } else parts.push({ ...r });
  }
  // the same ayahs, and the page's first and last ayahs run over from or onto the pages around it
  // in both (else the print holds only part of an ayah that QUL keeps whole on this page)
  const keys = [...byAyah.keys()];
  const printKeys = (page) => new Set(boxes.all(page).map((r) => `${r.s}:${r.a}`));
  const qulKeys = (page) => page < 1 || page > PAGES ? new Set()
    : new Set(JSON.parse(readFileSync(join(cache, 'api', `p${page}.json`), 'utf8')).map((w) => w.key));
  const same = printed.size === byAyah.size && keys.every((k) => printed.has(k)) &&
    printKeys(p).has(keys[0]) === qulKeys(p - 1).has(keys[0]) &&
    printKeys(p + 2).has(keys[keys.length - 1]) === qulKeys(p + 1).has(keys[keys.length - 1]);
  let rebuilt = null;
  if (!OPENING.has(p) && same) {
    try {
      rebuilt = rebuild(byAyah, printed);
    } catch (e) {
      report.failed.push(`${p} (${e.message})`);
    }
  }
  if (rebuilt) {
    lines = rebuilt;
    report.rebuilt++;
    for (const [l, ws] of lines) {
      const before = (qulLines.get(l) || []).map((w) => w.text).join(' ');
      if (before !== ws.map((w) => w.text).join(' ')) report.changedLines++;
    }
  } else if (!OPENING.has(p) && !same) {
    report.kept.push(p);
  }

  if (OPENING.has(p)) {
    // the opening pages are drawn in 8 rows (the app's opening page): their lines at the bottom,
    // the sura header (and basmala) above them; the API numbers them within 15 rows
    const old = [...lines.keys()].sort((a, b) => a - b);
    lines = new Map(old.map((l, i) => [OPENING_ROWS - old.length + 1 + i, lines.get(l)]));
  }
  const lineNumbers = [...lines.keys()].sort((a, b) => a - b);
  const rowCount = OPENING.has(p) ? OPENING_ROWS : 15;
  if (lineNumbers.some((l) => l < 1 || l > rowCount)) throw new Error(`page ${p}: a line outside rows 1-${rowCount}`);
  const ordered = lineNumbers.flatMap((l) => lines.get(l));
  const runs = [];
  for (const w of ordered) {
    const [s, a] = ayahOf(w);
    const last = runs[runs.length - 1];
    if (last && last[0] === s && last[1] === a) last[2]++;
    else runs.push([s, a, 1]);
  }
  const suraStarts = [];
  for (const l of lineNumbers) {
    const first = lines.get(l).find((w) => w.key.endsWith(':1'));
    if (first && ayahOf(first)[1] === 1 && !suraStarts.some(([s]) => s === ayahOf(first)[0])) {
      // only where the ayah's first word is on this line
      if (lines.get(l).indexOf(first) === 0 || ayahOf(lines.get(l)[lines.get(l).indexOf(first) - 1]).join(':') !== first.key) {
        suraStarts.push([ayahOf(first)[0], l]);
      }
    }
  }
  const [s0, a0] = ayahOf(ordered[0]);
  pages.push({
    p, s: s0, j: words[0].juz, f: [s0, a0],
    l: lineNumbers.map((l) => [l, lines.get(l).map((w) => w.text).join('|')]),
    h: suraStarts,
    w: runs,
  });
}

mkdirSync(dirname(OUT), { recursive: true });
writeFileSync(OUT, JSON.stringify({
  source: 'quran.com api qdc, mushaf 6 (IndoPak 15 lines, Qudratullah), text_qpc_nastaleeq; ' +
    'lines rebuilt from the printed IndoPak pages (SHL Info Systems ayahinfo)',
  pages,
}));
console.log(`wrote ${OUT}`);
console.log(`pages rebuilt from the print: ${report.rebuilt}; lines that differ from QUL: ${report.changedLines}`);
console.log(`pages kept as QUL has them (ayahs differ from the print): ${report.kept.join(', ') || 'none'}`);
console.log(`pages kept as QUL has them (an ayah could not be split): ${report.failed.join(', ') || 'none'}`);
