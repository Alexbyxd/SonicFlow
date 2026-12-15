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

L6 — T1 (commit `9f0ad24`): `ParsedLyrics` con `isSynced`, `isWordByWord`, `isUntimed` e `isEmpty`; `LyricLine`
gana `endTimeMs` (con default, compatible) y `LyricWord` expone su fin. LRC y texto plano pasan a un camino
Kotlin puro testeable en JVM; TTML/SRT siguen por `LrcUtils` para Paxsenix. 7 tests.

L7 — T2/T3 (commit `f977671`): reproductor con columna ponderada; la letra (o la portada en modo portada) toma
el alto restante y metadatos, progreso, controles y chips quedan fijos. Bajo 640dp compacta más, así que la
ventana de 528x571dp que se cortaba ahora entra sin scroll. Letras visibles por defecto con chip "Letras" que
alterna a modo portada; portada atenuada de fondo reusando `ArtworkPager`; línea activa grande, relleno por
palabra cuando hay tiempos por palabra, auto-scroll suave; sin sincronizar: lista estática con el aviso
"Sin sincronizar · scroll manual"; `endTimeMs == Long.MAX_VALUE` se trata como abierto; con escala de
animación 0 no hay relleno ni auto-scroll. El run en el emulador encontró un crash por overshoot de un spring
en la esquina redondeada: arreglado clampeando el radio.

L8 — T4 (commit `aa1afcc`): 336 entradas nuevas (327 strings + 9 plurales), 356 por idioma. `values/` inglés,
`values-b+es+419/` español latinoamericano. Instalación nueva fija `es-419` una vez y lo persiste; Ajustes
tiene Idioma con sistema / Español (Latinoamérica) / English. En API 33+ se llama
`LocaleManager.setApplicationLocales` con `android:localeConfig` (probado: `cmd locale get-app-locales` da
`[es-419]`); abajo de 33, `AppCompatDelegate` con `autoStoreLocales`. `minSdk 25` intacto.

L9 — T5 (commit `5e6774c`): cliente LibreTranslate tras un seam HTTP, gate `/detect` para no gastar un request
traduciendo al mismo idioma, caché acotada con hits y "ya está en tu idioma", mapper que conserva tiempos de
línea e interludios y descarta tiempos por palabra (la UI avisa "solo por línea"), chip con estados de
traduciendo/éxito/volver al original/fallo, endpoint y borrado de caché en Ajustes, y las tres cadenas que
quedaban en inglés. 21 tests.

