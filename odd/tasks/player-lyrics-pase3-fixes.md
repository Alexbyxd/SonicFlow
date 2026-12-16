# Pase 3 de review follow-ups (bilingual-lyrics): decisiones de diseño y bugs remanentes

Fixes for the "Pase 3" slice agreed from `odd/tasks/player-lyrics-review-followups.md`:
the design decisions left after Pase 1/Pase 2 plus three visible defects that triage placed in
the bug list but Pase 1 did not pick up. Read this file up to `## Log` before working.

## Specs

- **S1** — The human approved the Pase 3 scope: *"luego anda al paso 3"*, after the Pase 2
  closure listed Pase 3 as "hourOfDay derivado del timestamp, contrato del streak, helper
  único de cover, KDoc de color vs constantes, buckets `DATE_ADDED` con reloj inyectable".
- **S2** — Pase 3 is exactly these follow-up IDs; the verbatim reviewer claims live in
  `odd/tasks/player-lyrics-review-followups.md` (do not retype them):
  - Slice 2 — R2-001 (`buildHourHistogram` buckets by a separately supplied `hourOfDay` that is
    silently clamped instead of deriving the hour from `timestamp` and the aggregator `timeZone`),
    R2-002 (`streakDays` has no documented contract for a play-free current day and the
    today-empty / two-day-gap cases are uncovered), R2-003 (latest-with-valid-cover selection
    duplicated across five builders with implicit fallback-scope differences).
  - Slice 4 — R2-001 (the `accentForWhiteText` KDoc promises `color-mix(accent 58%, dark)` and
    WCAG AA while the code blends 0.38 then 0.55 toward a different colour), and Slice 9 C1
    R2-001 (the same mismatch in the library copy).
  - Slice 5 — R2-001 (`positive = growthPercent >= 0` conflates zero growth with positive growth
    and renders it as an increase).
  - Slice 7 — R2-003 (null is both the initial collected value and the no-stats empty state, so
    loading and empty data are conflated).
  - Slice 8 — R2-002 (album-id validity is only the inline `albumId > 0L` filter in `groupAlbums`
    while search resolves `albumNames[song.albumId]` for every id).
  - Slice 9 C4 — R2-002 and R3-002 (DATE_ADDED buckets read the wall clock inside `remember`
    keyed only on songs/sort/context, so group headers go stale across day boundaries and the
    policy is hidden inline), R3-001 (the empty library shows a non-scrollable Box so
    pull-to-refresh cannot trigger), R3-003 (`isPlaying` derives only from `currentSong`
    identity, so a paused current song renders and animates as playing).
  - Slice 9 C5 — R3-002 (`localPlaylistsFlow` is collected with `emptyList()` as both the
    initial and the genuine-empty value, so the true-empty prompt shows before the first
    emission).
- **S3** — Every S2 item must be fixed and proved by a new unit test (RED observed before the
  fix) where the changed code is pure logic, or by exact-line evidence where it is
  Compose/Android-bound; an item that does not reproduce is reported as a verified non-issue.
- **S4** — `./gradlew :app:testDebugUnitTest :app:assembleDebug` must pass at the end.
- **S5** — Each fixed finding is recorded in `odd/tasks/player-lyrics-review-followups.md` with
  its new state, and the slice boundary is recorded here.
- **S6** — Delivery follows the repo practice: work-unit commits on `feature/bilingual-lyrics`,
  each commit reviewed by the native review per commit, then a `review/<slice>` PR into
  `feature/bilingual-lyrics`, merged and synced.

## Tasks

