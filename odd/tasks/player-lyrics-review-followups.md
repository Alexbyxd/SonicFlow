# Review findings del feature bilingual-lyrics (pendientes de decidir)

Hallazgos **informativos, no bloqueantes** que devolvió el review nativo RDD en cada slice.
Ninguno abrió corrección ni reabre su review. El humano decidió guardarlos para más adelante
definir cuáles se arreglan y cuáles no.

- Estado: **Pase 1, Pase 2, Pase 3 y Pase 4 aplicados** (Pase 1: `c47bab0`, `ba77553`, `f0d238f`; Pase 2: `52ba411`, `2d090fb`, `db337d1`; Pase 3: `406136a`, `8da9581`, `45a0ae4`; Pase 4: `2b1d916`, `551436b`). No queda ningún hallazgo en "Pendiente de decidir": los que no se arreglaron están marcados con su motivo.
- Detalle de cada pase: `odd/tasks/player-lyrics-pase1-fixes.md`, `odd/tasks/player-lyrics-pase2-fixes.md`, `odd/tasks/player-lyrics-pase3-fixes.md` y `odd/tasks/player-lyrics-pase4-fixes.md`.
- Los textos de `Claim` son la cita textual del revisor, sin editar.
- Los slices se revisaron uno por uno; cada uno tiene su lineage y su commit (el hash puede
  cambiar si se rebasea la rama). Los slices con findings niveles: `WARNING` y `SUGGESTION`.
- Slice 3: R3-001 CRITICAL fue corregido y validado en el propio slice (no está en esta lista).

## Slice 1 — `feat(player): translate lyrics on-device and show the model download`

Commit `afe2c07` · lineage `review-c65db721403c3097` · 400 líneas · lentes: risk, reliability (+ refuter).

| ID | Lente | Ubicación | Severidad | Estado |
| --- | --- | --- | --- | --- |
| R3-001 | reliability | `app/src/test/java/com/alexbyxd/sonicflow/data/lyrics/translate/MlKitTranslationSourceTest.kt:11` | WARNING | No reproduce (falso positivo verificado) |
| R3-002 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/viewmodel/PlayerSharedViewModel.kt:856-858` | WARNING | Corregido en `52ba411` |
| R3-003 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/data/lyrics/translate/MlKitTranslationEngineImpl.kt:35-45` | WARNING | Corregido en `52ba411` |

- **R3-001** · *"Both added ML Kit source tests construct FakeMlKitTranslationEngine with the Spanish model already present in the downloaded set, then translate to Spanish and assert a true/false download window. Because the model is reported present, download is skipped, no listener events are emitted, and the assertions cannot pass; the failed-download branch is also never exercised."*
- **R3-002** · *"The model-download callback forwards only a Boolean to the shared controller, without the song or request identity used when completing a translation. setModelDownloading accepts callbacks whenever the current state is TRANSLATING or DOWNLOADING_MODEL, so on a rapid track switch a superseded request can flip the new request out of or into DOWNLOADING_MODEL, hiding the download notice while the new model is still downloading or showing it for the wrong request."*
- **R3-003** · *"isModelDownloaded now catches every await failure and returns false, which callers interpret as a missing model and therefore attempt to download. A timed-out or failed model-status check can consequently trigger an unnecessary download attempt and delay fallback for up to the download timeout instead of surfacing the status-check failure; interrupted exceptions are also swallowed without restoring interrupt status."*

## Slice 2 — `feat(recap): add the listening recap aggregator`

Commit `7705a1b` · lineage `review-ef4c18bc84f0ba7b` · 655 líneas · lentes: readability, reliability.

