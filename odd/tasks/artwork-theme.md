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
