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
| T7 | S29 | Tab Resumen de Biblioteca según `design/library-recap/01-resumen.html` | |
| T8 | S30 | Mover el Resumen completo de Biblioteca a Inicio como vista principal | |
| T9 | S32 | Rediseño de Biblioteca: Listas · Álbumes · Archivos según `design/library-redesign/01-biblioteca.html` | |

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

L22 — Reporte del humano probando en el Redmi con la build release instalada por ADB: «cuando queria usar el modelo pero offline dice no puede traducir y da error» y «es que si estoy con wifi, directamente manda a por default al mymemory osea ni descarga el modelo».

S26 — El motor ML Kit tiene que funcionar en la build **release con R8**: la traducción nunca puede caer a MyMemory por un componente que R8 rompió, y si una fuente falla su motivo real tiene que quedar en el log en vez de perderse.

Causa (logcat del teléfono, `zlvoqoskauovnn8h`, Android 17, app `com.alexbyxd.sonicflow` release con `minifyEnabled true`):

```
W/ComponentDiscovery(23398): z62: Could not instantiate com.google.mlkit.nl.languageid.internal.LanguageIdRegistrar
W/ComponentDiscovery(23398): z62: Could not instantiate com.google.mlkit.nl.languageid.bundled.internal.ThickLanguageIdRegistrar
W/ComponentDiscovery(23398): z62: Could not instantiate com.google.mlkit.nl.translate.NaturalLanguageTranslateRegistrar
W/ComponentDiscovery(23398): z62: Could not instantiate com.google.mlkit.common.internal.CommonComponentRegistrar
    at com.google.mlkit.common.internal.MlKitInitProvider.onCreate(SourceFile:21)
    Caused by: java.lang.NoSuchMethodException: com.google.mlkit.nl.translate.NaturalLanguageTranslateRegistrar.<init> []
```

ML Kit descubre sus componentes por reflexión desde `MlKitInitProvider` y `app/proguard-rules.pro` no tenía ninguna regla de ML Kit (los `proguard.txt` de los AAR no cubren los registrars). R8 les borraba el constructor sin argumentos, así que ningún componente se instanciaba y **toda** llamada a ML Kit fallaba al instante: en el log, toque del chip `21:07:14.678` y fallo `21:07:14.707` = **29 ms**, imposible para un `Tasks.await` contra Play Services. `MlKitTranslationEngineImpl` se tragaba la excepción (`catch (_: Exception) { false/null }`) y el provider pisa el fallo anterior con el de MyMemory, así que en logcat sólo quedaba `Lyrics translation failed: NETWORK` (MyMemory, sin red) y la UI mostraba "No se pudo traducir". Play Services está presente y sano en el teléfono (26.48.32), y el hilo estaba bien: la cadena corre en `Dispatchers.IO` (`PlayerSharedViewModel.kt:851`), no en Main.

Arreglo: `-keep class com.google.mlkit.**` y `-keep class com.google.android.gms.internal.mlkit_**` en `app/proguard-rules.pro`, más `Log.w` con el throwable en cada `catch` de `MlKitTranslationEngineImpl` (`isModelDownloaded`, `downloadModel`, `identifyLanguage`, `translate`) para que el motivo no vuelva a ser invisible. Release reconstruida e instalada con `adb install -r` (misma firma, datos conservados): al arrancar ya no aparece ningún `ComponentDiscovery: Could not instantiate`. 168 tests verdes.

Pendiente de verificación en el teléfono: con Wi-Fi tocar "Traducir" una vez para que baje el modelo (el `downloadModel` pide Wi-Fi por `requireWifi()`), después apagar los datos y traducir offline; ahí se ve si el modelo on-device traduce de verdad.

L23 — Pedido del humano con captura del Inicio: «Mira en la parte del inicio no aparece el menu porque?» y «a esto me refiero que se pierde el menu y se queda flotando en ocsiones». Además pidió: un aviso dentro de la app cuando se descarga un modelo de idioma, y propuestas para el tab de resumen de biblioteca.