| ID | Lente | Ubicación | Severidad | Estado |
| --- | --- | --- | --- | --- |
| R2-001 | readability | `app/src/main/java/com/alexbyxd/sonicflow/viewmodel/ListeningRecapAggregator.kt:184-188` | WARNING | Corregido en `406136a` |
| R2-002 | readability | `app/src/main/java/com/alexbyxd/sonicflow/viewmodel/ListeningRecapAggregator.kt:318-329` | SUGGESTION | Corregido en `406136a` |
| R2-003 | readability | `app/src/main/java/com/alexbyxd/sonicflow/viewmodel/ListeningRecapAggregator.kt:205-209` | SUGGESTION | Corregido en `406136a` |
| R3-001 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/viewmodel/ListeningRecapAggregator.kt:165-166` | SUGGESTION | Corregido en `db337d1` |
| R3-002 | reliability | `app/src/test/java/com/alexbyxd/sonicflow/viewmodel/ListeningRecapAggregatorTest.kt:13` | SUGGESTION | Corregido en `db337d1` |

- **R2-001** · *"`buildHourHistogram` buckets by the separately supplied `RecapEvent.hourOfDay` (silently clamping it) instead of deriving the hour from `timestamp` and the `timeZone` used by every other temporal calculation. The API does not state that both must share a zone, so a caller can produce a histogram from one clock and day/week/month windows from another; this duplicated time representation obscures which zone governs the recap. Derive the hour inside the aggregator, or document and enforce the invariant rather than silently clamping invalid values."*
- **R2-002** · *"`streakDays` has no documented contract for a play-free current day: `computeStreak` silently rewinds one day when today has no play, while any other gap ends the streak. The streak test only exercises a played-today case, so this non-obvious business rule can be changed accidentally or interpreted differently by callers. Document the rule and cover both today-empty/yesterday-active and two-day-gap cases, or encapsulate the rule in a named predicate."*
- **R2-003** · *"Latest-with-valid-cover selection is duplicated across five builders using repeated sort-plus-`firstOrNull`, with implicit differences in fallback scope: the top artist falls back to all history, while albums, tracks, and recent songs only inspect the selected period. Because this policy is embedded inline, changes to cover precedence or tie handling must be synchronized manually and can silently diverge. Extract a named helper that accepts the event scope and documents the fallback."*
- **R3-001** · *"onceSongs has no deterministic tie-breaker: songs sharing the same lastPlayedAt retain the encounter order produced by grouping and the input event order, so equivalent event sets ordered differently can expose different list ordering. Add a stable secondary key and a test with reversed equal-timestamp input."*
- **R3-002** · *"Every aggregation test fixes the time zone to UTC, leaving the explicit timeZone API and its day, week, month, streak, and relative-time boundaries unproved for non-UTC offsets and DST transitions. Add externally observable assertions using a non-UTC zone around a DST change."*

## Slice 3 — `feat(recap): expose the aggregated recap flow and album names`

Commit `89797c7` (corregido) · lineage `review-dfb0cec037df3cac` · 224 líneas · lentes: resilience, reliability (+ refuter + validador dirigido). R3-001 CRITICAL corregido y aprobado por el validador; los dos siguientes son informativos.

| ID | Lente | Ubicación | Severidad | Estado |
| --- | --- | --- | --- | --- |
| R3-002 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/viewmodel/PlayerSharedViewModel.kt:85-86` | WARNING | Corregido en `52ba411` |
| R4-001 | resilience | `app/src/main/java/com/alexbyxd/sonicflow/viewmodel/PlayerSharedViewModel.kt:86` | WARNING | Corregido en `52ba411` |

- **R3-002** · *"libraryAlbumNames sends every distinct local album id to one queryAlbumNames call. That helper builds a single IN clause with one bind parameter per id, so a large but valid library can exceed SQLite's bind-variable limit; the query then throws, runCatching swallows the failure, and album names are returned as an empty or partial map."*
- **R4-001** · *"The new album-name flow passes every distinct album id in the local library to queryAlbumNames in one call; that helper builds a single bound IN clause, so a large library can exceed Android SQLite's host-parameter limit (for example 999 on older supported releases). The resulting query exception is caught, leaving the album-name map empty and silently dropping all unresolved recap albums until the flow is retriggered."*

## Slice 4 — `refactor(home): share the recap primitives`

Commit `fa325d66` · lineage `review-3874d7f57538968f` · 193 líneas · lentes: readability, reliability.

| ID | Lente | Ubicación | Severidad | Estado |
| --- | --- | --- | --- | --- |
| R2-001 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapCommon.kt:178-192` | WARNING | Corregido en `8da9581` |
| R2-002 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapCommon.kt:154-164` | WARNING | Corregido en `2b1d916` |
| R2-003 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapCommon.kt:44-51` | WARNING | Corregido en `ba77553` |
| R2-004 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapCommon.kt:133-142` | SUGGESTION | Corregido en `2b1d916` |
| R2-005 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapCommon.kt:143-146` | SUGGESTION | Corregido en `2b1d916` |
| R3-001 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapCommon.kt:192` | WARNING | Corregido en `db337d1` |
| R3-002 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapCommon.kt:183` | WARNING | Corregido en `db337d1` |
| R3-003 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapCommon.kt:163` | SUGGESTION | Corregido en `2b1d916` |

