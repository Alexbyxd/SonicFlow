# Player con letras karaoke — dirección A

Rama: `feature/player-lyrics` (desde `feature/artwork-theme` `e51b91e`)
Objetivo: letras dentro del reproductor, sincronizadas tipo karaoke y estáticas si no hay tiempos, con toggle a modo portada, colores del tema de la carátula, app en español latinoamericano y traducción de letras bajo demanda.

## Specs

S1 — Letras dentro del reproductor y **visibles por defecto** al abrirlo; un control las oculta y deja portada + controles («Letras visibles por defecto»).

S2 — Karaoke real con letras sincronizadas (resaltado por línea y relleno palabra por palabra). Las que no tienen tiempos se muestran **estáticas con scroll manual**, avisando explícitamente que no están sincronizadas («Estática, scroll manual»).

S3 — Animaciones fluidas y coherentes con la marca, incluida la transición entre líneas activas; con movimiento reducido del sistema no se anima ni se auto-avanza.

S4 — Los colores de la UI de letras salen del tema derivado de la portada (reusar `ui/color`), con contraste AA en todo texto.

S5 — Dirección visual elegida por el humano: **A · Karaoke a pantalla completa** (`design/player-lyrics/01-karaoke-pantalla-completa.html`): portada desenfocada de fondo, línea activa grande con relleno del acento, metadatos y progreso compactos, chips `Letras` y `Traducir`, controles en una fila.

S6 — La app queda **por defecto en español latinoamericano** en todos sus textos, con inglés disponible y selector de idioma en Ajustes («español completo + ingles»).

S7 — Traducción de letras bajo demanda desde el reproductor, con **servicio público sin clave** y endpoint configurable, cacheada por canción. Si la letra ya está en el idioma del usuario, la opción no hace nada.

S8 — El reproductor debe ser **adaptativo**: hoy, con una ventana de 528×571 dp, la portada se come la altura y los controles quedan fuera de pantalla.

## Tasks

| ID | Specs | Ruta | Commit |
| --- | --- | --- | --- |
| T1 | S2,S3 | Modelo y parser de letras: LRC con tiempos por línea y por palabra, letra plana, y detección de "sin sincronizar" | |
| T2 | S8 | Reproductor adaptativo: deja de cortarse con pantallas cortas o casi cuadradas | |
| T3 | S1,S3,S4,S5 | UI karaoke dirección A en el reproductor, con toggle a modo portada y colores del tema | |
| T4 | S6 | i18n: textos a recursos, `values-es` (es-419) por defecto, selector de idioma | |
| T5 | S7 | Traducción de letras bajo demanda con caché y endpoint configurable | |
| T6 | S1..S8 | Verificación: tests del parser, build y recorrido visual en el emulador | |

## Log

L1 (verbatim): «Mi idea es integrar las letras directamente en el reproductor (puede haber la opcion de que lo oculte y solo vea la portada con los controles), pero las letras quiero que se muestren para karaoke tengo algunas canciones que descargue las letras con letras sincronizadas osea la app tiene que soportar letras sincronizadas y las que no, todo con animaciones fluidas y que vayan con la marca esto tambien debe ir con los colores generados por la app, ademas un cambio grande es que la app por defecto estara en español - latinoamerica [...] si yo tengo español por defecto como en spotify te debe apareer la opcion de traducir [...] pero si la cacnion ya esta en el idioma no hace nada»

L2 (verbatim): «antes de implementar el diseño nuevo tienes que mostrarme en mockups con animaciones y demas»

L3 — Decisiones del humano (cuestionario): letras visibles por defecto; sin sincronía «Estática, scroll manual»; traducción con «Servicio público sin clave»; español «completo + ingles» con selector; dirección de diseño **A**.

L4 — Mockups: `design/player-lyrics/` con tres direcciones (A karaoke a pantalla completa, B panel de letras, C editoriales) y `design.json`. A quedó elegida y marcada como `Chosen` en el canvas.

L5 — Contexto técnico heredado: `data/lyrics` ya tiene proveedores (LRCLIB, SyncLRC, Paxsenix, embebidas) y `LrcParser`; el reproductor es `ui/player/FullPlayer.kt`, con `Spacer`s de altura fija y sin scroll (causa del S8). El tema de portada vive en `ui/color` (`ArtworkPaletteStore`, `AlbumColorMapper`).
