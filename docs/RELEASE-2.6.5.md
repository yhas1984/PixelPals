# PixelPals 2.6.5 (30) — en preparación (2026-12-16)

**Estado:** cambios aplicados en la rama `fix/2.6.5-auditorias` (fusionada a `main`); build local `2.6.5/30` firmada y verificada; **NO subida a Play Console ni promovida**. Los hallazgos vienen de las auditorías pre-producción de 2.6.4 (`docs/RELEASE-2.6.4.md` y `artifacts/audits-2.6.4/`).

## Cambios

- **Dependencias/SDK:** `play-services-ads` **25.6.0** (hsdp 2.2.0; corrige el posible `IllegalStateException` de `HsdpShimActivity` en arranque/restauración y retira el aviso de SDK obsoleto), Billing **9.2.1**, WorkManager **2.12.0**, Room **2.8.5**, AppCompat **1.8.0** y Lifecycle **2.11.1**. `core-ktx` se mantiene en 1.18.0 porque 1.20.0 exige `compileSdk 37` + AGP 9.1.0; AGP/Gradle/Kotlin no se tocan.
- **Accesibilidad (A11Y-1/2/3):** tarjetas de Tienda/Compañeros a fuente 2.0 con estado en línea propia, botón de acción en una línea (`autoSizeTextType`, 10–14sp) y descripción hasta 3 líneas; una sola descripción TalkBack por tarjeta (raíz resumen focusable + hijos de texto/imagen ocultos) y botón con nombre de mascota; `performClick` en `CareOverlayController`, `CorgiCareCloudView` y `MokiPreviewView`; test instrumentado `PetCatalogAccessibilityTest` (2 tests, es-ES a 200 %).
- **Rendimiento/batería (Tela):** Home de Tela limitado a 30 fps (`HomeSceneView`, 33 ms); overlay de Tela autónomo a 30 fps (`PetFramePacingPolicy.TELA_CALM_INTERVAL_MS`), 60 fps solo con cuidado, burbuja, tesoro o toque del usuario; `TelaWebOverlayController` evita `updateViewLayout`/`setGeometry`/`setState` redundantes. Test unitario de cadencia (6 tests en `PetFramePacingPolicyTest`).
- **Privacidad/copy:** aviso de copia de progreso «no está cifrada / not encrypted»; README y notas de Play 2.6.5 actualizados; retirada la afirmación no verificada «instant UMP consent revocation» de las notas.
- **Documentación:** corregido el falso positivo de `LogcatAnalyticsTracker` (release usa `NoOpAnalyticsTracker`; solo debug registra analytics) y la nota de `core-ktx`; addenda 2.6.5 en auditorías 1, 3, 4 y 6.

## Verificación

- **Unitarios:** **484/484 OK** (102 suites, 0 fallos/errores/skips), `BUILD SUCCESSFUL in 1m 51s` (incluye `PetFramePacingPolicyTest` con 6 tests).
- **Lint:** 286 avisos, **0 errores**, **0 accesibilidad** (antes 302 avisos con 4 `ClickableViewAccessibility`).
- **Instrumentada en OnePlus NE2213 (Android 16):** **454 tests, 0 fallos, 0 errores, 54 saltados** (tests de emulador/assumptions por diseño), `BUILD SUCCESSFUL in 5m 24s`; `PetCatalogAccessibilityTest` 2/2 PASS. Ejecutada con `ANDROID_SERIAL=dd68c88b`; un emulador API 33 conectado en paralelo tuvo 10 fallos de UI/física específicos de emulador, ajenos al dispositivo y a estos cambios.
- **Tela (debug, mismo paquete/datos, `/proc/<pid>/stat`):** baseline 2.6.4 debug Home **60,2 %** / overlay **52,2 %** de un núcleo → 2.6.5 debug Home **41,0 %** / overlay **26,8–37,6 % (media 32,2 %)**; referencia release 2.6.4: 48,4 % / 55,2 % (no directamente comparable con debug). Evidencia en `artifacts/audits-2.6.4/perf/fixes-*`. No se midió una release 2.6.5 en dispositivo.
- **Build release local:** `2.6.5/30`, firmada con `release.local`/`keys.env`; R8/shrink activos; `PLAY_BILLING_PUBLIC_KEY` configurada (392 caracteres; sin warning de verificación), Ads banner/App Open activos y UMP activo; **AAB** 85.380.782 B SHA-256 `3e49983a3c61043e1018dfaae6c7c41d2c142c460893de7fe376aa7dea455a09`; **APK** 82.146.658 B SHA-256 `df950badcbb849706fcc4df444abf2c6fd1b1d0848381e7e5261ec4e10c17d5f`. Validado con `aapt2` (`versionCode=30`, `versionName=2.6.5`, `targetSdk=36`).
- **Play assets:** validador OK para es-419/es-ES/en-US; notas 2.6.5 sin la afirmación UMP no verificada.
- **Dispositivo al cierre:** solo release de Play 2.6.4/29 instalada (Tela seleccionada, 54 monedas); debug/test APK desinstalados; avión off; fuente 1.0; TalkBack off; `wm size` normal; overlay/servicio detenidos.

## Pendiente antes de subir / promover

1. Subir el AAB 2.6.5/30 a pruebas internas y comprobar compras/restauración/App Open/banner con la clave de firma configurada; ejecutar Pre-launch report.
2. Completar en Play Console: declaración FGS `specialUse` + vídeo, Data Safety, TFUA/audiencia (M7), ficha/declaraciones (M9), content rating y URLs externas (política, `app-ads.txt` en dominio, vídeo YouTube); revisar `data-safety-review.md` contra el AAB final.
3. Vitals: consultas 17/12 y 18/12 18:30 (Madrid) y vigilancia 24–72 h tras subir; validar que no aparece el crash de Hsdp y que la memoria/wakeups siguen bajos.
4. Validaciones reales pendientes: pago real/3DS/PENDING/cancelación, M4 en checkout real, rotación física, backup SAF y E2E 2.6.3→2.6.4, D2D/OEM, Android 8–15, worker natural/Doze, retirada total UMP con `canRequestAds=false`.
5. Opcional 2.6.6: Baseline Profile/Macrobenchmark, test de fuente 2.0 para más pantallas, subir capturas de Play con las pantallas nuevas y optimizar aún más el coste por frame de Tela si Vitals lo pide.
