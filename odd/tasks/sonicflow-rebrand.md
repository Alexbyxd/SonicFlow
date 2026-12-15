# SonicFlow rebrand — fork de SonicFlow a player propio

Rama: `feature/sonicflow-rebrand` · Base: `Alexbyxd/SonicFlow` (fork) sobre `MythicalSHUB/SonicFlow` `95106e5`
Objetivo: convertir el fork en una app propia (nombre, identidad de paquete, branding) y verificar que compila.

## Specs

S1 — Nombre visible de la app: `SonicFlow` (launcher, Ajustes, `strings.xml`, `rootProject.name`).
S2 — Identidad de paquete: `namespace` y `applicationId` = `com.alexbyxd.sonicflow`; directorios de los 3 source sets movidos a `com/alexbyxd/sonicflow`.
S3 — Limpieza: borrar los 71 archivos de basura trackeados del autor original (`.idea/`, `.kotlin/errors/`, `log_dump.txt`, `response.json`, `scratch.kts`, `AppScreenShot/`, `gradle/project_details.md`) y agregarlos al `.gitignore`.
S4 — `README.md` reescrito para el player propio, conservando atribución al proyecto original; `LICENSE` y `NOTICE` intactos (Apache-2.0).
S5 — Neutralizar la integración con el proyecto upstream: updater (`UpdateManager.java`, `GitHubReleaseClient`), feedback de issues, links sociales y changelog dejan de apuntar a `MythicalSHUB`.
S6 — Reemplazar el ícono/logo de launcher: el `NOTICE` excluye el branding de la licencia Apache-2.0, así que no se puede redistribuir.
S7 — Verificación: `./gradlew assembleDebug` compila después del rebrand.

## Tasks

| ID | Specs | Ruta | Commit | Estado |
| --- | --- | --- | --- | --- |
| T1 | S3 | Crear rama, este documento, borrar basura tracked y actualizar `.gitignore` | `fe556c9` | hecho |
| T2 | S2 | Mover los 3 árboles de paquete y reescribir `com.codetrio.spatialflow` | `fe556c9` | hecho |
| T3 | S1,S2 | Identidad Gradle: `rootProject.name`, `namespace`, `applicationId`, `versionName`/`versionCode` | `fe556c9` | hecho |
| T4 | S1 | Marca en código y recursos: clases `SpatialFlow*`, `app_name`, textos de UI, prefs y DB | `fe556c9` | hecho |
| T5 | S5 | Updater y links externos: owner/repo propios, sin APKs ni issues del upstream | `fe556c9` | hecho |
| T6 | S6 | Ícono de launcher propio (adaptive + vector + rasters) | slice B | hecho |
| T7 | S4 | `README.md` nuevo con atribución; `SECURITY.md` ajustado al repo propio | slice B | hecho |
| T8 | S7 | Toolchain local (`local.properties`, JDK 25) y `assembleDebug` | sin commit (config local) | hecho |

## Log

L1 (pedido original, verbatim): «quiero que hagas un fork de este repositorio https://github.com/MythicalSHUB/SonicFlow ya que luego vamos a hacer muchas modificaciones para crear nuestro propio palyer»

L2 (verbatim): «primero cambiaremos los datos de proyecto y luego compilamos»

L3 — Decisiones del humano (respuestas al cuestionario): nombre `SonicFlow`; applicationId `com.alexbyxd.sonicflow`; limpieza = "Borrar todo"; identidad = "Reescribir README, dejar atribución".

L4 — Decisión de ingeniería (parent, no del humano): el `NOTICE` declara el nombre, logo e ícono fuera de la licencia Apache-2.0 → T6 reemplaza el ícono. El updater apuntaba a `MythicalSHUB/SpatialFlow` y ofrecería APKs ajenos → T5 lo neutraliza, degradando a "sin actualización" cuando el repo propio no tiene releases.

L5 — Riesgo asumido: `versionCode`/`versionName` se resetean a `1`/`0.1.0` porque la app cambia de identidad (no hay instalaciones previas que migrar).

L6 — Boundary de review (el slice mecánico excede las ~400 líneas): el cambio se parte en dos commits sobre
`feature/sonicflow-rebrand`. Slice A `fe556c9` = limpieza + rename de paquete + identidad Gradle + marca +
neutralización del upstream (T1-T5). Slice B = sólo assets de marca propia (`ic_launcher*`, `ic_applogo`,
`splash_logo_static_*`) y `README.md` con atribución (T6-T7). El slice A compila por sí solo: los assets
cambian contenido, no referencias.

L7 — Evidencia de verificación (S7): `./gradlew assembleDebug` → `BUILD SUCCESSFUL in 10m 5s`, 44 tasks.
`aapt2 dump badging app-debug.apk` devuelve `package: name='com.alexbyxd.sonicflow' versionCode='1'
versionName='0.1.0'`, `application-label:'SonicFlow'`, `compileSdkVersion='37'`, `targetSdkVersion='37'`.

L8 — Desvío de toolchain: el JDK 21 del sistema no está instalado (el directorio
`/usr/lib/jvm/java-21-openjdk` está vacío), así que se compiló con el JDK 25 por defecto. `compileSdk 37`
resolvió contra `platforms/android-37.0` (Android 17), que AGP descargó por su cuenta; el primer intento
falló porque la plataforma todavía no estaba en disco. `local.properties` con `sdk.dir` es local y no se
commitea.

L9 — Review nativa (RDD on, riesgo high con escalación item 5). `gentle_review` assess → `reviewDue: true`.
El START fue rechazado por el provider en preflight con `lens_context_budget_exceeded`: contó 87.184 líneas
porque suma el move de paquete como delete+add de cada archivo (`git diff` normal detecta 100 renames y
reporta 840 insertions / 10.856 deletions). `mutation_performed: false`: no se creó autoridad, nada que
reparar ni abandonar. **Decisión del humano: dejar este candidato sin review nativo.** La evidencia de
verificación es en su lugar: S7 (build verde + `aapt2 badging`), chequeos estáticos de S1-S6, y el
verificador independiente lanzado por el plan de assess (devolvió sólo probes estáticos, sin veredictos:
su re-run de `assembleDebug` quedó en un clon scratch y no terminó).

L10 — Alineación de toolchain a JDK 21 (pedido del humano). El proyecto ya fijaba el daemon a 21 vía
`gradle/gradle-daemon-jvm.properties` (`toolchainVersion=21`, vendor JETBRAINS), que Gradle auto-provisiona
desde foojay (`~/.gradle/jdks/jetbrains_s_r_o_-21-amd64-linux.2`). El único desalineado era el CI:
`.github/workflows/release.yml` instalaba JDK 17 con `setup-java` mientras el daemon corría 21. Se cambió
`java-version: '17'` → `'21'` y se documentó el split launcher/daemon/target en el README. El bytecode
sigue en Java 17 (`compileOptions`), que es lo que Android soporta con `minSdk 25`; subir el *target* a 21
sería un cambio de otra naturaleza y no se hizo.

L11 — Review nativa de L10 (`review-6d64cb38f555d733`, tier high por `shell_source` en el workflow,
lentes risk + readability, 2 archivos / 7 líneas, 2 model runs vía pi_host_relay). Resultado: **aprobada**,
sin bloqueantes. Hallazgo no bloqueante R2-001 (readability, SUGGESTION): el `name:` del step seguía
diciendo "Set up JDK 17" mientras instala 21, así que los logs del CI mentían sobre el JDK usado. Aplicado
después del acknowledge, en el commit de alineación.