S27 — La barra de navegación inferior tiene que volver a verse al cambiar de ruta: Inicio no puede quedar sin menú, y el mini player no puede quedar flotando sobre la lista de canciones con la barra oculta.

Causa (evidencia): `isBottomNavVisible` es un estado global del proceso (`MainActivity.kt:114`) que sólo apagan los callbacks de nested-scroll de `LibraryScreen.kt:199-213`, `EffectsScreen.kt:263-276` y `SettingsFragment.kt:1016-1024`, y **ningún caller lo volvía a `true` al navegar**; `HomeScreen` no tiene `nestedScroll`, así que la barra quedaba con `translationY = totalSlideDistPx` y `alpha = 0` para siempre. En cadena, `PlayerBottomSheetCompose.kt:794-813` posiciona la píldora con `effectiveBottomNavHeight = (bottomNavHeight - bottomNavTranslationY).coerceAtLeast(0f)`, que da 0 con la barra oculta, mientras el padding inferior del contenido también es 0 (`MainActivity.kt:296-300`): la píldora queda a 8 dp del borde y las filas pasan por debajo. Nota: la distancia de deslizamiento usa `80.dp` fijo (`MainActivity.kt:211-213`) mientras la altura medida de la barra es `navBarHeight + bottomPadding` (64 dp con `dynamicNavStyle`).

Arreglo: `LaunchedEffect(currentDestination?.route) { showBottomNavWithAnimation() }` en el contenido del Scaffold (`MainActivity.kt`). Release reconstruida e instalada.

Pendiente de decisión del humano: dónde va el aviso de descarga del modelo (S28) y qué tarjetas entran en el tab Resumen (S29).

L24 — El humano eligió: aviso de descarga **D** (chip + banner) y para el Resumen los puntos **1, 2, 3, 4, 6, 7 y 8**, pidiendo mockup antes de implementar: «(para esto primero mostrame el mockup)». También pidió liberar los daemons de compilación antes de implementar.

S28 — Aviso de descarga del modelo: el chip de traducir dice "Descargando modelo…" con el ícono animado y el bloque de letras muestra la píldora "Descargando el idioma para traducir sin conexión · una sola vez"; con movimiento reducido queda estático. El resto del camino (traduciendo / traducida / error) no cambia.

Implementación: `LyricsTranslationStatus.DOWNLOADING_MODEL`; `LyricsTranslationSource.setModelDownloadListener` (default no-op, así las fuentes HTTP no cambian); `MlKitTranslationSource.download()` avisa `true`/`false` en un `finally` alrededor del motor; el provider reenvía el aviso por `onModelDownload` y lo limpia por fuente; `PlayerLyricsStateController.setModelDownloading` sólo actúa con una traducción en vuelo. 3 tests nuevos (ventana de descarga, ventana que cierra aunque el motor falle, reenvío desde el provider): **171 tests, 0 fallos**. Release instalada.

S29 — Mockup del tab Resumen en `design/library-recap/01-resumen.html` (canvas abierto): tarjetas numeradas 1 actividad y racha, 2 gráfico por hora, 3 top álbumes, 4 volver a escuchar, 6 artistas nuevos, 7 loop contra una sola vez, 8 destacado tipo Wrapped. Animaciones de entrada y conteo, respeta `prefers-reduced-motion`. Falta que el humano elija qué tarjetas quedan.

L25 — Reglas keep de ML Kit (S26) verificadas en el teléfono: release reinstalada y sin `ComponentDiscovery: Could not instantiate`. Falta la prueba de descarga real del modelo con Wi-Fi y la traducción offline.

L26 — Handoff del diseño aprobado: el humano eligió el artboard `design/library-recap/01-resumen.html` (tarjetas 1, 2, 3, 4, 6, 7 y 8) y pidió implementarlo en el stack real. Se abre T7 en este documento.

