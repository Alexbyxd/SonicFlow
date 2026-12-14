# SonicFlow local-only — reproductor 100% local

Rama: `feature/local-only` (desde `feature/sonicflow-rebrand`) · Base: `26c1790`
Objetivo: convertir SonicFlow en un reproductor de música local. Sin streaming, sin cuenta, sin descargas.

## Specs

S1 — Objetivo (pedido verbatim): «yo quiero convertirlo en un reproductor que sea en local, ese seria el primer paso luego a partir de eso implementaremos mas funcioanalidades».

S2 — Se elimina todo el streaming: InnerTube/YouTube Music (`data/innertube`, 3.662 líneas), pestaña Explore (`ui/explore`, 4.644 líneas), cuenta de Google (`AccountManager`, `GoogleSignInScreen`), telemetría (`YouTubeTelemetryManager`) y los ajustes de calidad de streaming.

S3 — Se eliminan también las descargas: `util/SongDownloader.kt`, la dependencia `newpipeextractor` y la UI del gestor de descargas (respuesta: «Borrar descargas también»).

S4 — Lo que puede seguir viniendo de internet: letras y portadas («Letras y portadas por internet»). De los proveedores de letras sólo se cae `YouTubeMusicLyricsProvider` porque depende de InnerTube; LRCLIB, SyncLRC y Paxsenix se conservan. Las portadas necesitan una fuente nueva, porque hoy son thumbnails de YouTube.

S5 — Biblioteca por MediaStore: se escanea todo el audio del dispositivo («MediaStore: escanear todo el teléfono»).

S6 — Navegación: tres pestañas, «Inicio + Biblioteca + Ajustes», con Inicio mostrando recientes y favoritos.

S7 — Se conservan: widgets de pantalla de inicio (2x2, 4x2, 4x4), ecualizador y efectos, normalización de volumen, historial, playlists, favoritos, backup/restore y sleep timer.

S8 — Onboarding: se reemplaza el login de Google por una pantalla corta que explica el permiso de lectura de audio («Onboarding corto de permisos»).

## Tasks

| ID | Specs | Ruta | Commit |
| --- | --- | --- | --- |
| T1 | S2 | Borrar `data/innertube`, `ui/explore`, cuenta y telemetría; limpiar `AndroidManifest.xml` y ajustes | |
| T2 | S3 | Borrar descargas: `SongDownloader`, UI de descargas, dependencia `newpipeextractor` | |
| T3 | S4 | Recablear el motor de letras sin el proveedor de YouTube | |
| T4 | S4 | Nueva fuente de portadas online (Deezer / iTunes Search API) para archivos locales | |
| T5 | S6 | Navegación Inicio + Biblioteca + Ajustes; pantalla Inicio (recientes/favoritos) | |
| T6 | S8 | Onboarding corto de permisos | |
| T7 | S2,S3 | Limpiar ajustes y strings huérfanos (calidad de streaming, cuenta, descargas) | |
| T8 | S1..S8 | Verificación: `assembleDebug` + instalar en Waydroid y recorrer biblioteca, playlists, letras, widgets | |

## Log

L1 (verbatim): «vale haber te comento actualmente spatial es un reproductor pero que conecta youtube, spotify y demas. pero yo quiero convertirlo en un reproductor que sea en local, ese seria el primer paso luego a partir de eso implementaremos mas funcioanalidades.»

L2 (verbatim): «ahora hazme preguntas para que sea tal cual como pienso.»

L3 — Decisiones del humano: borrar streaming y descargas; letras y portadas por internet sí; biblioteca por MediaStore; tabs Inicio + Biblioteca + Ajustes; conservar widgets, EQ/efectos, normalización e historial/playlists/backup; onboarding corto de permisos; emulador = Waydroid.

L4 — Hechos técnicos que acotan el alcance: FFmpeg lo usan `AudioPlaybackService`, `CacheManager` y `AudioFileManager`, así que **no** se borra con las descargas. Sólo `YouTubeMusicLyricsProvider`, `LyricsFetchManager` y `TrackMetadata` dependen de InnerTube dentro de `data/lyrics`.

L5 — Entorno de pruebas: Waydroid. El kernel `7.3.6-300.fc45` no tiene el módulo `binder` cargado y `dnf install` requiere sudo con clave, así que la instalación la corre el humano.

L6 — Waydroid instalado y verificado. Corrección importante sobre L5: el kernel **sí** soporta binder. Busqué el
módulo viejo `binder_linux` (binder en C) y no existe, pero Fedora 45 trae el binder en Rust **compilado dentro
del kernel**: `modules.builtin` lista `kernel/drivers/android/binder/rust_binder.ko`, `/proc/filesystems` expone
`nodev binder`, existe `/sys/module/rust_binder` y la config dice `CONFIG_ANDROID_BINDER_IPC_RUST=y` con
`CONFIG_ANDROID_BINDER_DEVICES="binder,hwbinder,vndbinder"`. Por estar builtin, `modprobe` no lo encuentra y
eso no significa "no soportado".

L7 — Receta que funcionó: `sudo waydroid init -c https://ota.waydro.id/system -v https://ota.waydro.id/vendor`
(esta build marca `-c`/`-v` como obligatorios y el paquete de Fedora no trae `waydroid.cfg`), luego
`systemctl enable --now waydroid-container` y `waydroid session start`. El contenedor queda en `FROZEN`
mientras no haya UI: `waydroid show-full-ui` lo descongela. adb aparecía `unauthorized`; se resolvió sembrando
la clave en el contenedor, sin diálogo. Android 13 (API 33), ABI x86_64.

