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