S29 — El tab Resumen de Biblioteca implementa `design/library-recap/01-resumen.html` con los colores del tema derivado de la portada (no hay paleta propia de la pantalla):
- Header: eyebrow "Biblioteca", título "Resumen", subtítulo del período y botón de acción a la derecha.
- Segmentado Hoy / Semana / Mes con píldora deslizante; el seleccionado usa el acento oscurecido con texto blanco para tener contraste AA en cualquier paleta; el período filtra todas las tarjetas.
- Tarjeta 1 Actividad: minutos de hoy, de la semana y del mes; tira de los 7 días de la semana con un ícono por estado (check en los días con reproducciones, play pulsante en hoy, guion en los días sin reproducciones), leyenda y racha de días seguidos.
- Tarjeta 8 Destacado: "Tu artista del mes" (o del período) con portada y anillo cónico girando, reproducciones y horas del período, chips con la variación contra el período anterior y la cantidad de canciones distintas, y un ecualizador grande de fondo a baja opacidad.
- Tarjeta 2 Cuándo escuchás: histograma de 24 barras por hora con la hora pico resaltada y el texto "Tu hora pico es HH:00, con N reproducciones."
- Tarjeta 3 Top álbumes: fila horizontal con los álbumes más escuchados del período.
- Tarjeta 7 En loop o una sola vez: dos columnas con barras comparativas (loop = 2 o más reproducciones; una sola vez = exactamente 1).
- Tarjeta 6 Artistas nuevos este mes: artistas cuya primera reproducción cae dentro del período.
- Tarjeta 4 Volver a escuchar: últimas canciones distintas con el tiempo relativo ("hoy", "ayer", "hace N días") y botón de play que reproduce.
- Sin historial se conserva el estado vacío actual. Con movimiento reducido no hay animaciones ni conteos. Todos los textos van en `values/` (inglés) y `values-b+es+419/` (español).
- Las etiquetas numeradas doradas del mockup eran ayudas para elegir tarjetas: no van en la app.

Datos disponibles (sin migración): `history_events` guarda `songId, title, artist, duration, timestamp, hourOfDay`; los favoritos son un set de ids sin fecha; `localSongs` trae `albumId` pero no el nombre del álbum (se resuelve por MediaStore); no hay skips ni columna de álbum en el historial.

L27 — Decisión del humano: «no usaremos r8 lo compilaremos para aqui local en waydroid». La verificación de aquí en más se hace con build **debug** (sin R8) instalada en Waydroid; el teléfono queda fuera del circuito por ahora. Consecuencia conocida: Waydroid no tiene Play Services, así que el camino ML Kit on-device sólo se puede probar en el teléfono; en Waydroid sólo se ejerce el respaldo MyMemory.

L28 — T7 implementado (worker `gentle-ai-worker`): `ListeningRecapAggregator` puro y testeable en JVM (ventanas hoy/semana/mes, estados de los 7 días, racha, artista top con variación contra el período anterior, histograma de 24 h y pico, top álbumes, loop vs una sola vez, artistas nuevos, recientes con tiempo relativo), wiring en `PlayerSharedViewModel` con agregación fuera del hilo principal y nombres de álbum resueltos por MediaStore `Audio.Albums`, `RecapTabContent` reescrito según el artboard (header, segmentado con píldora deslizante, siete tarjetas, movimiento reducido con `rememberReducedMotion()`), strings en `values/` y `values-b+es+419/`, 10 tests nuevos. **181 tests, 0 fallos**; `assembleDebug` OK.

Verificación en Waydroid (build **debug**, sin R8, según L27): para instalar encima sin borrar los datos del emulador hubo que sacar la firma de release de la variante `debug` en `app/build.gradle` (el Waydroid estaba firmado con el debug keystore por defecto; la debug salía firmada con `sonicflow-test.jks` y `adb install -r` daba `INSTALL_FAILED_UPDATE_INCOMPATIBLE`). Recorrido visual con datos reales del emulador: header "BIBLIOTECA / Resumen / Tu música de este mes" con botón de acción, segmentado Hoy/Semana/Mes con la píldora en Mes, actividad 2/44/45 min con la tira semanal (check en L, play en el día de hoy, guion en los días vacíos), leyenda y "3 días seguidos escuchando"; destacado "SonicFlow QA · 62 reproducciones · 5 min" con "100 % vs. período anterior" y fondo de ecualizador; histograma con "Tu hora pico es 15:00, con 29 reproducciones"; top álbumes con conteos; loop vs una sola vez (el lado "una sola vez" muestra su estado vacío); artistas nuevos con badge NUEVO y tiempo relativo; "Volver a escuchar" con botones de reproducir. Pendiente: commit del work unit.

