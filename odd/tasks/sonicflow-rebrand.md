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

| ID | Specs | Ruta | Commit |
| --- | --- | --- | --- |
| T1 | S3 | Crear rama, este documento, borrar basura tracked y actualizar `.gitignore` | 1 |
| T2 | S2 | Mover los 3 árboles de paquete y reescribir `com.alexbyxd.sonicflow` | 1 |
| T3 | S1,S2 | Identidad Gradle: `rootProject.name`, `namespace`, `applicationId`, `versionName`/`versionCode` | 1 |
| T4 | S1 | Marca en código y recursos: clases `SonicFlow*`, `app_name`, textos de UI, prefs y DB | 1 |
| T5 | S5 | Updater y links externos: owner/repo propios, sin APKs ni issues del upstream | 2 |
| T6 | S6 | Ícono de launcher placeholder propio (adaptive + vector) | 2 |
| T7 | S4 | `README.md` nuevo con atribución; `SECURITY.md` ajustado al repo propio | 2 |
| T8 | S7 | Toolchain local (`local.properties`, JDK 21) y `assembleDebug` | 3 |

## Log

L1 (pedido original, verbatim): «quiero que hagas un fork de este repositorio https://github.com/MythicalSHUB/SonicFlow ya que luego vamos a hacer muchas modificaciones para crear nuestro propio palyer»

L2 (verbatim): «primero cambiaremos los datos de proyecto y luego compilamos»

L3 — Decisiones del humano (respuestas al cuestionario): nombre `SonicFlow`; applicationId `com.alexbyxd.sonicflow`; limpieza = "Borrar todo"; identidad = "Reescribir README, dejar atribución".

L4 — Decisión de ingeniería (parent, no del humano): el `NOTICE` declara el nombre, logo e ícono fuera de la licencia Apache-2.0 → T6 reemplaza el ícono. El updater apunta a `MythicalSHUB/SonicFlow` y ofrecería APKs ajenos → T5 lo neutraliza, degradando a "sin actualización" cuando el repo propio no tiene releases.

L5 — Riesgo asumido: `versionCode`/`versionName` se resetean a `1`/`0.1.0` porque la app cambia de identidad (no hay instalaciones previas que migrar).