- **R2-001** · *"The KDoc promises the artboard's color-mix(accent 58%, dark) recipe and WCAG AA contrast for any cover palette, but the code blends only 0.38 toward `background`, starts the retry search at 0.55 toward a different color (`scrim`), and returns `scrim` without checking contrast; the unexplained 0.38, 0.55, and 0.05 constants and the doc/code mismatch obscure the intended color math and can yield a background that neither matches the documented recipe nor satisfies the documented contrast guarantee."*
- **R2-002** · *"`recentSongItem` constructs `SongItem` with seven positional arguments, including unexplained literals `-1L`, `0L`, and a seconds-valued timestamp; the call site does not name which fields those represent, so a field reorder or timestamp-unit change would silently populate the wrong fields."*
- **R2-003** · *"`LaunchedEffect(reducedMotion)` reads `index` in the stagger delay but keys only on `reducedMotion`; if the same composition slot is reused with a new index, the effect retains the old index and reveal state, so the stagger can be wrong on list updates."*
- **R2-004** · *"In `animatedBarFraction`, `remember(key, reducedMotion)` already initializes `started` to `reducedMotion`, so the effect's `if (reducedMotion) started = true` branch and the subsequent `started = false` reset are no-ops; the redundant state writes obscure that only the post-delay `started = true` changes behavior."*
- **R2-005** · *"The `0.06f` starting bar fraction is an unexplained visual constant: while `started` is false the bar animates toward 6% rather than zero, so bars never begin empty, and the reason for that non-zero baseline (and the 900ms duration) is not documented."*
- **R3-001** · *"The final fallback returns scrim unconditionally even when scrim itself does not reach the 4.5 contrast threshold; a valid medium-dark tinted scrim can therefore leave white text below WCAG AA despite the function's guarantee. Fall back to a guaranteed dark color or verify the final value."*
- **R3-002** · *"Contrast is calculated from uncomposited RGB luminance while blendColors interpolates alpha, so translucent accent, background, or scrim colors can pass the check even though their rendered composite over the screen surface fails. Require opaque inputs or composite against the actual backdrop before measuring."*
- **R3-003** · *"`recentSongItem` embeds System.currentTimeMillis() divided by 1000, so the same RecapRecentSong maps to a different SongItem whenever the wall clock crosses a second boundary. This makes the mapper nondeterministic and can expose unstable equality values to Compose consumers; accept an explicit timestamp or establish it once."*

## Slice 5 — `feat(home): recap activity, top artist and hour cards`

Commit `812946dc` · lineage `review-48ba10268b4ae637` · 645 líneas · lentes: readability, reliability.

| ID | Lente | Ubicación | Severidad | Estado |
| --- | --- | --- | --- | --- |
| R2-001 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapStatsCards.kt:519` | WARNING | Corregido en `8da9581` |
| R2-002 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapStatsCards.kt:459-469` | SUGGESTION | Corregido en `2b1d916` |
| R2-003 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapStatsCards.kt:620` | SUGGESTION | Corregido en `2b1d916` |
| R3-001 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapStatsCards.kt:202-242` | WARNING | Corregido en `ba77553` |
| R3-002 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapStatsCards.kt:479-499` | WARNING | Corregido en `ba77553` |
| R3-003 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapStatsCards.kt:218-224` | SUGGESTION | Corregido en `ba77553` |

- **R2-001** · *"`positive = growthPercent >= 0` conflates zero growth with positive growth, so a realistic zero-change value is rendered with `ArrowUpward` and positive styling. The misleading name hides that the zero case is treated as an increase."*
- **R2-002** · *"`artistSongItem` fabricates a `SongItem` using opaque sentinel values (`-1L`, `0L`), duplicates the artist name into title and artist, and injects the current epoch time. This obscures which fields are meaningful to the artwork consumer and makes future coupling to those synthetic fields risky."*
- **R2-003** · *"The hour-axis labels are a hard-coded five-item list while the bars come from `hourHistogram.buckets`; the code neither states nor enforces the assumed 24-bucket layout, so changes to the histogram shape could silently desynchronize the labels, animation delay, and peak-hour indexing."*
- **R3-001** · *"The `isToday` branch takes precedence over `hasPlays`, so a today entry with zero plays renders a filled gradient ring and play icon instead of the empty/no-plays state. This contradicts the legend and visually reports a listened day when no plays occurred."*
- **R3-002** · *"The equalizer phase restarts from 2π to 0, but `waveB` depends on `phase * 0.7f`. Its argument therefore jumps by 1.4π at every wrap, causing a visible discontinuity in the bars every 2.6-second animation cycle."*
- **R3-003** · *"The pulse layer requests a 30–38 dp size inside a fixed 32 dp parent. Because `Modifier.size` is constrained by the parent maximum, the pulse stops growing at 32 dp and loses most of its intended expansion."*