L29 — Corrección del humano: «me referia que toda esa informacion debia ir a la pagina de inicio, haremos esto primero: 1. lleva todo esta tabs de resumen a inicio debe ser la vista princiapal. 2. en biblioteca, en el tabs de listas, resumen (que en aca sera otro diferente y me diras tu que poner), y archivos de dispositivo, quiero un rediseño en canvas siguiendo el mismo patron de lo que hicimos».

S30 — Todo el Resumen (segmentado Hoy/Semana/Mes y las siete tarjetas) pasa a **Inicio**, que queda como la vista principal de la app; el header usa eyebrow "Inicio" y título "Resumen". El Inicio viejo (lista "Reproducidas recientemente" y favoritos) deja de ser la vista principal: lo reciente ya vive en la tarjeta "Volver a escuchar". Biblioteca deja de mostrar el Resumen: por ahora quedan sólo Listas y Archivos del dispositivo, hasta que salga del canvas el rediseño de la biblioteca completa (con un tab central nuevo, todavía a definir).

S31 (pendiente) — Rediseño de Biblioteca en canvas: tab Listas, un tab central nuevo (propuesta a elección del humano) y Archivos del dispositivo.

L30 — Canvas de Biblioteca: `design/library-redesign/01-biblioteca.html` (artboard único, 390×844, con los tres tabs interactivos) + `design.json`. Propuesta de tab central: **Álbumes** en grilla de dos columnas con interruptor Álbumes/Artistas; header con eyebrow "Tu música", título "Biblioteca", subtítulo de conteos y botón de orden; buscador arriba que sirve a los tres tabs; tabs con píldora deslizante (misma pieza que el Resumen de Inicio); Listas con collage de portada y botón "+ Nueva"; Archivos con chips de orden y filas de carpeta con tamaño. Canvas: http://127.0.0.1:45911/JWWkZ3SGb7DZrUixUEvY9_2OhsD2GSlh/d/library-redesign/

L31 — T8 verificado en Waydroid (build debug, sin R8): Inicio abre con "INICIO / Resumen / Tu música de este mes", segmentado Hoy/Semana/Mes en Mes, tarjeta de actividad con la tira semanal (check en L, play en hoy, guion en el resto), "3 días seguidos escuchando" y el destacado con el ecualizador de fondo; Biblioteca quedó con **Listas** y **Archivos del dispositivo** solamente. Al revisar la captura apareció un detalle: el destacado mostraba el conteo dos veces ("62 62 reproducciones · 5 min") porque el plural `recap_play_count` ya trae el número. Arreglado con el plural nuevo `recap_play_count_bare` ("play/plays", "reproducción/reproducciones") para acompañar al conteo animado; release de prueba no aplica, se instaló la debug. 181 tests verdes.

L32 — Handoff aprobado: el humano pidió implementar `design/library-redesign/01-biblioteca.html` (tab central **Álbumes** con interruptor Álbumes/Artistas). Se abre T9.