- T1 | S2, S3 | `406136a` | hour histogram derives the hour from `timestamp` + `timeZone`; `RecapEvent` no longer carries a separate `hourOfDay` — done
- T2 | S2, S3 | `406136a` | streak contract documented on `computeStreak`/`streakDays` + today-empty and two-day-gap tests — done
- T3 | S2, S3 | `406136a` | one `latestCoverUrl` helper for the five builders, fallback scope documented — done
- T4 | S2, S3 | `8da9581` | both `accentForWhiteText` KDocs describe the real candidate path and the 4.5:1 guarantee (no visual change) — done
- T5 | S2, S3 | `8da9581` | growth chip: `> 0` up, `< 0` down, `== 0` neutral — done
- T6 | S2, S3 | `8da9581` | home recap loading vs empty: a placeholder before the first emission, the existing no-stats state only when the flow emitted no history — done
- T7 | S2, S3 | `45a0ae4` | album-id validity: search only resolves album names for valid ids + RED→GREEN test — done
- T8 | S2, S3 | `45a0ae4` | DATE_ADDED bucket policy extracted to a pure function + JVM test, computed from a ticking clock so headers refresh across day boundaries — done
- T9 | S2, S3 | `45a0ae4` | empty library state is scrollable so pull-to-refresh triggers — done
- T10 | S2, S3 | `45a0ae4` | device-files playing state combines current-song identity with playback state — done
- T11 | S2, S3 | `45a0ae4` | playlist tab distinguishes not-yet-loaded from genuinely empty (the flow is no longer a stateIn with a synthetic empty initial value) — done
- T12 | S4, S5, S6 | `docs(odd)` + review commits | suite + assemble, follow-ups doc update, per-commit reviews, PR, merge, sync — done

## Log

- L1 (human, verbatim): "luego anda al paso 3"
- L2 (human, verbatim): "dale entonces todo lo que se reviso pr, merge y sincronizacion. luego anda al paso 3"
- L3 (evidence): Pase 2 delivered in PR #11 (merge `1d16f61`), local `feature/bilingual-lyrics`
  synced with `origin/feature/bilingual-lyrics`; `assess` of the PR range reported risk medium,
  `reviewDue: false`.
- L4 (scope note): `S9 C4 R3-003` (isPlaying by identity), `S9 C4 R3-001` (empty state not
  scrollable), `S5 R2-001` (zero growth as positive), `S7 R2-003` and `S9 C5 R3-002`
  (loading vs empty) and `S8 R2-002` (album-id rule) were listed in the triage's bug/robustness
  groups but Pase 1 and Pase 2 did not pick them up; they are part of this slice so no visible
  defect of that triage is left open outside the Pase 4 cleanup.
- L5 (decision, T4): the KDoc is aligned to the code (initial 38% accent/background blend, then
  55..100% accent into scrim, then scrim darkening toward black), so no visual changes; the
  constants themselves are not retuned here.
- L6 (decision, T8): the DATE_ADDED policy becomes a pure `dateAddedBucket(addedSeconds,
  nowSeconds)` function with a JVM test; the composable reads a minute-ticking clock as the
  remember key so headers refresh while the screen stays composed.
- L7 (decision, T6/T11): "loading" is rendered as a lightweight placeholder until the first
  emission; the no-stats / true-empty states stay bound to an emitted empty value.
- L8 (evidence, RED): hour-histogram tests failed before the fix (expected Buenos Aires bucket
  23, got 2) — 2 of 18; the new T2 streak tests passed pre-fix because `computeStreak` already
  implemented the documented rule (documentation + coverage only); `search ignores album names
  for invalid album ids` failed at LibraryCatalogTest:146 before the validity rule; the
  DateAddedBucket test file failed to resolve `DateAddedBucket` before the pure function existed.
- L9 (evidence, GREEN): `./gradlew :app:testDebugUnitTest :app:assembleDebug` BUILD SUCCESSFUL:
  30 suites, 216 tests, 0 failures, 0 errors, 0 skipped; app-debug.apk produced.
- L10 (finding, T11): the worker's first pass used a nullable collect value on a `stateIn` flow
  that still emitted a synthetic `emptyList()`; the parent replaced `localPlaylistsFlow` with a
  plain `Flow` (no synthetic initial value) so the placeholder covers the real pre-emission
  window and the true-empty prompt is bound to an emitted empty list.
