# Release 2.6.4 (versionCode 29)

## Estado

- **En pruebas internas de Google Play** desde el 2026-12-16 (AAB `2.6.4/29`); **pendiente de promoción a producción** tras revisar Android Vitals y completar las declaraciones de Play Console.
- Build local preparada, verificada y con smoke offline (AAB/APK firmados con upload key).
- Incluye las mejoras de interfaz de las ráfagas UI/UX y los arreglos de las ráfagas lógicas 1, 2 y 3 (ver `CHANGELOG.md` y `artifacts/logic-audit/REPORT.md`).

## Código y artefactos

- Commit de código de release: `5033346afcd92771f88bda7c6e619f66564ef1f7` (`fix(test): omitir UMP en builds instrumentados y estabilizar scroll del álbum; suite completa 452/452`); commit de versión: `bf61644e1822628e54277b6496595f3937c3b1d2`.
- Rama: `release/2.6.4`; tag: `v2.6.4`.
- AAB: `pixelpals-2.6.4-29-5033346a.aab` — 85.319.306 bytes.
- SHA-256 del AAB: `61c3cc37eb7326f8318b8d81c205f959307e5a7a23314649d8cf37087a3e60ee`.
- APK de smoke: `pixelpals-2.6.4-29-5033346a.apk` — 82.102.986 bytes; SHA-256 `f522e98d6b2a7d53078a75fdf8a1b3fcda0716450cfc88d669b43b8d2ec2b16f`.
- Copia local: `artifacts/release-2.6.4/` (ignorado por Git); `SHA256SUMS.txt`, `build.log`, `verify.txt` y capturas XML del smoke.

```bash
mkdir -p ~/Documents/PixelPals/builds
cp artifacts/release-2.6.4/pixelpals-2.6.4-29-5033346a.aab \
   artifacts/release-2.6.4/pixelpals-2.6.4-29-5033346a.apk ~/Documents/PixelPals/builds/
```

## Verificación de firma y manifiesto