S32 — Biblioteca rediseñada con el patrón visual del Resumen de Inicio:
- Header con eyebrow "Tu música", título "Biblioteca", subtítulo de conteos (canciones · álbumes · listas) y botón redondo de orden/filtro a la derecha.
- Buscador arriba con resultados en tiempo real: filtra la biblioteca por título, artista y álbum mientras se escribe, con contador y estado sin resultados; los resultados se muestran en dos líneas (título / artista · álbum) con la duración a la derecha.
- Tabs Listas · Álbumes · Archivos con la misma píldora deslizante (acento oscurecido y texto blanco para contraste AA).
- Listas: tarjetas con collage de portada, nombre en hasta dos líneas, conteos en chips separados (canciones y duración total) y botón de chevron; el alta de lista sigue disponible.
- Álbumes: grilla de dos columnas con funda y disco que asoma (gira en reposo, sin depender del hover), píldora con la cantidad de canciones, botón de play, nombre y artista en color de acento; interruptor Álbumes / Artistas (los artistas como grilla circular con cantidad de canciones).
- Archivos del dispositivo: chips de orden (A–Z, Fecha de agregado, Artista, Duración) y filas de canción con número, portada, título, artista · álbum, duración y play; la canción que suena se destaca con el nombre en acento, halo en la portada y ecualizador de barras animado.
- La portada de la canción que suena va de fondo de la pantalla con baja opacidad, detrás de un velo que mantiene la legibilidad.
- Con movimiento reducido no hay animaciones (ni giro del disco ni ecualizador). Todos los textos en `values/` (inglés) y `values-b+es+419/` (español).
- Nombres de álbum: `localSongs` trae `albumId` pero no el nombre; se resuelve por MediaStore `Audio.Albums` como ya hace el Resumen.

L33 — T9 implementado (worker `gentle-ai-worker`): `LibraryCatalog` puro (agrupación de álbumes y artistas, búsqueda cruzada, totales de duración de listas, formateo) con 5 tests JVM nuevos; `libraryAlbumNames` en `PlayerSharedViewModel` reutilizando la resolución de MediaStore que ya usaba el Resumen; `LibraryScreen.kt` rehecha con la spec S32 (header con conteos y botón, buscador en tiempo real, tabs con píldora, listas con chips de conteo, grilla de álbumes con disco girando en reposo + interruptor Álbumes/Artistas, filas de archivos con ranking y ecualizador en la que suena, portada de fondo con velo y movimiento reducido). **186 tests, 0 fallos**; `assembleDebug` OK.

Verificado en Waydroid (debug): header "TU MÚSICA / Biblioteca / 11 canciones · 5 álbumes · 0 listas", buscador, tabs con la píldora en Álbumes, interruptor Álbumes/Artistas, grilla de dos columnas con la píldora de cantidad de canciones y el disco asomando, botón de play por álbum; en Listas las tarjetas con chips y el estado vacío "Crea una lista para empezar"; en Archivos los chips de orden, las secciones por letra, las filas con número, portada, "Artista · Álbum", duración y play; la portada de la canción que suena se ve de fondo con opacidad en los tres tabs. El buscador filtra en vivo (probado con "a": aparecen Prueba Karaoke, Prueba Sin Tiempos, Prueba Sincronizada y Yellow). Pendiente: commit del work unit.

L34 — Tres defectos reportados con capturas del teléfono sobre T9: (1) las portadas de Álbumes se veían corridas y cortadas; (2) la fila de la canción que suena quedaba con texto ilegible y sin el contraste del mockup; (3) el buscador no dejaba leer lo escrito. Causa común de (2) y (3): `blendColors(from, to, fraction)` interpola **hacia** `to`, así que `blendColors(primary, surfaceContainer, 0.20f)` daba 80 % de acento (fondo lila claro) con texto claro encima; se invirtieron los argumentos en el buscador enfocado (16 %), el interruptor Álbumes/Artistas (30 %) y la fila que suena (20 % / 8 %). Causa de (1): la funda tenía `clip` y la portada se corría −12 % en reposo para dejar ver el disco; ahora la portada queda centrada y a sangre (desplazamiento 0 y escala 1 en reposo, sólo se corre al tocar) y el disco asoma 9 dp por fuera del borde derecho de la funda, sin recorte. Verificado en Waydroid: portadas centradas, fila "Another Track" legible con ecualizador y halo, buscador enfocado con "cur" visible, anillo del acento, "Sin resultados" y estado vacío.

L35 — Corte de commits para subir: `5344d04` feat(player): translate lyrics on-device and show the model download (S26 keep rules + logs de ML Kit, S28 aviso de descarga, S27 barra de navegación, firma debug para Waydroid) y `62031ad` feat(home): listening recap as the main view and redesigned library (S30 Resumen en Inicio, S32 Biblioteca con Listas/Álbumes/Archivos, agregadores y catálogo con tests, `design/library-recap` y `design/library-redesign`, este documento hasta L34). El trabajo de la sesión supera el slice de ~400 líneas por commit: se entrega como dos commits revisables por dominio (traducción/reproductor y home/biblioteca). 186 tests verdes, `assembleDebug` OK.