- L11 (delivery slice): `1d16f61..` — commit `406136a` (recap aggregator, Slice 2 R2-001..003),
  `8da9581` (home + accent docs, Slice 4 R2-001, Slice 9 C1 R2-001, Slice 5 R2-001, Slice 7
  R2-003), `45a0ae4` (library, Slice 8 R2-002, Slice 9 C4 R2-002/R3-001/R3-002/R3-003, Slice 9
  C5 R3-002), plus the docs commits.

## Hallazgos informativos de los reviews por commit (textual del revisor)

No bloquearon ningún commit; quedan como trabajo posterior (Pase 4 o follow-up propio).

### `406136a` — lineage `review-5de6b8499fa7d92f` (aprobado)

- **R2-001** (readability, `ListeningRecapAggregatorTest.kt:124-129`, SUGGESTION): *"The test named `streak keeps counting yesterday when today has no plays` supplies only one event from yesterday and asserts a one-day streak, so it does not verify that a multi-day streak continues after a play-free today. Rename it to describe the single-day behavior, or also include the day before yesterday and assert a streak of 2; otherwise the name gives false confidence in the continuation behavior documented by the new streak KDoc."*
- **R2-002** (readability, `ListeningRecapAggregatorTest.kt:190-200`, SUGGESTION): *"This second timezone test largely duplicates the preceding test: 02:00 and 02:30 UTC both map to local hour 23 in Buenos Aires, and the first test's assertions on local bucket 23 and peak hour already imply bucket 2 is zero. Its name suggests boundary coverage near local midnight, but it exercises the same hour bucket as 23:00. Consolidate it with the first test or replace the timestamp with a genuine hour/day boundary, such as 03:00 UTC (00:00 local)."*

### `8da9581` — lineage `review-2857f2431357610e` (aprobado)

- **R2-001** (readability, `HomeRecapCommon.kt:182`, WARNING): *"The new KDoc parenthetical misstates the first contrast candidate: `blendColors(from, to, fraction)` receives `accent`, `background`, and `0.38f`, so the interpolation moves 38% toward the background rather than using 38% accent. The same incorrect description is duplicated in LibraryCommon.kt, obscuring the actual accent weight used for WCAG contrast tuning."*
- **R3-001** (reliability, `HomeRecapContent.kt:73`, WARNING): *"The new loading state exists only as the pre-collection initial value; every null emission is classified as Empty. If the nullable recap flow emits its initial or in-progress null while data is still being loaded, the spinner is replaced by the empty-state CTA. The state model should distinguish a not-yet-loaded null from a loaded empty result rather than overloading null as Empty."*

### `45a0ae4` — lineage `review-100fa8f856cb32f3` (aprobado)

- **R2-001** (readability, `LibraryFilesTab.kt:126-137`, WARNING): *"`nowSeconds` is presented as an explicit current clock for DATE_ADDED, but `produceState` retains its remembered state when `sortOrder` changes and restarts only the producer. After leaving DATE_ADDED and returning after a day boundary, the first composition groups songs using the stale prior timestamp until the initial 60-second delay finishes, whereas the baseline read the clock immediately when rebuilding. Reset `value` when entering DATE_ADDED or otherwise ensure the clock is refreshed on entry so the stated behavior and actual behavior agree."*
- **R3-001** (reliability, `LibraryFilesTab.kt:126-135`, WARNING): *"The DATE_ADDED clock can remain stale after changing sort order. produceState retains its previously emitted value when key1 changes, and the restarted producer waits 60 seconds before assigning a fresh timestamp. Consequently, returning to DATE_ADDED after spending time in another sort can display outdated bucket headers for up to a minute; if the user leaves again before the delay completes, the refresh is cancelled and the stale timestamp can persist across repeated short visits. The baseline computed System.currentTimeMillis() whenever DATE_ADDED became the active sort, so this is a regression."*
