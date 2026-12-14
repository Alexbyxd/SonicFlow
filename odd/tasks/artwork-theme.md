# Artwork theme — la interfaz sigue los colores de la portada

Rama: `feature/artwork-theme` (desde `feature/sonicflow-rebrand` `90b5b99`)
Objetivo: que la paleta de la carátula del tema en reproducción pinte **toda** la app, la notificación y los widgets, con transición suave.

## Specs

S1 — Alcance: la paleta de la portada pinta toda la interfaz — Home, Biblioteca, Ajustes, reproductor, colas, hojas de acciones y editor de tags — siempre, no sólo mientras una pantalla está abierta o hay reproducción.

S2 — Reemplazo: cuando hay portada, su paleta reemplaza al color dinámico del wallpaper (`dynamicLightColorScheme`/`dynamicDarkColorScheme`) y al tema fijo de la app. Sin portada disponible se cae al tema base de la app, nunca a una pantalla sin colores.

S3 — Transición: el cambio de paleta entre canciones es animado y suave (~400 ms), sin parpadeos ni recrear la actividad.

S4 — Fuera de la app: la notificación de medios y los tres widgets (2x2, 4x2, 4x4) usan el color de la portada como acento.

S5 — Legibilidad: el texto sobre cualquier superficie derivada de la portada mantiene contraste; una portada casi blanca o casi negra no puede producir texto ilegible.

S6 — Preferencia: el comportamiento es el de fábrica. Se elimina el gate `dynamic_album_theme` (hoy apagado por defecto), que impedía que esto aplicara.

## Tasks

| ID | Specs | Ruta | Commit |
| --- | --- | --- | --- |
| T1 | S2,S5 | Mapeador puro portada→esquema M3 con contraste garantizado, con tests unitarios | |
| T2 | S1,S2 | Controlador global de paleta (extracción desde el arte del tema actual) y consumo en `SonicFlowTheme` | |
| T3 | S3 | Animación de roles de color al cambiar de tema | |
| T4 | S4 | Notificación y widgets con el acento de la portada | |
| T5 | S6 | Limpieza del gate `dynamic_album_theme` y de las ramas de wallpaper | |
| T6 | S1..S6 | Verificación: build, tests y recorrido visual en el emulador | |

## Log

L1 (verbatim): «lo primero es que debemos cambiar toda la interfaz de acuerdo a los colores de la portada. se entiende? o pregunta»

L2 — Decisiones del humano: alcance «Toda la app, siempre»; «La portada reemplaza al wallpaper»; transición «Animada, suave»; «Sí, widgets y notificación también».

L3 — Estado del código al arrancar: `Theme.kt` ya acepta `dynamicAlbumColor: Int?` y lee el pref `dynamic_album_theme` (default `false`); `LibraryScreen` ya extrae una `Palette` de la portada del hero del recap. No existe un controlador global: el color se pasa pantalla por pantalla, así que hoy no pinta "toda la app".

L4 — Restricción de máquina: 8 GB de RAM. Todo build corre con `--max-workers=2` y `./gradlew --stop` al terminar. La sesión de Waydroid que estaba levantada fue detenida por el humano, así que la verificación visual necesita que la arranque él (`waydroid session start` + `waydroid show-full-ui`).

L5 — Implementación (commit `bfcb44f`, 30 archivos, +1882/-507): `ui/color/` con mapper puro, `ColorMath` (WCAG),
`AlbumColorMapper` (25 roles, contraste 4.5:1 por construcción), `ArtworkPaletteStore` y
`CoverPaletteExtractor` (una sola decodificación, reusa el arte que el player ya resolvía). `Theme.kt` anima
los seeds con `tween(400)` y re-deriva roles cada frame; AMOLED sigue aplicándose encima. Fuera de la app:
`AccentColors` alimenta `setColor` de la notificación y el tinte de los 3 widgets. Se eliminó el camino del
wallpaper (`DynamicColors` en Application y Activity, parents `Theme.Material3.DynamicColors.*`, colores
`system_neutral1_*` de widgets y splash) y el switch inerte. 50 tests unitarios en verde.

L6 — Verificación en Waydroid (Android 13, x86_64): se generó un mp3 con arte embebido rojo (para no depender
del switch de portadas online). Al reproducirlo, **toda la interfaz tomó el rojo**: chips, botones de orden,
fila seleccionada, mini-player y el indicador de la barra inferior; la portada se ve en fila y mini-player.
La notificación reporta `color=0xffe03828` (el rojo exacto de la portada) y `android.largeIcon=Icon(typ=BITMAP)`,
y en la cortina se renderiza la portada como fondo con controles y progreso en ese acento. Al pasar a un tema
sin arte, la interfaz vuelve a la paleta base. Sin crashes en logcat.

L7 — Pendiente de verificación en dispositivo real: los widgets. Waydroid no ofrece un host de widgets donde
colgarlos, así que quedan sin probar visualmente; el punto frágil es `RemoteViews.setInt(id, "setImageLevel", n)`
para el progreso (si el launcher lo rechaza se ve "Problem loading widget"; el fallback documentado es
renderizar la barra a un bitmap y usar `setImageViewBitmap`). También sin probar a ojo: glow del play (alpha
0x38) y los colores de widget en API 27/28/31+.