## Slice 6 — `feat(home): recap albums, loop and new artists cards`

Commit `347fa214` (antes de rebase `347fa214`) · lineage `review-16785de69be8d458` · 487 líneas · lentes: readability, reliability.

| ID | Lente | Ubicación | Severidad | Estado |
| --- | --- | --- | --- | --- |
| R2-001 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapListCards.kt:84-95` | WARNING | Corregido en `2b1d916` |
| R2-002 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapListCards.kt:214-232` | WARNING | Corregido en `2b1d916` |
| R2-003 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapListCards.kt:390-395` | SUGGESTION | Corregido en `2b1d916` |
| R2-004 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapListCards.kt:427-473` | SUGGESTION | Corregido en `2b1d916` |
| R3-001 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapListCards.kt:75-76` | WARNING | Corregido en `ba77553` |
| R3-002 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapListCards.kt:348` | WARNING | Corregido en `ba77553` |
| R3-003 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapListCards.kt:61` | SUGGESTION | No se arregla (decisión de triage: sin infra androidTest/Compose) |

- **R2-001** · *"TopAlbumsCard constructs a throwaway SongItem using positional sentinel values (-1L, empty artist, null fields, 0L durations) and then mutates artworkUrl solely to feed SongArtworkImage. This obscures which fields the artwork path actually depends on and couples album cover rendering to unrelated SongItem shape; a future SongItem field change can silently alter cover behavior. Prefer a dedicated artwork model or named factory."*
- **R2-002** · *"LoopColumn's `accent` boolean changes both styling and data presentation: non-accent columns hardcode the label \"1×\", while the bar width below always uses song.playCount and maxCount is computed across both loop and once lists. This splits the once-only invariant between model data and a UI literal. If a once entry ever has playCount != 1, label and bar disagree; if the invariant is guaranteed, the hardcoded label and onceSongs max calculation are duplicated. Use song.playCount consistently or separate visual accent from count formatting."*
- **R2-003** · *"relativeTimeLabel uses a raw string key and an `else` branch that treats every unknown key as days-ago. A new or renamed time bucket will compile but silently render a days-ago label instead of being rejected or explicitly handled. Use an enum/sealed time representation or an explicit unknown-key path."*
- **R2-004** · *"ListenAgainCard attaches the same onPlay(song) action to both the entire row and the inner play button. This creates nested duplicate click targets and exposes the same action twice semantically; future playback handling can drift between the two handlers. Keep one click target or centralize the interaction on a single surface."*
- **R3-001** · *"The card caps albums with take(10) before skipping entries whose nullable name is null. A null-named entry among the first ten therefore reduces the visible card count even when named albums exist later in the list. Filter named albums before applying the cap, or iterate until ten displayable albums have been emitted."*
- **R3-002** · *"The avatar initial uses take(1), which takes one UTF-16 code unit and can split a surrogate pair for an artist name beginning with an emoji or astral Unicode character. The avatar can then render a replacement glyph instead of the first character; extract the initial by Unicode code point."*
- **R3-003** · *"The new card logic has no accompanying externally observable assertions in the candidate. Its cap/null filtering, empty-list output, reduced-motion behavior, and current-song highlighting branches are therefore unproved by tests; add the cheapest Compose-level assertions for those externally visible states."*

## Slice 7 — `feat(home): move the listening recap to Inicio`

Commit `0fb54450` · lineage `review-ee9e601fe679cfdc` · 536 líneas · lentes: readability, reliability. **Review ESCALADO** (`stop` terminal, no aprobado): R3-001 severo (CRITICAL) con causalidad desconocida → decisión del maintainer.

| ID | Lente | Ubicación | Severidad | Causalidad | Estado |
| --- | --- | --- | --- | --- | --- |
| R3-001 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeScreen.kt:65-68` | **CRITICAL** | unknown (escalado) | Corregido en el re-review del slice 7 (`59e3c31`) |
| R2-001 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeScreen.kt:29` | WARNING | introduced | Corregido en el re-review del slice 7 (`59e3c31`) |
| R2-002 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapContent.kt:212` | WARNING | introduced | Corregido en `ba77553` |
| R2-003 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapContent.kt:57-61` | WARNING | introduced | Corregido en `8da9581` |
| R3-002 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeScreen.kt:43-46` | WARNING | introduced | Corregido en `ba77553` |
| R3-003 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapContent.kt:212` | WARNING | introduced | Corregido en `ba77553` |

- **R3-001** (escalado, CRITICAL) · *"HomeScreen still accepts the explicit onOpenLibrary callback, but the new body only emits HomeRecapContent and never invokes or forwards it; the replacement empty-recap state has no open-library action. Caller-supplied navigation is silently ignored, and the baseline empty-home route to the library is lost."* — **verificado contra la base**: en `e9a8719` `HomeScreen` llamaba `onOpenLibrary` en `HomeEmptyState` (botón de abrir biblioteca, línea 247) y `MainActivity` sigue pasándolo; el candidato conserva el parámetro (línea 29) y nunca lo usa. El revisor lo marcó `unknown` y por eso escaló en vez de corregir.
- **R2-001** · *"HomeScreen still exposes onOpenLibrary, but the rewritten body never invokes it. Callers appear to wire library navigation that is now silently dropped, leaving a dead callback contract."*
- **R2-002** · *"The recap-header Surface is clickable but its onClick handler is empty. This creates an interactive control with button semantics that silently performs no action, obscuring whether the control is unfinished or intentionally decorative."*
- **R2-003** · *"The recap stream uses null as its initial collected value and immediately renders that null as the no-stats empty state. Loading and genuinely empty data are therefore conflated, allowing the empty-state copy to appear while recap data is still pending and preventing the UI from expressing those states differently."*
- **R3-002** · *"The bottom-navigation hide/show decision compares each individual consumed.y delta against a fixed 10 px threshold without accumulating motion. A slow drag whose per-dispatch deltas remain within the threshold never calls either animation, so the new behavior fails for realistic slow scrolling."*
- **R3-003** · *"The header renders an enabled clickable Surface with recap-stats content description but an empty onClick handler. Tapping it exposes button feedback and semantics while performing no action."*

### Slice 7 corregido — re-review (`59e3c31`, lineage `review-01bc21e657476a13`)

R3-001 (CRITICAL, escalado) **corregido**: `HomeRecapContent` recibe `onOpenLibrary` y el estado vacío vuelve a mostrar el botón "Abrir biblioteca" (`home_open_library`); `HomeScreen` pasa el callback. Re-review con lentes legibilidad + confiabilidad: **aprobado**. Hallazgos informativos nuevos:

| ID | Lente | Ubicación | Severidad | Estado |
| --- | --- | --- | --- | --- |
| R2-001 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapContent.kt:224` | WARNING | Corregido en `ba77553` |
| R2-002 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeScreen.kt:43-46` | SUGGESTION | Cubierto en `ba77553` (BottomNavScrollGate con thresholdPx nombrado) |
| R3-001 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapContent.kt:157-159` | WARNING | Corregido en `ba77553` |
| R3-002 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/home/HomeRecapContent.kt:223-224` | WARNING | Corregido en `ba77553` |

- **R2-001** · *"The stats badge is rendered as an enabled clickable Surface with an empty onClick handler. It exposes a tappable control and a stats content description but performs no action, so its apparent behavior is dead and misleading."*
- **R2-002** · *"The nested-scroll callback hides and shows bottom navigation using unnamed -10f and 10f thresholds. The literals do not explain their units or scroll intent, making the threshold behavior opaque and fragile when scroll handling is adjusted."*
- **R3-001** · *"The Listen Again playback callback calls playSong directly without establishing the playback queue, and silently drops entries that recentSongItem cannot resolve. The baseline Home playback helper called setSongList before playSong, so this path can make next/previous or auto-advance use a stale queue, or make a tap do nothing for a track no longer present locally."*
- **R3-002** · *"The recap header exposes the stats icon as a clickable Surface, but its onClick is an empty lambda. Users and accessibility services see an actionable control whose activation has no observable effect."*

## Slice 8 — `feat(library): add the library catalogue logic`

Commit `7378026c` · lineage `review-6b0ef5295d092783` · 301 líneas · lentes: readability, reliability.

| ID | Lente | Ubicación | Severidad | Estado |
| --- | --- | --- | --- | --- |
| R2-001 | readability | `app/src/main/java/com/alexbyxd/sonicflow/viewmodel/LibraryCatalog.kt:67-79` | WARNING | Corregido en `c47bab0` |
| R2-002 | readability | `app/src/main/java/com/alexbyxd/sonicflow/viewmodel/LibraryCatalog.kt:121-123` | SUGGESTION | Corregido en `45a0ae4` |
| R2-003 | readability | `app/src/main/java/com/alexbyxd/sonicflow/viewmodel/LibraryCatalog.kt:10-17` | SUGGESTION | Documentado en `551436b` (el campo se usa para ordenar la búsqueda) |
| R3-001 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/viewmodel/LibraryCatalog.kt:74-75` | WARNING | Corregido en `c47bab0` |

