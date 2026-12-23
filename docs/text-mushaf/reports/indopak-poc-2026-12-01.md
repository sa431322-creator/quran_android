# IndoPak mushaf as text: proof of concept (2026-12-01)

> **Replaced on 2026-12-24.** The user wants the IndoPak mushaf as the printed pages only, so it is now
> page images in the print's own page numbers (2–611; see `IndoPakPageProvider`). The text edition
> below, its font, layout and tools are in git history up to 7ec7c9bd9.

Branch `tasnim/indopak-font-poc`. A new page type, **IndoPak (text)** (`indopak`), next to the
Madinah ones in the page type picker. The Madinah pages are unchanged.

## What it is

| part | source |
|---|---|
| pages, ayahs per page, words | QUL "IndoPak 15 lines – Qudratullah" (quran.com API, mushaf 6), 610 pages |
| text | `text_qpc_nastaleeq` (Unicode letters, shaped by the font) |
| font | QUL IndoPak Nastaleeq, Hanafi, with waqf lazim, v4.2.2 (bundled, 310 KB) |
| line breaks | QUL's own (since 2026-12-17; before, rebuilt from the Naskh app's print, see below), with rows made for the sura headers the API leaves out on pages 261, 404, 502, 506 and 511 |

The printed set has 612 pages: a cover, the same 610 pages (print page N+1 = our page N), and the
khatm dua.

## How close it is to the print

| | result |
|---|---|
| first and last ayah of every page | same as the print on all 610 pages |
| which ayahs are on each line | same as the print on 606 pages (from the line boxes); pages 1–2 (opening) keep QUL's lines; 136–137 are laid out by hand: the print splits 6:73 across them and the app keeps an ayah on one page, so 136 lines 1–10 and 137 lines 9–15 are the print's |
| sura headers and basmalas | on the print's rows |
| the word a line breaks at | close; about 1 line in 3 starts or ends one word off, where an ayah runs over several lines and the print's calligraphy is wider or narrower than the font; the print sometimes breaks inside a word (a lone «و» at a line's end), which whole words cannot do |
| letter shapes | the font is lighter and closer to naskh than the print's heavy hand |

QUL's own line breaks differ from this print on most lines (5,312 lines changed).

Side by side (print left, app right), from the emulator:
[page 10](indopak-poc-2026-12-01/page10.jpg) ·
[49](indopak-poc-2026-12-01/page49.jpg) ·
[250](indopak-poc-2026-12-01/page250.jpg) ·
[500](indopak-poc-2026-12-01/page500.jpg) ·
[609](indopak-poc-2026-12-01/page609.jpg)

## Checked on the emulator

Picking the page type, opening pages by number, the frame (sura, juz, page number), ayah selection
with its toolbar, sura headers and basmalas, gilt ayah markers. Not checked yet: audio highlighting,
bookmarks moved between the Madinah and IndoPak pages, scrolling and auto-scroll, tablets, TV,
landscape, night mode.

## Left before it could be merged

1. Word-level line breaks: done (2026-12-03), then replaced on 2026-12-17 by QUL's own lines at the user's choice (the Naskh print and QUL differ on 588 pages; the print-based tooling, `moves.txt`, `moves-base.json` and `rv.py`, is in git history before that). Every printed page was read by eye and its line ends recorded in `tools/mushaf/indopak/moves.txt` (2,558 corrections on 606 pages); `moves-base.json` guards them against a changed automatic split.
   one line in three. A check tool can find them from the print's images.
2. The basmala rows of the pages are drawn in the IndoPak font; the ayah cards still draw theirs in the Madinah basmala font.
3. Juz starts: done (2026-12-06). The print starts every juz at the top of a page, in 7 places at another ayah than the quarter table (3:92, 5:83, 9:94, 15:2, 27:60, 29:45, 36:22, read from its margin). With those, «جزء ۷» no longer shows on page 121 (all juz 6 in the print), and the same for 201, 261 and 381, and the juz list opens 122, 202, 262 and 382.
4. Licenses: the QUL IndoPak font and the SHL line boxes (used only to build the layout, not
   shipped) need checking before release.
5. The opening pages (1–2) keep QUL's lines.

## Rebuilding the data

```bash
node tools/mushaf/indopak/prepare.mjs
"/c/Program Files/Android/Android Studio/jbr/bin/java" tools/mushaf/indopak/WordWidths.java
node tools/mushaf/indopak/generate_layout.mjs
node tools/mushaf/generate_data_source.mjs --edition indopak
```