- Firmado con la upload key (`CN=YmiyDev`), certificado SHA-256 `83:F3:5E:A0:C2:5D:3E:65:F6:AA:2F:A9:FE:03:74:4B:4A:94:E5:A4:CB:4B:6A:A3:77:22:32:0B:6A:F1:B2:A9`; `jarsigner` = `jar verified`, un firmante; `apksigner` verificado.
- `package com.pixelpals.app`, **2.6.4 (29)**, `minSdk 26`, `targetSdk 36`, `debuggable=false`, `BILLING` presente; DEX 6.76 MB (<10 MB); mapping R8 8.13.19 incluido.
- Clave pública de Play incrustada (BuildConfig 392 caracteres; sin aviso de «not configured»).
- Anuncios: build local con `release.local.properties` (ignorado por Git, IDs de producción); `BANNER_ADS_ENABLED=true`, `APP_OPEN_ADS_ENABLED=true`, `ADS_ENABLED=true`, `UMP_FLOW_ENABLED=true`. El AAB de CI no lleva IDs de producción (App ID de prueba y anuncios off).
- Verificación completa: `python3 tools/release/verify_release.py --aab ... --apk ... --bundletool ...` → `Release verification passed` (evidencia en `artifacts/release-2.6.4/verify.txt`).
- CI de la PR de release (#43, fusionada en `eb6e532`): **en verde** — build 9m49s y job de emulador 8m6s sobre el commit `aae25a0`.

## Suite y smoke en dispositivo

- **Suite instrumentada completa: 452/452 OK** en OnePlus NE2213 (231,9 s), tras desactivar UMP solo en builds instrumentados (`UMP_FLOW_ENABLED=false`) y estabilizar el scroll del test del álbum; el release y el debug normal mantienen UMP activo.
- **Smoke del APK release (modo avión, sin red):** instalado `2.6.4 (29)`; onboarding «Elige a tu compañero» → Corgi → «Dejarlo como Corgi» → Inicio; Ajustes abre con todas las secciones; Tienda abre con la copy por compañero («Ganas al menos 58 monedas/día con cada compañero»); sin crash/FATAL; App Open no elegible en el primer lanzamiento (`Launch 1; eligible=false`); errores de red de UMP esperados por modo avión.
- **No verificado en real:** pago real/3DS/PENDING, restauración de no consumibles (no hay flujo UI de compra no consumible en 2.6.4), backup SAF, transferencia D2D/OEM, Android 8–15, rotación física, M4 en checkout real y worker en su temporizador natural.

## Validaciones reales en dispositivo (2026-12-16)

- **Compra de prueba (cuenta de licencias):** pack de 100 monedas (1,19 €) con «Tarjeta de prueba: siempre se aprueba» y «pedido de prueba, sin cargo»; saldo 40 → 140; sin errores. **Restaurar compras:** «No hay compras que restaurar», saldo intacto y aviso de consumibles. Cancelación de compra no completada (tap fallido tras reflujo; sin bug observado).
- **Overlay:** inicia desde Inicio; FGS y overlay de Moki sobre el lanzador; sin acceso de uso también sobre Ajustes; con «Acceso de uso» se oculta en Ajustes y en la propia app y reaparece en el lanzador; elegir Bloop cambia el overlay sin detener el servicio; «Detener mascota» lo apaga y limpia. La rotación física no se aplicó en el dispositivo; el viewport de Tela se validó con cambio de tamaño lógico (ver Tela).
- **Tela (compra con monedas):** packs de 350 + 100 monedas con tarjeta de prueba (140 → 490 → 590, sin cargo); desbloqueo por 550 monedas («¿Desbloquear Tela por 550 monedas? Tu saldo quedará en 40 monedas»), saldo 40; Tela disponible y seleccionada; Inicio con escena propia; «Dar una mosca a Tela» (Comida 72 → 100, Vínculo 0 → 8, toast «Tela se ha comido la mosca»); escena «Pasar tiempo juntos» → Acariciar («Un ratito juntos…»); overlay de Tela (PetService + ventana overlay) visible sobre el lanzador y arrastrable; al cambiar `wm size 2412x1080` el overlay se recalcula y dibuja la web de esquina de Tela sin crash; `wm size reset`. Rotación física no aplicada; el cambio de tamaño lógico valida el viewport.
- **Recordatorios (build debug, misma lógica):** permiso solicitado en app, opt-in, job WorkManager; notificación real con acciones «Cuidarlo»/«Más tarde»; «Cuidarlo» abre el Dashboard de Corgi; «Más tarde» cancela, guarda snooze a 2 h y reprograma el job a +1h59m59s. Worker forzado con estado de atención preparado vía `run-as`; no se esperó el temporizador natural ni Doze/OEM.
- **UMP/test ads (debug):** formulario UMP desde «Opciones de privacidad», banner y App Open de prueba (lanzamiento 7). «Do not consent» en opciones no cambió TCString y el banner siguió (UMP sigue permitiendo no personalizado), así que la retirada total real no queda demostrada en dispositivo; sí la apertura/cierre del formulario y la lógica cubierta por tests.
- **Caveat de anuncios reales:** al abrir la Tienda de la release se cargó un banner real (una impresión sin clic) y un lanzamiento posterior mostró App Open real; un tap automático de la prueba cayó sobre él y abrió Chrome en una landing de Temu (cerrada sin instalar/comprar). Evitar automatizar la release online; usar debug con test ads para UI.
- **Evidencia:** `artifacts/device-validations-2.6.4/REPORT.md` y capturas/XML en esa carpeta. Al terminar: solo release de Play instalada, Tela desbloqueada y seleccionada, 54 monedas (140 + 350 + 100 de compras de prueba − 550 de Tela + 14 de recompensas de cuidados), recordatorios off, overlay detenido (force-stop tras la prueba de viewport), avión off, claro, fuente 1.0, TalkBack off y tamaño de pantalla restaurado; debug/test desinstalados.

## Auditorías pre-producción (2026-12-16)

- **Seis auditorías 1×1** (dependencias/Play, accesibilidad/TalkBack, seguridad/privacidad, rendimiento/batería, compatibilidad backup 2.6.3→2.6.4, ficha/capturas): índice y prioridades en `artifacts/audits-2.6.4/README.md`; informes `01`–`06` y evidencia en esa carpeta.
- **Bloqueantes Play Console:** declaración FGS `specialUse` + vídeo, Data Safety, público/TFUA (M7) y ficha/M9; verificar URL pública de política, web con `app-ads.txt` y vídeo en Play/AdMob.
- **Recomendado 2.6.5:** Ads 25.6.0 (fix `HsdpShimActivity` + aviso out-of-date), minors (Billing/Work/Room/AppCompat/Core/Lifecycle), A11Y-1/2/3 (fuente 2.0, descripción duplicada, `ClickableViewAccessibility`), optimizar CPU de Tela (~40–50 % de un núcleo), `LogcatAnalyticsTracker` solo debug, aviso «sin cifrar» en backup, README de Play (2.6.4) y suavizar «instant UMP consent revocation»; añadir Baseline Profile y test E2E de backup 2.6.3→2.6.4.
- **Veredicto:** sin blocker técnico nuevo para 2.6.4 en código; las declaraciones de Play y la validación real pendiente siguen siendo la puerta a producción.

## Android Vitals (seguimiento)

- **Primera consulta (2026-12-16 16:58 UTC, Play Developer Reporting API):** 0 filas en crash/ANR daily y hourly, slow start, wakeups, wakelocks, memoria anónima+swap, bitmaps y LMK; 0 `errorIssues` y 0 `errorReports`.
- **Consulta 2026-12-17 23:24 UTC (2026-12-18 00:24 CET; recordatorio de 18:30 CET ejecutado con retraso):** todas las consultas HTTP 200 con **0 filas** (crash/ANR daily y hourly; slow start; wakeups; wakelocks; memoria anónima+swap; bitmaps; LMK), también en `APP_TESTERS` donde se admite; `errorIssues: 0` y `errorReports: 0`. Sin stack traces, dispositivos ni horas que reportar.
- **Frescura (17/12):** crash/ANR hourly hasta 2026-12-17 20:00 UTC y daily hasta 2026-12-17 (America/Los_Angeles); slow start, wakeups, wakelocks, memoria y LMK daily hasta 2026-12-17 (America/Los_Angeles).
- **Tracks observados:** production **30 (2.6.5)**, alpha **29 (2.6.4)**, internal **30 (2.6.5)**; beta sin release. Cambio frente al 16/12: production 28→30, alpha 27→29, internal 29→30. **La premisa inicial (2.6.4 en internal frente a 2.6.3 en production) ya no se cumple:** 2.6.4/29 está ahora en alpha (Closed testing) y 2.6.5/30 aparece sirviendo en production e internal. No se ha promovido ni cambiado nada desde esta sesión; confirmar en Play Console que el estado es intencional y actualizar la documentación de 2.6.5.
- **Interpretación:** sigue sin haber muestras de Vitals para ninguna versión (29, 30 ni 28), así que no se puede evaluar estabilidad, memoria, arranque ni batería. Para datos de 2.6.4/29 hay que instalar desde **alpha** (Closed testing); para 2.6.5/30, desde production o internal; siempre desde Play en dispositivo físico con «Uso y diagnóstico» activo. Play agrega por hora (crash/ANR) y a diario (resto), normalmente 24–72 h.
- **Riesgo y recomendación:** esperar; no hay base para afirmar que 2.6.5/30 o 2.6.4/29 son estables ni para promover 2.6.4 (ya no está en internal). Verificar en Play Console el rollout de 2.6.5/30; si la exposición en producción no es intencional, es un punto a revisar de inmediato. Próxima consulta sugerida: 18/12 18:30 CET.
- **Informe y script:** `artifacts/vitals-2.6.4/REPORT.md`, `artifacts/vitals-2.6.4/query_vitals.py` y salida `artifacts/vitals-2.6.4/query-2026-12-18.log`. Consultas programadas a 24 h y 48 h (2026-12-17 y 2026-12-18, 18:30 Europe/Madrid).
- Umbrales de Play a vigilar: crash percibido 1,09 % global (8 % por modelo), ANR percibido 0,47 % global (8 % por modelo), partial wake locks 5 %; memoria P90 diaria en ventana móvil de 7 días.

## Cambios principales

- Interfaz: Ajustes en una pantalla, Tienda clara, Inicio jerárquico, iconos de moneda, contraste WCAG AA, estado seleccionado sin botón falso.
- Lógica 1: backup sin rollback de recompensas, monedero real, compras pendientes/ack, recordatorios opt-in y snooze 2 h, consentimiento UMP inmediato, selección/overlay, expedición y cooldown de medicina.
- Lógica 2: progreso/nivel visible, eventos de expedición/review persistentes, review atómico, cadencia de tesoros, guarda de reloj/economía por compañero, validación de backup, overlay oculto en checkout Play, polling fuera de main/adaptativo, D2D completo, endurecimiento tapjacking, rendimiento de overlay y viewport de Tela.
- Calidad/cumplimiento: IDs AdMob de producción fuera del repo, Data Safety/política/fichas actualizadas, CI con job de emulador para instrumentados core.

## Caveats / acciones del usuario

- AAB ya en internal testing; promover a producción solo tras revisar Android Vitals (29 vs 28) y completar Data Safety/M7 (TFUA)/ficha de acceso de uso en Play Console.
- Validar compra/restauración/UMP/anuncios reales en EEA; repetir smoke online cuando interese (sin generar impresiones/ clics propios).
- B7: cifrado local no implementado (riesgo aceptado/documentado); M8/M9/M7 requieren revisión legal/Play Console.