- **R2-001** · *"The album-artist selection policy is hidden in a multi-stage comparator chain and lacks a deterministic final tie-break for case variants. When two trimmed names such as \"Zed\" and \"ZED\" have equal counts, their lowercase keys compare equal, so the selected spelling depends on the input song order. Document and extract the policy and add an explicit raw-name tie-breaker; the existing album test has only one artist per album and does not expose this behavior."*
- **R2-002** · *"Album-id validity is expressed only as the inline `albumId > 0L` filter in `groupAlbums`, while search resolves `albumNames[song.albumId]` for every id. Consequently an invalid id can still match and return an album name in search if the external map contains that key, making the catalog rules inconsistent and dependent on caller-provided map hygiene. Centralize or explicitly document the validity rule."*
- **R2-003** · *"`dateAdded` is carried by the public data class and participates in generated equality, hashing, and string output, but no catalog operation reads it and the tests only copy it through the helper. This dead state suggests date-added ordering or filtering is supported and can cause unrelated changes to affect song equality. Remove it until needed or document the intended contract."*
- **R3-001** · *"Dominant-album-artist selection is input-order dependent when two artist labels have equal counts and differ only by case, because the comparator falls through to the case-folded name without a raw-name tie-breaker. Stable sorting then selects whichever variant appeared first in albumSongs, so reordering the same valid songs can change CatalogAlbum.artist."*

