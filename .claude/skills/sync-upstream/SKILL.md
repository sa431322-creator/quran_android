---
name: sync-upstream
description: Pull new commits from the original open-source repo (github.com/quran/quran_android, remote `upstream`) into our Tasnim branch while keeping all our own code and features on top. Before merging it lists every new and removed upstream feature and lets the user approve what is taken, kept out, or kept despite upstream removing it. Standalone, not part of `save-work`. Use it when the user says yes to "sync with upstream first?" (asked at the start of each task), or when the user says "زامن مع الأصل", "حدّث من المستودع الأصلي", "sync upstream", "pull from origin repo", or "update from quran_android".
---

# Sync upstream — مزامنة مستودعنا مع المستودع الأصلي

Our app (تسنیم) is built on top of the open-source **quran/quran_android**. This skill brings their new commits (bug fixes, dependency bumps, features) into our branch **without losing anything we added** (rebrand, Persian UI, tafsir, library, live video/radio, ads, text mushaf and ayah cards, theme, launcher icon …).

**Upstream is the backbone** (decided 2026-11-11, `docs/upstream-base/PLAN.md`). Our working branch is
`tasnim/upstream-base`, which follows `upstream/main`. Tasnim's features sit on top of upstream's
design, mostly in Tasnim-owned files, so a sync should be a plain merge with few conflicts. When
upstream changes a design, adapt our feature to it; do not bend upstream's code back to our old
design.

- `origin`   = our repo → `https://github.com/sa431322-creator/quran_android.git`
- `upstream` = the original → `https://github.com/quran/quran_android.git` (branch `main`)

**Shell variables do not persist between Bash tool calls.** Wherever `$BR` (our branch, `tasnim/upstream-base`) or `$STAMP` appear below, substitute the literal values you got in steps 2 and 4, or redefine them at the top of each command.

**Strategy: merge, never rebase.** Our branches are already pushed, so rebasing onto upstream would rewrite them and need a force push. A merge commit keeps our history intact and records exactly what came from upstream.

This skill is independent of `save-work`. Before starting a new task, ask the user once whether they want to sync with upstream first, and run it only if they agree.

## 1. Preconditions

```bash
git status --short
git branch --show-current
```

- The working tree must have **no modified tracked files** (untracked files like `*.csv` are fine). If there are changes, run `save-work` first — do not stash and forget them.
- Work on `tasnim/upstream-base` (feature branches are cut from it and merged back). Never merge upstream into `main` here: our `main` is a single unrelated "Baseline" commit and shares no history with upstream.
- If upstream brings a large redesign (like its 2026 theme overhaul), stop after step 3, tell the user what it changes, and agree a plan before merging.
- Make sure repeated conflicts are remembered (once per clone):

```bash
git config rerere.enabled true
git config rerere.autoupdate true
```

## 2. Fetch upstream and see what is new

```bash
git remote get-url upstream || git remote add upstream https://github.com/quran/quran_android.git
git fetch upstream main --no-tags
BR=$(git branch --show-current)
git log --oneline HEAD..upstream/main          # new upstream commits
git rev-list --count HEAD..upstream/main
```

- If the count is `0`: say "already up to date with upstream" and stop.
- Preview conflicts without touching the working tree:

```bash
git merge-tree --write-tree --name-only HEAD upstream/main
```

The lines after the tree hash are the files that will conflict.

## 3. Show what upstream adds and removes — and get the user's approval

**Nothing is merged before the user has seen this list and chosen.** Upstream may add features we do
not want in Tasnim, or remove features we (or our users) still rely on.

### 3a. Collect the changes

```bash
git log --reverse --format='%h %s' HEAD..upstream/main                 # every new commit
git log --reverse --format='%h %s' --stat HEAD..upstream/main          # with files, to judge each one
git diff --name-status --diff-filter=A HEAD...upstream/main            # files upstream ADDED
git diff --name-status --diff-filter=D HEAD...upstream/main            # files upstream DELETED
git diff --name-status --diff-filter=R HEAD...upstream/main            # renamed / moved
git log --format='%h %s' -i -E --grep='remov|delet|drop|deprecat|replace|disable|hide' HEAD..upstream/main
```

