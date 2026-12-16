# Pase 4 de review follow-ups (bilingual-lyrics): limpieza, deuda y cierre

Last triage pass over `odd/tasks/player-lyrics-review-followups.md`: the 23 rows still
pending (cleanup, dead code, duplication, constants) plus the quick fixes the Pase 3
per-commit reviews left as advisory findings. Read this file up to `## Log` before working.

## Specs

- **S1** — The human approved Pase 4: *"vamos con el paso 4"*, after the Pase 3 closure
  reported 23 pending rows (Pase 4 cleanup) and offered to start with the three quick
  fixes from the Pase 3 reviews.
- **S2** — Pase 4 covers exactly these follow-up IDs from
  `odd/tasks/player-lyrics-review-followups.md` (verbatim claims live there):
  - Slice 4 — R2-002 (recentSongItem positional sentinels + wall clock), R2-004
    (`animatedBarFraction` no-op branches), R2-005 (unexplained `0.06f`/900 ms constants),
    R3-003 (mapper embeds `System.currentTimeMillis()`).
  - Slice 5 — R2-002 (`artistSongItem` sentinel SongItem), R2-003 (hour-axis labels
    hard-coded 5 items against 24 buckets).
  - Slice 6 — R2-001 (TopAlbumsCard throwaway SongItem + artworkUrl mutation), R2-002
    (LoopColumn `accent` mixes styling with the hard-coded "1×" label), R2-003
    (`relativeTimeLabel` raw string key + `else` days-ago), R2-004 (ListenAgainCard row and
    inner play button duplicate the click target).
  - Slice 8 — R2-003 (`CatalogSong.dateAdded` "dead" state).
  - Slice 9 C1 — R2-002 (new helpers with no call site).
  - Slice 9 C3 — R2-001 (empty-state + grid duplicated between album and artist branches),
    R2-002 (`AlbumView` → string mapping repeated), R2-003 (vinyl geometry/press tuning as
    unnamed literals).
  - Slice 9 C4 — R2-001 (`localCount` dead payload), R2-003 (row and play button duplicate
    the playback lambda).
  - Slice 9 C5 — R2-002 (`reducedMotion` threaded into `PlaylistCard` and never read).
  - Bookkeeping rows — Slice 7 R3-001 and R2-001 are already resolved by the slice 7
    re-review (`59e3c31`); Slice 7 R2-002 is covered by the named `BottomNavScrollGate`
    threshold from `ba77553`; the two Compose-test suggestions (Slice 6 R3-003, Slice 9 C2
    R3-003) are declined because the repo has no `androidTest`/Compose test infrastructure.
- **S3** — Pase 4 also closes the advisory findings the Pase 3 per-commit reviews left:
  - `406136a` / `review-5de6b8499fa7d92f` R2-001 and R2-002 (streak test name/coverage;
    duplicate timezone test).
  - `8da9581` / `review-2857f2431357610e` R2-001 (KDoc says "38% accent" but the blend moves
    38% toward the background) and R3-001 (`HomeRecapContent` treats any null as the empty
    state, but `listeningRecapFlow` is a `stateIn` whose synthetic initial value is null).
  - `45a0ae4` / `review-100fa8f856cb32f3` R2-001 and R3-001 (`produceState` keeps the stale
    clock when `sortOrder` changes, so returning to DATE_ADDED can show stale headers).
- **S4** — Every S2/S3 item is fixed and proved by a new JVM test where the change is pure
  logic, or by exact-line evidence where it is Compose/Android-bound; a finding that does
  not reproduce is recorded as a verified non-issue instead of edited.
- **S5** — `./gradlew :app:testDebugUnitTest :app:assembleDebug` must pass at the end, each
  finding's state is recorded in the follow-ups document, and delivery follows repo
  practice: per-commit native reviews, a `review/<slice>` PR into
  `feature/bilingual-lyrics`, merge and sync.

## Tasks

- T1-T9 | S2, S3 | `2b1d916` | home recap cleanup + aggregator time bucket + AD-1 + AD-4 + the home half of the shared contrast helper — done
- T10-T14 | S2, S3 | `551436b` | library cleanup + AD-3 + `dateAdded` documentation + the library half of the shared helper — done
- T15 | S3 | `2b1d916` / `551436b` | one shared `blendColors`/`accentForWhiteText` in `ui/ContrastColors.kt` with corrected KDoc, duplicates removed, single-implementation test — done
- T16 | S5 | `docs(odd)` + review commits | suite + assemble, follow-ups states, per-commit reviews, PR, merge, sync — done

## Log

- L1 (human, verbatim): "vamos con el paso 4"
- L2 (bookkeeping decisions, T17): Slice 7 R3-001 and R2-001 are already fixed by the slice 7
  re-review (`59e3c31`); Slice 7 R2-002 is covered by `ba77553` (named `thresholdPx` on
  `BottomNavScrollGate`); Slice 9 C1 R2-002 does not reproduce on current code (every helper
  listed there has a call site now: `toCatalogSong`, `LibraryBackgroundCover`,
  `formatArtistAlbum`, `accentForWhiteText`, `blendColors`); Slice 8 R2-003 does not
  reproduce as stated because `LibraryScreen` sorts search results by `CatalogSong.dateAdded`
  — the field is documented instead of removed; Slice 6 R3-003 and Slice 9 C2 R3-003 are
  declined (no androidTest/Compose infrastructure; build + readback stands).
- L3 (evidence basis for AD-4): `PlayerSharedViewModel.listeningRecapFlow` is
  `combine(...).map { if (events.isEmpty()) null else ... }.stateIn(bgScope,
  WhileSubscribed(5000), null)` — the synthetic initial null is what flashes the empty CTA;
  Room's history flow emits real rows on first collection.
- L4 (evidence, RED): the aggregator test edits failed to compile with unresolved
  `RecapRelativeTime`/`relativeTime` before the enum existed; AccentContrastTest failed to
  resolve `accentForWhiteText`/`blendColors` before `ui/ContrastColors.kt` existed. The other
  fixes are Compose/KDoc-bound and rest on exact-line evidence.
- L5 (evidence, GREEN): `./gradlew :app:testDebugUnitTest :app:assembleDebug` BUILD SUCCESSFUL:
  30 suites, 216 tests, 0 failures, 0 errors, 0 skipped; app-debug.apk produced. One grep confirms
  one definition each of `blendColors` and `accentForWhiteText`, both in `ui/ContrastColors.kt`.
- L6 (delivery slice): `07c1026..` — commit `2b1d916` (home recap + aggregator + shared contrast
  helper, home side), `551436b` (library cleanup + catalog doc + shared helper, library side),
  plus the docs commit.
