# Release 2.6.4 (versionCode 29)

## Estado

- **Build local preparada** (AAB/APK firmados con upload key y verificados); **pendiente de subir a pruebas internas de Google Play** por el usuario.
- Incluye las mejoras de interfaz de las ráfagas UI/UX y los arreglos de las ráfagas lógicas 1, 2 y 3 (ver `CHANGELOG.md` y `artifacts/logic-audit/REPORT.md`).

## Código y artefactos

- Commit de release: PENDIENTE.
- Rama: `release/2.6.4`; tag: `v2.6.4` (PENDIENTE).
- AAB: PENDIENTE.
- SHA-256 del AAB: PENDIENTE.
- APK de smoke: PENDIENTE.
- Copia local: `artifacts/release-2.6.4/` (ignorado por Git).

## Verificación de firma y manifiesto

- PENDIENTE de completar tras la build.

## Cambios principales

- Interfaz: Ajustes en una pantalla, Tienda clara, Inicio jerárquico, iconos de moneda, contraste WCAG AA, estado seleccionado sin botón falso.
- Lógica 1: backup sin rollback de recompensas, monedero real, compras pendientes/ack, recordatorios opt-in y snooze 2 h, consentimiento UMP inmediato, selección/overlay, expedición y cooldown de medicina.
- Lógica 2: progreso/nivel visible, eventos de expedición/review persistentes, review atómico, cadencia de tesoros, guarda de reloj/economía por compañero, validación de backup, overlay oculto en checkout Play, polling fuera de main/adaptativo, D2D completo, endurecimiento tapjacking, rendimiento de overlay y viewport de Tela.
- Calidad/cumplimiento: IDs AdMob de producción fuera del repo, Data Safety/política/fichas actualizadas, CI con job de emulador para instrumentados core.

## Caveats

- Sin compras/restauración reales con Play, sin anuncios reales, sin UMP real ni worker WorkManager verificado en dispositivo en la ronda final; smoke de release y suite instrumentada completa pendientes con el móvil libre (otro agente lo estaba usando).
- M7 (TFUA) y M8 (Data Safety) requieren revisión legal/Play Console; B7 (cifrado local) queda documentado como riesgo aceptado.
- El AAB de CI no lleva IDs de producción; esta build local sí los incluye vía `release.local.properties` (ignorado por Git).