Also check for removed settings, screens and strings, which may vanish without a file deletion:
`git diff HEAD...upstream/main -- '**/AndroidManifest.xml' '**/xml/*preferences*.xml' '**/values/strings.xml'`
(look for removed `<activity>`, `<Preference>` and string keys).

For each deleted or changed upstream symbol, check whether **our** code uses it:
`git grep -n '<ClassOrFunctionName>' -- ':!*.md'` — a Tasnim feature that calls something upstream
removed is a break we must plan for.

### 3b. Group and classify

Group commits that belong to one change (same PR number `(#1234)`, same feature, consecutive
follow-ups) into **items**. Give each item one class:

| Class | Meaning | Default |
|---|---|---|
| 🆕 New feature | A screen, setting, button, behavior or capability the user can see | **Ask** |
| ❌ Removed / replaced feature | Upstream deletes or replaces something that exists in our app today | **Ask** |
| ⚠️ Touches Tasnim | Changes files or APIs our features use (theme, audio, mushaf, bottom nav, strings we override …) | **Ask**, and say what of ours it touches |
| 🐞 Fix | Bug fix with no visible design change | Take — list it, no question |
| 📦 Dependencies / build / CI | Version bumps, Gradle, workflows, refactors with no visible change | Take — list it, no question |
| 🔒 Locked | Touches Quranic script fonts or mushaf rendering (memory `quran-fonts-locked`) | Keep ours — list it, no question |

For every 🆕 / ❌ / ⚠️ item write, in Arabic and in the user's words, **what changes in the app**
(not the commit title), which commits make it up, and your recommendation (take / keep out / keep
ours) with a one-line reason — e.g. "shows quran.com branding", "replaces our bottom nav",
"removes a setting our users use".

### 3c. Show it and ask

1. Write the full list to `docs/upstream-base/reports/sync-review-<STAMP>.md` (table per class, with
   commit hashes) and show the user a short version in chat: every 🆕 / ❌ / ⚠️ item on its own line,
   then the counts of fixes and dependency bumps taken automatically.
2. Ask with **AskUserQuestion**, `multiSelect: true`, one question per class:
   - "Which new upstream features should we take?" — options = the 🆕 items (recommended ones first, marked "(Recommended)").
   - "Upstream removed these features — which should we keep in Tasnim anyway?" — options = the ❌ items.
   - "These touch our features — which should we take?" — options = the ⚠️ items.
   At most 4 options per question and 4 questions per call: if there are more items, ask in several
   rounds. The user can always answer "Other" with free text — follow it.
3. If there are **no** 🆕 / ❌ / ⚠️ items, say so in one line and go on without asking.
4. Record the decisions at the top of the review file (taken / kept out / removal reverted) and add
   every kept-out or reverted item to `docs/upstream-base/upstream-decisions.md` (create it if
   missing: date, item, commits, decision, reason). **Read that file at the start of every sync**:
   items the user already refused are not asked again — they are listed as "kept out earlier"
   unless upstream changed them substantially, in which case ask again.

Do not continue to step 4 until every asked item has an answer.

## 4. Safety net, then merge on a temporary branch

```bash
STAMP=$(date +%Y%m%d-%H%M)
git branch "backup/pre-sync-$STAMP"            # restore point (local only)
git switch -c "sync/upstream-$STAMP"
git merge --no-ff --no-edit upstream/main -m "Merge upstream quran_android into $BR"
```

If the merge stops with conflicts, resolve them using the rules in step 5, then `git add <files>` and `git commit --no-edit`.

To abandon at any point: `git merge --abort` (during the merge) or `git switch "$BR"` and delete the sync branch. The backup branch is the last-resort restore point.

### Apply the user's choices from step 3

We always merge all of `upstream/main` (so the next sync starts from it), then undo on the sync
branch what the user did not want — one commit per item, so each can be brought back later with
`git revert <that commit>`:

- **New feature kept out** — prefer turning it off over deleting it (smaller conflicts next time):
  hide the entry point (menu item, preference, button, route) in a Tasnim-owned file or behind a
  flag. If it cannot be switched off cleanly, revert its commits newest first:
  `git revert --no-edit <newest> … <oldest>`. Commit message: `Keep out upstream: <item>`.