## Slice 9 partido — C1 `refactor(library): extract shared library helpers`

Commit `0d233ba` · lineage `review-287d370337cb6fc8` · 286 líneas (2 paths) · lentes: readability, reliability. **Aprobado** (dos intentos cayeron por `ECONNRESET` del relay; el tercero pasó).

| ID | Lente | Ubicación | Severidad | Estado |
| --- | --- | --- | --- | --- |
| R2-001 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/library/LibraryCommon.kt:180-193` | WARNING | Corregido en `8da9581` |
| R2-002 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/library/LibraryCommon.kt:44` | WARNING | No reproduce en `07c1026` (todos los helpers tienen call site) |
| R3-001 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/library/LibraryCommon.kt:195` | WARNING | Corregido en `db337d1` |

- **R2-001** · *"The KDoc promises the artboard's `color-mix(accent 58%, dark)`, but `blendColors(accent, background, 0.38f)` yields 62% accent and 38% background; after failure, the code jumps to 0.55 toward a different `scrim` and never checks fractions 0.39-0.54. Neither the changed blend target nor the gap is documented, so the intended selected-tab color path is ambiguous and visual tuning can silently alter the contrast behavior."*
- **R2-002** · *"`toCatalogSong`, `LibraryBackgroundCover`, `accentForWhiteText`, and `formatArtistAlbum` are newly added but have no call site in either changed path; `blendColors` is only reached from the uncalled `accentForWhiteText`. This leaves a large unexercised helper surface whose expected caller or feature cannot be inferred."*
- **R3-001** · *"accentForWhiteText returns scrim unconditionally when no sampled candidate reaches 4.5:1. Because scrim is a parameter and neither its luminance nor alpha is verified, a lighter or translucent custom scrim can make the helper silently return a background that still fails its documented white-text contrast guarantee."*

## Slice 9 partido — C2 `feat(library): add the real-time library search field`

Commit `4a0c62f` · lineage `review-3dc03415d12ecf90` · 252 líneas (1 path) · lentes: readability, reliability. **Aprobado**.

| ID | Lente | Ubicación | Severidad | Estado |
| --- | --- | --- | --- | --- |
| R2-001 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/library/LibrarySearch.kt:108` | WARNING | Corregido en `f0d238f` |
| R3-001 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/library/LibrarySearch.kt:174` | WARNING | Corregido en `2d090fb` |
| R3-002 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/library/LibrarySearch.kt:108` | SUGGESTION | Corregido en `f0d238f` |
| R3-003 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/library/LibrarySearch.kt:143` | SUGGESTION | No se arregla (decisión de triage: sin infra androidTest/Compose) |

- **R2-001** · *"The search field uses inconsistent predicates for emptiness: the placeholder is shown only when `query.isEmpty()`, while the result hint and clear action are shown only when `query.isNotBlank()`. A whitespace-only query satisfies neither branch, leaving a visually blank field with no result count and no clear affordance, which obscures the active query state."*
- **R3-001** · *"The LazyColumn uses song.id as its sole stable key without enforcing or documenting uniqueness in hits. If a catalog search result list contains two hits for the same song id, Compose throws an IllegalArgumentException for duplicate keys before rendering any rows."*
- **R3-002** · *"Placeholder visibility uses query.isEmpty() while result-count and clear-control visibility uses query.isNotBlank(). With a whitespace-only query, the placeholder disappears but neither the result status nor the clear affordance is shown, leaving an inconsistent boundary state."*
- **R3-003** · *"The complete candidate adds no tests for the search field's clear/result-count branches or the results list's empty-state and row-click behavior. Externally observable Compose assertions are needed to prove those branches and the clear callback."*

## Slice 9 partido — C3 `feat(library): add the Albums and Artists tab`

Commit `c9dd8c7` · lineage `review-8f745718a3036ab4` · 472 líneas (1 path) · lentes: readability, reliability. **Aprobado**.

| ID | Lente | Ubicación | Severidad | Estado |
| --- | --- | --- | --- | --- |
| R2-001 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/library/LibraryAlbumsTab.kt:110-185` | SUGGESTION | Corregido en `551436b` |
| R2-002 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/library/LibraryAlbumsTab.kt:207-208` | SUGGESTION | Corregido en `551436b` |
| R2-003 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/library/LibraryAlbumsTab.kt:286-295` | SUGGESTION | Corregido en `551436b` |
| R3-001 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/library/LibraryAlbumsTab.kt:451` | WARNING | Corregido en `f0d238f` |
| R3-002 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/library/LibraryAlbumsTab.kt:442` | SUGGESTION | Corregido en `f0d238f` |