L8 — T1/T2/T3 ejecutados por un writer con la spec de este documento: 47 archivos, **13.193 líneas
borradas**, 19 archivos eliminados (`data/innertube` 8, `ui/explore` 5, `HistoryScreen.kt`, `SongDownloader.kt`,
`AccountViewModel`, `ExploreViewModel`, `YouTubeMusicLyricsProvider.kt`, `InnerTubeSearchTest.kt`), más
`newpipeextractor` fuera del build. Recableos relevantes: el playback carga la URI local directa
(`AudioPlaybackService:936`), los playlists filtran ids no-media (`SongItem:157`), y "Pause Listening History"
se mudó de la pantalla de cuenta a Music Management. `AndroidManifest.xml` no necesitó cambios: ningún
componente era exclusivo de streaming.

L9 — Hallazgos de la prueba en Waydroid (Android 13, x86_64) con 4 pistas locales en /sdcard/Music:
la biblioteca las lista con sus tags, al tocar una arranca la reproducción (`PlaybackState state=3`,
posición avanzando), la MediaSession publica título/artista/álbum, el siguiente tema queda hot-queado y no
hay crashes. Dos defectos encontrados que no estaban en el plan y que T6/T7 deben resolver:
(a) el onboarding tiene 7 pasos y la tarjeta "Audio Engine" pide **RECORD_AUDIO** (micrófono) y bloquea el
paso 3 hasta concederlo — inaceptable en un reproductor local, hay que sacarlo del manifest y del flujo;
(b) copy heredado con error: "Lets setup the everything for you".

L10 — T5/T6/T7 (commit 5edb820): `RECORD_AUDIO` fuera del manifest y de la UI (los haptics nunca usaron
`AudioRecord`), onboarding de 7 a 2 pasos, barra Home / Library / Settings con pantalla Inicio nueva
(recientes + favoritos + estado vacío), Effects accesible desde Settings y 21 drawables huérfanos borrados con
prueba de cero referencias. Verificado por taps reales en Waydroid, sin `pm grant`.

L11 — T4 (commits 8ad8710 y 673af50): capa `data/artwork` con Deezer primario e iTunes de fallback, cache de
sesión que registra también los fallos, binding Hilt, `SongItem.artworkUrl`, y 28 tests JUnit4 con RED
(fallo de compilación por API inexistente) → GREEN (29/29). El enganche vive en `ui/artwork/SongArtwork.kt`
como única cadena de fallback (embebido → MediaStore validado → online → ícono), y llega a now-playing,
biblioteca, Home, colas, actions sheet, tag editor, notificación, lock screen y widgets. Los tres tracks sin
match en catálogo degradan al ícono sin spinner ni reintento (evidencia: `curl` a Deezer/iTunes devuelve 0
resultados para "Test Tone A/B" y "Flac Track").

L12 — Bug encontrado por el writer de UI y arreglado en 673af50: `toggleFavorite(songId)` descartaba su
argumento y toggleaba la pista en reproducción, y nunca refrescaba `favoriteSongIds` (el set por fila que
consulta la UI), así que el corazón de la fila tocada no podía cambiar. Ahora togglea por id y re-deriva
ambos estados. Verificado: marcar "Test Tone A" deja "Another Track" (en reproducción) sin marcar.

L13 — Cierre del primer paso. `assess` sobre `8dd9f4e..HEAD` (53 archivos, 3.528 líneas): riesgo medium,
`reviewDue: false` (`under_budget`), sin verificador independiente requerido. El commit de borrado masivo
(8dd9f4e, 13.193 líneas) queda fuera de ese candidato; su verificación es la prueba funcional en Waydroid
documentada en L9.

L14 — Review nativa del candidato `5edb820..HEAD` (riesgo high por escalación item 6). Encontró cinco
hallazgos CRITICAL, todos introducidos por este trabajo y todos corregidos: (R1-001) el prefetch mandaba
60 pares título/artista a Deezer/iTunes sin opt-in; (R1-001 2º pase) el opt-out no se revalidaba dentro del
loop y una URL resuelta se seguía sirviendo tras apagarlo; (R3-001) el composable descartaba la URL resuelta
y las copias mapeadas de la DB perdían la portada; (R3-003) `resolveBitmap` había perdido el `.override(256)`;
(R4-1) el servicio decodificaba arte embebido a resolución nativa sin bounds ni try/catch en cada cambio de
tema. Correcciones en `64cf7e7` y `e53eae1`; el verificador independiente cerró S1-S8 en pass.

L15 — DEFECTO ABIERTO (provider/facade, no del código): la autoridad `review-54c6a849b151c0a2` quedó en
`correction_required` y la ranura `correction-plan` rechaza su propio binding. Dos envíos del binding exacto
emitido por STATUS (uno como objeto, otro como string serializado) devuelven el mismo
`binding_mismatch`: `received_sha256=sha256:bf2b0bc5329402f689880fe38a4166042fd273963c1887adfa45d7e3f4c9cebc`
contra `current_sha256=sha256:1dca5a3c2fd4f41dba22b5381cb7c906531f4a3e0e8db737a25589dbfd7a8ac5`.
El `correction_request.request_hash` era `sha256:67c3e5b4…` y su `expected_revision` `sha256:17ca6151…`,
mientras la `authority.revision` del mismo STATUS era `sha256:d5d05b2c…`. Decisión del humano: dejar la
autoridad trabada y documentar el defecto. El código corregido no depende de eso: está commiteado y pusheado.

L16 — Advisories pendientes del verificador independiente, fuera del candidato revisado: (a) el recap lee
`thumbnailUrl` como ruta de imagen y renderiza cajas vacías porque Coil no resuelve rutas sin esquema;
(b) la barra inferior se muestra en la ruta `effects` sin tab seleccionado; (c) `docs/DOWNLOAD_SYSTEM.md`
sigue documentando el sistema de descargas eliminado.