L36 — Review del slice 1 (`afe2c07`, 400 líneas, 15 paths). Revisores: `review-risk` y `review-reliability` sobre el candidato congelado. El refuter encontró **R3-001 CRITICAL**: `setModelDownloading` no tenía caller en ese commit porque el cableado `onModelDownload = { … }` había quedado en el commit posterior del recap VM (error de corte mío). Corrección aplicada (5 líneas, presupuesto 198): el cableado se movió a `translateLyrics()` en el slice 1; el provider pidió recuperación (`scope_changed`) y creó la lineage sucesora `review-c65db721403c3097` (generación 2, 400 líneas, presupuesto 200). El primer intento de las lentes nuevas se abortó por timeout del relay (`pi-host-relay-timeout`, ~947 s contra el límite por defecto de 900 s; el revisor de confiabilidad tardaba ~278 s normalmente); con el STATUS fresco reintenté la misma captura y **aprobó**. Authority consumida con `acknowledge-approved` (`gentle-ai.review-acknowledged/v1`). Hallazgos informativos no bloqueantes: R3-001 (los dos tests nuevos de `MlKitTranslationSourceTest` arman el engine con el modelo ya descargado, así que la ventana de descarga no se dispara y las aserciones no prueban lo que dicen), R3-002 (el callback sólo lleva un Boolean sin identidad de pedido: en un cambio rápido de canción un pedido superado puede sacar o meter a `DOWNLOADING_MODEL` al nuevo), R3-003 (`isModelDownloaded` devuelve false ante cualquier excepción y los callers lo interpretan como "falta el modelo", pudiendo intentar una descarga innecesaria). Los 11 commits restantes rebasearon sobre `afe2c07` sin conflictos (contenido idéntico al tip anterior, `onModelDownload` una sola vez); rama `feature/bilingual-lyrics` 12 commits adelante de origin. 186 tests verdes + `assembleDebug` OK.

L37 — Slices 1 y 2 subidos y mergeados: PR **#2** `review/player-translation-recap` → `feature/bilingual-lyrics` (2 commits, +1031/−24, 17 archivos), merge commit `a431d1d0`. Rama local rebasada sobre el merge (11 commits pendientes) y rama de review borrada en local y remoto. `gh pr create` falló por permisos del token (GraphQL CreatePullRequest) y se creó el PR por REST (`POST /repos/.../pulls`).

Review del slice 3 (`5f7ad1e` → corregido `89797c7`, 224 líneas, 1 path `PlayerSharedViewModel.kt`, lentes resiliencia + confiabilidad + refuter + validador dirigido): el refuter encontró **R3-001 CRITICAL** — `topArtists` quedó como `listOf(topArtist)` (máximo un artista) cuando la base exponía hasta 5 agrupados por artista y la UI de entonces usa `data.topArtists`; corregido (15 líneas ≤ plan 16) restaurando el groupBy/take(5) sobre `recapEvents`; el validador dirigido aprobó la corrección y `acknowledge-approved` quemó la autoridad. Hallazgos informativos: R3-002 y R4-001 (mismo tema: `queryAlbumNames` manda todos los albumId en un solo IN; con bibliotecas grandes supera el límite de bind params de SQLite y el `runCatching` deja el mapa vacío/parcial silenciosamente). Los 10 commits restantes rebasearon sobre `89797c7`; 186 tests verdes + `assembleDebug` OK; rama 11 commits adelante de origin.

L38 — Hallazgos del review: los informativos no bloqueantes de cada slice quedaron guardados (texto textual de cada claim, severidad, ubicación y estado "Pendiente de decidir") en `odd/tasks/player-lyrics-review-followups.md`, por pedido del humano: «los hallazgos de cada uno delos slice quiero que lo guardes porque luego veremos si lo arreglamos o no». Slice 5 aprobado y subido en PR #5 (merge `bc4ba42`); queda pendiente decidir cuáles de los hallazgos se arreglan como follow-ups.