L10 — T5b (commit `57d12fd`): los hosts públicos de LibreTranslate no sirven (`argosopentech` no resuelve,
`libretranslate.com` 400, `.de` 405). Se agrega `LyricsTranslationSource` y una fuente MyMemory sin clave:
chunks de ≤480 caracteres (la API rechaza >500), ≤8 requests por canción, autodetect en el primer chunk y
reuso del idioma detectado, fallos tipados, y el rechazo "two distinct languages" de la API mapeado a
"ya está en tu idioma". El provider prueba fuentes en orden como el de portadas; LibreTranslate queda como
fallback configurable. Verificado en Waydroid: una letra en alemán pasó a español real ("Los pájaros cantan
por todas partes") con el aviso "Traducida · solo por línea".

L11 — Suite final: **96 tests, 0 fallos**. `assess` sobre `273b69c..HEAD` (58 archivos, 7.242 líneas): riesgo
medium, `reviewDue: false` (`under_budget`), sin verificador independiente.

L12 — Mejora del flujo de letras pedida por el humano, con captura de referencia del modo bilingüe de Spotify.
Specs nuevas:

S9 — Letras bilingües en el reproductor: la línea original grande y en negrita con su traducción justo debajo, más
chica, en pares que scrollean juntos. Header con portada chica, título, artista y cerrar. Barra inferior con
progreso y tiempos, play/pausa grande, botón circular de traducir a la izquierda y compartir a la derecha. Tocar
traducir muestra los pares; tocarlo de nuevo vuelve a la letra sola.

S10 — Motor de traducción **híbrido**: ML Kit on-device primero (offline una vez bajado el modelo, sin cupo y sin
que la letra salga del dispositivo) y MyMemory como respaldo cuando ML Kit no está disponible o no pudo bajar el
modelo. La detección de idioma usa la identificación de ML Kit para no gastar una llamada traduciendo al mismo
idioma.

Restricción conocida: los modelos de ML Kit se descargan vía Google Play Services, que Waydroid vanilla no tiene.
En el emulador sólo se va a poder verificar el camino de respaldo; el camino offline se prueba en un teléfono real.

Rama nueva: `feature/bilingual-lyrics` desde `feature/player-lyrics` `ff2a74d`.

L13 — S10 (commit `cfb8bec`): `com.google.mlkit:translate 17.0.3` + `language-id 17.0.6` (la identificación de idioma no
viene dentro del artefacto de translate). `MlKitTranslationSource` implementa el contrato: mapea `es-419` a `es`,
identifica el idioma antes de traducir, verifica si los modelos están bajados y los pide con condición de Wi-Fi, y
devuelve fallo tipado cuando no puede, para que el provider caiga a MyMemory. Los detalles de ML Kit viven detrás de
un seam para testear en JVM con un motor falso: 9 tests de fuente + 2 de provider. **Costo**: el APK de debug pasa de
131 a 189 MB porque el artefacto trae `libtranslate_jni.so` para 4 ABIs (sin modelos adentro; se bajan en runtime).
El humano decidió probar ML Kit en su teléfono y no tocar el empaquetado por ahora.

L14 — S9 (commit `cfcdb50`): letras bilingües interlineales. Cuando hay traducción, cada línea es un ítem con la
original grande y en negrita y su traducción debajo, más chica, scrolleando juntas. Sin traducción, la lista queda
igual. Se mantiene el karaoke: par activo destacado, resto atenuado, auto-scroll, y relleno por palabra sólo si el
original trae tiempos. Header con portada chica, título, artista y cerrar; barra inferior con progreso y tiempos,
play/pausa grande, botón circular de traducir a la izquierda y compartir a la derecha. El toggle "Letras" a modo
portada sigue accesible. Copy de Ajustes corregido: ML Kit primario, MyMemory respaldo, endpoint último recurso.
Verificado en Waydroid por el camino MyMemory (la imagen no tiene Play Services): alemán → español en pares reales,
segundo tap vuelve al original.

L15 — `assess` sobre `df8ebfd..HEAD` (15 archivos, 1.339 líneas): riesgo medium, `reviewDue: false` (`under_budget`).
Suite: 107 tests, 0 fallos.

L16 — Feedback del humano probando en un Redmi con Android 17. Specs nuevas:

S11 — Las letras se leen **primero de los metadatos del archivo** (letras embebidas, sincronizadas incluidas) y sólo
si no hay, de los proveedores online. Debe funcionar sin internet cuando el archivo trae la letra.

S12 — Animación fluida en las letras: sin jank, sin que la lista se reajuste al cambiar de línea activa, y
**alineadas a la izquierda** (no centradas).

S13 — Jerarquía visual clara en el modo bilingüe: original en **negrita** y la traducción debajo **más chica** y
regular, como en la referencia de Spotify.

S14 — Estado "traduciendo…" con un tratamiento premium (no texto plano), coherente con la marca y con movimiento reducido.

S15 — La portada se ve **desenfocada detrás de la letra**; hoy no se ve.

S16 — Rendimiento del catálogo: la lista de canciones no puede laguear con muchas canciones con portada.

S17 — El cambio de paleta por portada se aplica de forma fluida en toda la app sin requerir un toque para refrescar.

L17 — Dos puntos nuevos del humano, con capturas de Spotify como referencia:

S18 — Las letras distinguen tres estados: **ya cantada** (más apagada), **activa** (blanco brillante, la más fuerte), y
**próxima** (intermedia). Debe verse de un vistazo qué pasó y qué viene, como en la referencia.

S19 — El catálogo (lista de todas las canciones) debe scrollear fluido: hoy el scroll rápido se traba y las portadas
tardan. Causa identificada: cada fila resuelve su arte con `SongArtwork.resolve`, que hace `MediaMetadataRetriever` +
`openAssetFileDescriptor` de MediaStore por ítem en cada recomposición, o sea I/O de disco dentro del scroll.

L18 — Medición de rendimiento del catálogo con atrace + dumpsys gfxinfo sobre el teléfono real (Redmi, Android 17),
ventanas de 20-30 s de scroll continuo:

| build | janky | p50 | p90 | p99 | Compose:recompose | rememberAsyncImagePainter |
| --- | --- | --- | --- | --- | --- | --- |
| debug, antes del arreglo | 4,05 % | 14 ms | 97 ms | 800 ms | 109,6/s, 10,5 s | 36,1/s |
| debug, después del arreglo | 2,92 % | 17 ms | 69 ms | 450 ms | 53,8/s, 2,6 s | 0/s (1 vez) |
| **release (R8), después** | **0,17 %** | **9 ms** | **18 ms** | **53 ms** | 84,3/s pero 0,46 ms por llamada | 0 |

El costo dominante que se percibía como "se traba muchísimo" era el **build debug** de Compose, no el código: las
mismas mejoras que ya estaban en el árbol dan 0,17 % de janky en release contra 2,92 % en debug. La medición real
de rendimiento debe hacerse siempre sobre release. El release de prueba se firmó con un keystore temporal
(`sonicflow-test.jks`, gitignoreado, en `local.properties`) y por eso hubo que desinstalar el debug: se perdió el
historial/playlists de la app, la biblioteca de música no se toca.

L19 — Mejoras de interfaz del reproductor pedidas por el humano (el teléfono queda desconectado, se trabaja en local):

S20 — El estado de traducción dice "Traduciendo…" con mayúscula y el ícono de traducir animado (pulso/rotación suave),
estático con movimiento reducido — igual con "Traduciendo…" en inglés.

S21 — La fila de chips se unifica: todos de una línea, mismo alto y mismo contenedor; el chip seleccionado se distingue
sin cambiar todo el fondo. El estado de la letra (sincronizada / sin sincronizar / cargando) sale del chip y pasa a un
subtítulo chico arriba del bloque de la letra.

S22 — "Vibración musical" (haptics) sale de la fila de chips y queda sólo como opción en Ajustes, apagada por defecto.

S23 — La fila de chips queda: Letras · Me gusta · Cola · Ecualizador · Editar etiquetas. Ecualizador abre efectos,
Editar etiquetas abre el editor de tags de la canción actual.

S24 — El botón de tres puntos del header pasa a ser un menú general: Fuentes de letras, Ecualizador, Temporizador,
Editar etiquetas, Compartir y Detalles de la app.

L20 — S25 (commit `67c63ce`): pedido del humano de que las píldoras tengan el fondo del color que sale de la
portada con texto contrastado. `PlayerChipPalette.container` devuelve `primaryContainer` (normal) o `primary`
(seleccionada); `content` devuelve `onPrimaryContainer`/`onPrimary` pasado por `ensureContrast` (4.5:1), y el
contorno del seleccionado mantiene 3:1. Verificado en Waydroid con "Yellow" (píldoras rojas, Letras en el acento
fuerte).

L21 — Estado al cerrar la sesión (2026-12-14): rama `feature/bilingual-lyrics` al día en remoto, 38 commits sobre
master, **168 tests verdes**, `assess` con `reviewDue: false` (medio, under_budget). Builds: debug y release (R8)
compilan; el release de prueba se firma con `sonicflow-test.jks` (gitignoreado, apuntado en `local.properties`) y
por eso hay que desinstalar el debug antes de instalarlo. Teléfono desconectado por el humano; Waydroid sigue vivo
en 192.168.240.112:5555.