- **R2-001** · *"The album and artist branches duplicate the empty-state container and the entire LazyVerticalGrid configuration, including columns, padding, spacing, and bottom inset. Extracting shared empty/grid helpers would prevent these two rendering paths from silently drifting when layout constants change."*
- **R2-002** · *"The AlbumView-to-string-resource mapping is repeated in the header and inside AlbumViewSwitch. Centralizing the label alongside AlbumView would prevent a future enum value or copy change from being rendered inconsistently between the title and selector."*
- **R2-003** · *"Vinyl geometry and press animation are expressed through inline unnamed fractions and tuning values (for example 0.30f, 9.dp, 0.70f, and 1.03f), while related timing and rotation values appear earlier in AlbumTile. Naming these values by their visual role would make the intended layout and motion behavior easier to adjust and verify."*
- **R3-001** · *"ArtistTile renders artist.name verbatim, so a CatalogArtist with a blank name produces an unlabeled title and a blank artist value in the play content description, even though AlbumTile normalizes blank artist metadata to artist_unknown and the artwork placeholder falls back to \"?\""*
- **R3-002** · *"The fallback initial uses take(1), which counts UTF-16 code units rather than code points or grapheme clusters; artwork-less artist names beginning with a supplementary Unicode character can therefore produce an isolated surrogate and an incorrect replacement glyph."*

## Slice 9 partido — C4 `feat(library): add the redesigned device files tab`

Commit `bab1dc6` · lineage `review-eaa40473e83f1516` · 622 líneas (1 path) · lentes: readability, reliability. **Aprobado**.

