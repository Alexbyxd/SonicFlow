# Pase 1 de review follow-ups (bilingual-lyrics)

Fixes for the "Pase 1" slice agreed from `odd/tasks/player-lyrics-review-followups.md`:
broken tests plus user-visible defects. Read this file up to `## Log` before working.

## Specs

- **S1** — The human approved the Pase 1 scope: *"vamos con el paso 1"*.
- **S2** — Pase 1 is exactly the follow-ups marked by their IDs below; the verbatim
  reviewer claims live in `odd/tasks/player-lyrics-review-followups.md` (do not retype them).
  IDs in scope:
  - Slice 1 — R3-001 (ML Kit tests).
  - Slice 4 — R2-003 (`RecapCard` effect key).
  - Slice 5 — R3-001 (`DayRing` today vs no-plays), R3-002 (equalizer phase wrap),
    R3-003 (pulse size inside the 32 dp box).
  - Slice 6 — R3-001 (`TopAlbumsCard` cap before null filter), R3-002 (avatar initial
    surrogate).
  - Slice 7 — R3-002 (bottom-nav hide/show threshold without accumulating motion).
  - Slice 7 corregido — R3-001 (Listen Again queue), R2-001 (stats badge dead click),
    R3-002 (recap header dead click).
  - Slice 8 — R3-001 / R2-001 (dominant album artist not deterministic on case variants).
  - Slice 9 C2 — R2-001 / R3-002 (search field emptiness predicates disagree).
  - Slice 9 C3 — R3-001 (`ArtistTile` blank artist name), R3-002 (avatar initial surrogate).
  - Slice 9 C4 — R3-004 (playback queue sends unsorted list).
  - Slice 9 C5 — R2-001 (playlist duration from unfiltered entities).
- **S3** — Every item in S2 must be fixed and its fix proved by either a new unit test
  (pure logic) or by the reported evidence of the changed exact lines; a finding that does
  not reproduce on the current tree is reported as a verified non-issue instead of edited.
- **S4** — The unit suite (`./gradlew :app:testDebugUnitTest`) and the build
  (`./gradlew :app:assembleDebug`) must pass at the end of the slice.
- **S5** — Each finding fixed is recorded in `odd/tasks/player-lyrics-review-followups.md`
  with its new state once verified.

## Tasks

- T1 | S2, S3 | inline, `c47bab0` | `LibraryCatalog.groupAlbums` raw-name tie-break + RED→GREEN test — done
- T2 | S2, S3 | inline, `ba77553` | `artworkInitial` + `BottomNavScrollGate` helpers with unit tests — done
- T3 | S2, S3 | inline, `ba77553` | home recap UI defects (DayRing, equalizer, pulse, TopAlbumsCard, RecapHeader, Listen Again queue, RecapCard key, HomeScreen gate) — done
- T4 | S2, S3 | inline, `f0d238f` | library UI defects (search emptiness, playlist duration, files queue, ArtistTile label) — done
- T5 | S4, S5 | inline, `docs(odd)` commit | full unit suite + assemble, update the follow-ups doc, record evidence — done, verified

## Log

- L1 (human, verbatim): "lee odd/tasks/player-lyrics-review-followups.md y dime por categoria cual debemos arreglar y demas"
- L2 (human, verbatim): "vamos con el paso 1"
- L3 (evidence): `./gradlew :app:testDebugUnitTest --tests "*MlKitTranslationSourceTest*" --tests "*LibraryCatalogTest*"`
  is BUILD SUCCESSFUL on `3532459`. Slice 1 R3-001 does not reproduce: the fake is built with
  `downloaded = mutableSetOf("es")` (target present, source "en" absent), `MlKitTranslationSource`
  checks and downloads the missing source model, both events fire and the failed-download branch
  is covered by `a failed download still closes the download window`. Recorded as a false
  positive; no edit.
- L4 (decision): no Compose/`androidTest` infra exists in the repo, so composable-only fixes are
  verified by the build plus the changed exact lines; pure logic extracted during Pase 1
  (`artworkInitial`, `BottomNavScrollGate`, `LibraryCatalog.groupAlbums`) is test-first.
- L5 (evidence, RED): `dominant album artist breaks a case-only tie by raw name so input order does not matter`
  FAILED ("6 tests completed, 1 failed") before the comparator change; both new helper test
  files failed to compile (unresolved `artworkInitial` / `BottomNavScrollGate`) before the
  helpers existed.
- L6 (evidence, GREEN): `./gradlew :app:testDebugUnitTest :app:assembleDebug` BUILD SUCCESSFUL
  on the slice tip (including `LibraryCatalogTest`, `ArtworkInitialsTest`,
  `BottomNavScrollGateTest`).
- L7 (delivery slice): the review slice is `3532459..f0d238f` — 3 commits, one per area
  (catalog, home, library). The accumulated branch is far past 400 lines; each Pase stays its
  own small slice.
- L8 (high risk): Task Size item 6 applies — the Compose-only fixes have no test that would
  catch a regression — so independent verification and the native review are due.
- L9 (evidence, independent verification): `gentle-ai-verify` on `3532459..54d37e7` returned met
  for S1-S5 with path:line evidence for each S2 ID, no regressions, and no edits made. It ran
  `./gradlew :app:testDebugUnitTest :app:assembleDebug` in a scratch copy: exit 0, BUILD
  SUCCESSFUL, 28 suites / 194 tests / 0 failures / 0 errors / 0 skipped (`LibraryCatalogTest` 6,
  `ArtworkInitialsTest` 3, `BottomNavScrollGateTest` 4, `MlKitTranslationSourceTest` 13).
- L10 (assess): `gentle_review assess` on the committed range `3532459..54d37e7` returned risk
  medium, 347 changed lines, `reviewDue: false` (under budget), `independentVerifier: false`.
  No native review transaction was opened, so no lineage exists for this slice.
- L11 (open): item 6 stays open by nature — the Compose-only fixes have no automated UI tests
  because the repo has no `androidTest`/Compose test infrastructure.