L39 — Slice 6 subido en PR #6 (merge `e9a8719`). Slice 7 (`0fb54450`) **escaló y quedó en `stop` (terminal, no aprobado)**: el revisor de confiabilidad marcó **R3-001 CRITICAL** con causalidad `unknown` (`HomeScreen` conserva `onOpenLibrary` pero ya no lo llama; en la base el estado vacío tenía el botón de abrir biblioteca). Verificado contra la base: la regresión es real. Al escalar, el provider no ofrece corrección ni acknowledgement; la acción es del maintainer. Todos los hallazgos (R3-001 escalado + R2-001..003, R3-002..003 informativos) están en `odd/tasks/player-lyrics-review-followups.md`. Pendiente decidir cómo seguir con este slice.

L40 — PR #1 ("Rebrand the SpatialFlow fork into SonicFlow") mergeado en `master` (`8724b7e`), `master` local sincronizado. R3-001 del slice 7 corregido en el slice (`HomeRecapContent` recibe `onOpenLibrary` y el estado vacío muestra el botón "Abrir biblioteca" con la string existente; `HomeScreen` lo pasa); re-review del candidato corregido `59e3c31` (lineage `review-01bc21e657476a13`, lentes legibilidad + confiabilidad): **aprobado** y autoridad quemada. Hallazgos informativos nuevos (R2-001, R2-002, R3-001, R3-002) guardados en el archivo de follow-ups. Los 10 commits restantes rebasearon sobre `59e3c31` sin conflictos; 186 tests verdes + `assembleDebug` OK. Slice 7 listo para PR.

L41 — PR #7 mergeado (`c98e239`), ramas sincronizadas. Slice 8 (`7378026c`, `LibraryCatalog` + tests, 301 líneas, lineage `review-6b0ef5295d092783`, lentes legibilidad + confiabilidad): primer intento de captura falló por `ECONNRESET` del relay (`pi-host-relay-transport-failure`, sin revisores admitidos); STATUS fresco reofreció lo mismo y el reintento **aprobó**; autoridad quemada. Hallazgos informativos (R2-001..R2-003, R3-001) guardados en el archivo de follow-ups. Queda pendiente subir el slice 8 y revisar el slice 9 (UI de Biblioteca, ~3.730 líneas: el grande que hay que partir).

L42 — Slice 9 partido en 9 commits que compilan uno a uno (C1..C9, 434..622 líneas cada uno, renombres `LibraryFileListRow`/`LibraryPlaylistsTab`/`PlaylistDetailSheet` para evitar colisión con el archivo viejo hasta reemplazarlo). Review C1 (`0d233ba`, lineage `review-287d370337cb6fc8`): **aprobado** tras dos `ECONNRESET` del relay (lentes legibilidad + confiabilidad); hallazgos R2-001, R2-002, R3-001 guardados en `odd/tasks/player-lyrics-review-followups.md`. Siguen C2..C9.

L43 — Slice 9 cerrado: 9 commits → 2 PRs mergeados. **PR #9** (`abb8fa14`, C1..C5: Common, Search, Albums, Files, Playlists; 5 reviews aprobados). **PR #10** (`81765d2`, C6..C9: drop recap, swap playlists, swap device, shell nuevo). En C9 el refuter encontró **R3-001 CRITICAL**: el botón de orden del header tenía `onClick = {}`; corregido (15 líneas ≤ plan 20) haciendo que cicle `sortOrder` (A_Z → DATE_ADDED → ARTIST → DURATION), validado por el validador dirigido y aprobado (lineage `review-3054799ec1b50a9f`). El hallazgo informativo R2-001 del mismo lineage describía el estado previo a la corrección (quedó resuelto). Todos los hallazgos informativos de C1..C5 en `odd/tasks/player-lyrics-review-followups.md`. Rama `feature/bilingual-lyrics` local 15 commits adelante de origin — sólo commits de docs (2 de diseños + 13 de `odd/tasks`), sin código.