- **Removed feature kept** — bring it back by reverting upstream's removal commit(s)
  (`git revert --no-edit <sha>`), then adapt it so it builds against the new upstream code. If the
  revert is large or fights later upstream commits, stop and tell the user what keeping it costs
  before going on. Commit message: `Keep in Tasnim: <item> (upstream removed it)`.
- **Touches Tasnim, refused** — same as "kept out"; if taking it was approved, adapt our feature to
  it (upstream is the backbone) and say what changed for us.
- Taken items need nothing — the merge already has them.

## 5. Conflict rules — upstream's structure, our features on top

Where Tasnim lives (keep it there, so upstream's files stay as upstream wrote them):

| Tasnim's | File |
|---|---|
| Own colors | `app/src/main/res/values*/tasnim_colors.xml` |
| Values for colors upstream defines (incl. the accent `accent_navy_gold`) | `app/src/madani/res/values*/tasnim_overrides.xml` (the flavor overrides main) |
| Persian for upstream modules that lack it | `app/src/madani/res/values-fa/tasnim_overrides_strings.xml` (app overrides modules) |
| Compose accent and surfaces | `common/ui/core/.../TasnimColorScheme.kt` (one hook in `QuranTheme`, accent set in `QuranApplication`) |
| Page theme | `PageTheme.Tasnim` + `feature/pagetheme/src/main/res/values*/tasnim_page_theme.xml` |
| Strings | `tasnim_strings.xml` |

If upstream adds a key we override, keep both files as they are: ours wins by design. If upstream
adds a resource with the same name in the same module as one of ours, rename ours.

For each conflicted file, read **both sides** (`git diff`, or `git show :2:<file>` = ours, `:3:<file>` = upstream) before deciding. Never resolve a whole file blindly with `--ours`/`--theirs` unless a rule below says so.

| Area | Rule |
|---|---|
| Our identity: app name, `applicationId`, launcher icon, splash, colors/theme tokens, Persian strings (`values-fa`), Tasnim screens (library, live video/radio, tafsir panel, bottom nav) | **Keep ours.** Add upstream's change only if it is a real fix that does not undo our design. |
| Quranic script fonts and mushaf rendering (`uthmanic_hafs*`, `UthmanTN1*`, `kitab.ttf`, `quran_titles.ttf`, warsh fonts, page image rendering) | **Keep ours exactly** (memory `quran-fonts-locked`). If upstream changes them, keep ours and tell the user. |
| Bug fixes / logic in files we also edited | **Combine both**: keep our feature code and apply upstream's fix inside it. |
| Files only upstream changed | Taken automatically by git — nothing to do. |
| Dependencies, Gradle wrapper, `libs.versions.toml`, `build.gradle.kts`, `minSdk`/`targetSdk` | **Take upstream's versions**, keep our own added dependencies, `applicationId`, flavors and signing config. |
| Upstream feature announcements / "what's new" / new-icon announcements for quran.com branding | Keep the code, but make sure it does not show quran.com branding or override our icon; disable or re-word it for Tasnim if needed. Our launch never opens `AnnouncementActivity`. |
| quran.com Account & Sync | Keep the code. It only switches on with a quran.com client ID in a local `oauth.properties`; never add one to Tasnim builds. |
| Other languages' `strings.xml` | Take upstream; keep any keys we added. |
| `AndroidManifest.xml` | Keep our activities/permissions/app label and icon; add upstream's new entries. |
| Version code / name | If we set our own version, keep it. While we still use upstream's numbering (true as of 2026-10-16), take their bump so updates install over older builds. |

After resolving, make sure no conflict markers remain:

```bash
git diff --check HEAD
git grep -nE '^(<<<<<<<|>>>>>>>)( |$)' -- . ':!*.md' || echo "no markers"
```

## 6. Verify before it reaches our branch

1. **Build** (compiles Kotlin + Java):
   ```bash
   JAVA_HOME="/c/Program Files/Android/Android Studio/jbr" ./gradlew :app:compileMadaniDebugJavaWithJavac -q --max-workers=2 "-Dorg.gradle.jvmargs=-Xmx1536m -Dfile.encoding=UTF-8 -Duser.language=en -Duser.country=US" -Pkotlin.compiler.execution.strategy=in-process
   ```
   Then the unit tests, in **two separate Gradle runs**: library modules only have `testReleaseUnitTest`, and naming a `Release` task turns on the Firebase plugin, which breaks the app's debug tests in the same run:
   ```bash
   ./gradlew :common:bookmark:testReleaseUnitTest :feature:mushaf:testReleaseUnitTest :feature:pagetheme:testReleaseUnitTest --continue -q ...
   ./gradlew :app:testMadaniDebugUnitTest --continue -q ...
   ```
   Upstream tests that check upstream defaults (e.g. the Light page theme) are expected to need Tasnim's values.
   Tasnim packages only Persian (`localeFilters += listOf("fa")` in `app/build.gradle.kts`), so upstream tests with `@Config(qualifiers = "ar")` get English fallbacks and fail: switch them to `"fa"` with the Persian strings (done for four tests on 2026-12-09).
   Not `--offline` here: upstream may have bumped dependencies that must be downloaded. The low-memory flags matter on this PC: the default 4G heap fails with "paging file is too small". Keep the locale flags in that `jvmargs` override (it replaces the ones in `gradle.properties`): without them this PC's Arabic locale makes KSP/Moshi codegen in `build-logic` write Arabic digits (`٣٨`) and the build fails with Kotlin syntax errors in `*JsonAdapter.kt`. If that already happened once, `build-logic` (which has `org.gradle.caching=true`) restores the broken output from the build cache: delete `build-logic/convention/build` and run once with `--no-build-cache`. Expect errors where upstream renamed/removed functions our code calls — switch to the replacement that gives the same behavior. Run it in the background if slow. Fix any errors (usually API changes in code we touched) and commit the fixes on the sync branch.
2. **Our features still present** — quick sanity check that the merge did not drop our work:
   ```bash
   git diff --stat "$BR" HEAD -- . ':!**/values-*/strings.xml' | tail -5
   git log --oneline upstream/main..HEAD | wc -l   # must be >= our previous count
   ```
   Skim `git diff "$BR" HEAD` for any of our files that were deleted or reverted.
   Check every choice from step 3 landed: kept-out features do not show in the app, removed features the user kept are still there and work, and each has its `Keep out upstream:` / `Keep in Tasnim:` commit.
3. **Code review**: invoke `code-review` on the merge result vs. our branch (`git diff "$BR"...HEAD` — effort `medium`, `high` if conflicts touched rendering/audio/video). Focus on the conflict resolutions and on upstream changes that interact with our features. Fix confirmed findings (one re-review max, same as `save-work`).

If the build cannot run (no SDK/network) say so — never claim it passed.

## 7. Land it and push

```bash
git switch "$BR"
git merge --ff-only "sync/upstream-$STAMP"
git push origin "$BR"
git branch -d "sync/upstream-$STAMP"
```

- Never `push --force`. If `--ff-only` fails, someone pushed to `$BR` meanwhile: `git pull --no-rebase origin "$BR"` on the sync branch, re-verify, then retry.
- Keep the `backup/pre-sync-*` branch locally until the user confirms the app works; delete older backups (`git branch -D`) only when the user agrees.
- Do not push `upstream` tags or the backup branch.

## 8. Report

Short summary (Arabic if the user wrote in Arabic):
- how many upstream commits came in + a few notable ones (fixes/features, not every dependency bump)
- the user's choices: new features taken, new features kept out, upstream removals reverted to keep them (link the `sync-review-<stamp>.md` file)
- conflicted files and how each was resolved (ours / upstream / combined)
- anything from upstream we deliberately kept out (fonts, branding, version bumps) and why
- build + review result
- merge commit hash, branch, and link `https://github.com/sa431322-creator/quran_android/tree/<branch>`
- backup branch name for rollback: `git reset --hard backup/pre-sync-<stamp>` (only if the user asks to roll back — it is destructive)
