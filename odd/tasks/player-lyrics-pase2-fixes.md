# Pase 2 de review follow-ups (bilingual-lyrics): robustez y determinismo

Fixes for the "Pase 2" slice agreed from `odd/tasks/player-lyrics-review-followups.md`
(robustez/crash + determinismo/contratos). Read this file up to `## Log` before working.

## Specs

- **S1** — The human approved the Pase 2 scope: *"dale con el paso 2"*, after the Pase 1
  closure reported that Pase 2 covered "robustez: chunking del IN, key duplicada en
  LazyColumn, rememberSaveable, race del callback de ML Kit, contraste con alfa,
  tie-breakers, tests de zona horaria y streak".
- **S2** — Pase 2 is exactly these follow-up IDs; the verbatim reviewer claims live in
  `odd/tasks/player-lyrics-review-followups.md` (do not retype them):
  - Slice 1 — R3-003 (a failed or timed-out `isModelDownloaded` is read as "missing model"
    and triggers a download; interrupted exceptions swallow the interrupt status),
    R3-002 (the model-download callback carries no request identity, so a superseded
    request can flip the current request out of or into `DOWNLOADING_MODEL`).
  - Slice 2 — R3-001 (`onceSongs` has no deterministic tie-breaker), R3-002 (every
    aggregation test pins UTC; the `timeZone` API and its day/week/month/streak and
    relative-time boundaries are unproved for non-UTC offsets and DST).
  - Slice 3 — R3-002 / R4-001 (one `IN (?,?,…)` query per album id can exceed SQLite's
    bind-variable limit on a large library; `runCatching` hides the failure).
  - Slice 4 — R3-001 (the final fallback returns `scrim` even when it misses 4.5:1),
    R3-002 (contrast measured on uncomposited RGB while `blendColors` interpolates alpha).
  - Slice 9 C1 — R3-001 (same unconditional-scrim fallback in the library copy).
  - Slice 9 C2 — R3-001 (`LazyColumn` keyed by `song.id` without enforcing uniqueness).
  - Slice 9 C5 — R3-001 (create dialog visibility, in-progress playlist name and the
    selected playlist live only in `remember`).
- **S3** — Every S2 item must be fixed and the fix proved by a new unit test (RED before the
  fix) where the changed code is pure logic, or by the reported exact-line evidence where
  it is Compose/Android-bound; a finding that does not reproduce is reported as a verified
  non-issue instead of edited.
- **S4** — `./gradlew :app:testDebugUnitTest :app:assembleDebug` must pass at the end.
- **S5** — Each fixed finding is recorded in `odd/tasks/player-lyrics-review-followups.md`
  with its new state, and the slice boundary is recorded here.

## Tasks

- T1 | S2, S3 | `52ba411` | ML Kit model status check surfaces a failure instead of a download — done
- T2 | S2, S3 | `52ba411` | download callback carries the song identity it belongs to — done
- T3 | S2, S3 | `52ba411` | chunk the album-name `IN` query under the SQLite bind limit — done
- T4 | S2, S3 | `2d090fb` | search hits unique by song id and a key that cannot collide — done
- T5 | S2, S3 | `2d090fb` | playlist dialog, name and selection survive recreation (`rememberSaveable`) — done
- T6 | S2, S3 | `db337d1` | `onceSongs` tie-break + RED→GREEN test — done
- T7 | S2, S3 | `db337d1` | contrast helper: opaque measurement and a guaranteed fallback + tests (both copies) — done
- T8 | S2, S3 | `db337d1` | aggregator non-UTC and DST tests — done
- T9 | S4, S5 | `docs(odd)` | suite + assemble, update the follow-ups doc, record evidence and commits — done

## Log

- L1 (human, verbatim): "dale con el paso 2"
- L2 (scope, quoted from the accepted Pase 1 closure): "pase 2 (robustez: chunking del `IN`,
  key duplicada en `LazyColumn`, `rememberSaveable`, race del callback de ML Kit, contraste
  con alfa, tests de zona horaria y streak)" — "streak" is the Pase 3 contract item
  (Slice 2 R2-002) plus the timezone tests named here as Slice 2 R3-002; only R3-002 is in
  this slice.
- L3 (disposition, RDD): the human paused the native review of this worktree's candidates
  ("Pausar el review nativo") after the provider stopped START in preflight with
  `lens_context_budget_exceeded` for the branch-wide candidate; that disposition stands for
  this slice, and no review is started.
- L4 (evidence, RED): `a failed model status check is a typed failure instead of a download`
  and `an interrupted model status check restores the interrupt and surfaces a typed failure`
  failed before the ML Kit fix (2 of 15); `search returns one hit per song id preferring the
  resolved album name` failed at LibraryCatalogTest:127 before the dedupe;
  `once songs keep a deterministic order when last played timestamps match` failed at
  ListeningRecapAggregatorTest:286 before the tie-break; `a failing scrim still returns a
  color with at least 4_5 to 1 against white` and `translucent accent and background are
  measured on their opaque composite` failed before the contrast fix.
- L5 (evidence, GREEN): `./gradlew :app:testDebugUnitTest :app:assembleDebug` BUILD SUCCESSFUL
  on the integrated slice: 29 suites, 203 tests, 0 failures, 0 errors, 0 skipped;
  `app-debug.apk` produced. T2, T3 and T5 are Android/Compose-bound and rest on exact-line
  evidence (`PlayerLyricsStateController.kt:201-202`, `PlayerSharedViewModel.kt:249-274`,
  `LibraryPlaylistsTab.kt:84-90`).
- L6 (delivery slice): `ffaa32b..db337d1` — 3 code commits (lyrics+viewmodel, library UI,
  recap determinism/contrast) plus this docs commit.
- L7 (open): the non-UTC and DST tests passed before any production change; no timezone bug
  was exposed, so T8 added coverage only.