| ID | Lente | Ubicación | Severidad | Estado |
| --- | --- | --- | --- | --- |
| R2-001 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/library/LibraryFilesTab.kt:90-94` | SUGGESTION | Corregido en `551436b` |
| R2-002 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/library/LibraryFilesTab.kt:141-154` | WARNING | Corregido en `45a0ae4` |
| R2-003 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/library/LibraryFilesTab.kt:365-373` | SUGGESTION | Corregido en `551436b` |
| R3-001 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/library/LibraryFilesTab.kt:236-247` | WARNING | Corregido en `45a0ae4` |
| R3-002 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/library/LibraryFilesTab.kt:141-154` | WARNING | Corregido en `45a0ae4` |
| R3-003 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/library/LibraryFilesTab.kt:278-280` | WARNING | Corregido en `45a0ae4` |
| R3-004 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/library/LibraryFilesTab.kt:366-374` | WARNING | Corregido en `f0d238f` |

- **R2-001** · *"LibraryFileListRow.Song declares and populates localCount, but no consumer reads it; only localIndex is used. This dead row payload falsely suggests count-dependent row behavior and should be removed or actually used."*
- **R2-002** · *"The DATE_ADDED grouping hides a clock-dependent rolling-day policy behind inline epoch arithmetic and hard-coded thresholds for resources named today, yesterday, this week, this month, and this year. Because the clock is read inside remember keyed only by the song list, sort order, and context, the group boundaries are neither named nor recomputed as time passes, so headers can remain stale and calendar-named buckets can be misleading. Extract or document the grouping policy and compute it from an explicit clock/calendar with an appropriate key."*
- **R2-003** · *"The row-click and play-button callbacks duplicate the same setSongList and playSong sequence. Keeping two separate lambdas allows the two playback entry points to diverge during later changes; define one action and reuse it or have the play control delegate to the row action."*
- **R3-001** · *"When the library is empty, the only content below the header is a non-scrollable Box. PullToRefreshBox depends on nested-scroll events from a scrollable child, so pulling over this empty state cannot trigger onRefresh; the empty library therefore lacks the visible pull-to-refresh recovery path."*
- **R3-002** · *"DATE_ADDED buckets are calculated from System.currentTimeMillis() inside remember(localSongs, sortOrder, context), whose keys do not change as time passes. If the screen remains composed across midnight or day boundaries, the Today/Yesterday/This Week labels remain stale until the songs, sort order, context, or composition changes."*
- **R3-003** · *"isPlaying is derived solely from currentSong identity, with no playback-state input. A current song that is paused or buffering is consequently presented and animated as playing, including the indefinitely running equalizer/halo when reducedMotion is false."*
- **R3-004** · *"Both row selection and the play button send the unsorted localSongs list to setSongList even though the displayed rows are built from the sortOrder-dependent sorted list. After selecting A-Z, date, artist, or duration sorting, the playback queue order can therefore disagree with the order shown to the user."*

## Slice 9 partido — C5 `feat(library): add the playlist cards tab`

Commit `cfae1cc` · lineage `review-16300cf5ac3727c5` · 607 líneas (1 path) · lentes: readability, reliability. **Aprobado**.

| ID | Lente | Ubicación | Severidad | Estado |
| --- | --- | --- | --- | --- |
| R2-001 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/library/LibraryPlaylistsTab.kt:217-222` | WARNING | Corregido en `f0d238f` |
| R2-002 | readability | `app/src/main/java/com/alexbyxd/sonicflow/ui/library/LibraryPlaylistsTab.kt:212` | SUGGESTION | Corregido en `551436b` |
| R3-001 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/library/LibraryPlaylistsTab.kt:83-87` | WARNING | Corregido en `2d090fb` |
| R3-002 | reliability | `app/src/main/java/com/alexbyxd/sonicflow/ui/library/LibraryPlaylistsTab.kt:81` | SUGGESTION | Corregido en `45a0ae4` |

- **R2-001** · *"The playlist card derives its duration from the raw songEntities collection but derives its count and collage from the filtered songs collection produced by mapNotNull { it.toSongItem() }. Any entity rejected by conversion can therefore contribute to the duration while being omitted from the count and artwork, splitting one card's displayed state across two populations and obscuring its intended composition."*
- **R2-002** · *"reducedMotion is threaded from LibraryPlaylistsTab through the PlaylistCard call into this parameter, but PlaylistCard never reads it and the entry composable has no other use for it. The dead plumbing falsely advertises reduced-motion support and should either control the card's motion behavior or be removed."*
- **R3-001** · *"Create-dialog visibility, the in-progress playlist name, and the selected playlist are held only in `remember`. A configuration change or process recreation therefore closes the dialog or detail sheet and discards any partially entered playlist name; restore these through saveable flags and a playlist identifier rather than a live entity."*
- **R3-002** · *"The playlist flow is collected with `emptyList()` as both the initial and genuine-empty value. Before the asynchronous database emission arrives, the tab displays the true-empty prompt and zero-playlist state even when persisted playlists exist. A distinct loading state would prevent this transient false-empty presentation."*
